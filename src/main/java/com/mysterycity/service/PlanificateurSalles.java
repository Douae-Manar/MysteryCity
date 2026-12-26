package com.mysterycity.service;

import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.EnigmeDAO;
import com.mysterycity.dao.FeedbackDAO;
import com.mysterycity.dao.GameSessionDAO;
import com.mysterycity.dao.ParametreJeuDAO;
import com.mysterycity.dao.QuestionDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.Challenge;
import com.mysterycity.entity.Enigme;
import com.mysterycity.entity.Feedback;
import com.mysterycity.entity.GameSession;
import com.mysterycity.entity.Notification;
import com.mysterycity.entity.Question;
import com.mysterycity.entity.SessionPlayer;
import com.mysterycity.entity.User;
import com.mysterycity.websocket.SalleWebSocket;
import jakarta.annotation.PostConstruct;
import jakarta.ejb.Lock;
import jakarta.ejb.LockType;
import jakarta.ejb.Schedule;
import jakarta.ejb.Singleton;
import jakarta.ejb.Startup;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Tâches planifiées serveur — TB-01, TB-10, TB-11.
 * @Singleton @Startup : instancié au déploiement (contrairement au CDI lazy).
 * Toutes les minutes :
 *  - annule les rooms restées plus de 30 min en LOBBY/WAITING ;
 *  - ferme les parties terminées il y a plus de 10 min ;
 *  - au démarrage, annule les parties RUNNING interrompues par un redémarrage.
 * Les transactions sont gérées par le conteneur (CMT) et les DAO @Transactional.
 */
@Singleton
@Startup
// READ : les méthodes planifiées partagent le bean sans lock en écriture.
// Sans cela, maintenanceAutomatique (appels IA longs) bloquait le lock et
// chaque passage d'1 min de nettoyerRooms expirait (ConcurrentAccessTimeout).
@Lock(LockType.READ)
public class PlanificateurSalles {

    private static final Logger LOG = Logger.getLogger(PlanificateurSalles.class.getName());

    private static final int DUREE_LOBBY_MINUTES = 30;   // TB-01
    private static final int DUREE_FIN_MINUTES = 10;     // TB-11

    // Maintenance catalogue : la BD ne garde qu'un MINIMUM de secours
    // (~3 questions par défi) — le contenu de jeu est généré par IA
    // à la volée ; ces questions ne servent que si l'IA est KO.
    private static final int MIN_QUESTIONS_PAR_DEFI = 3;
    private static final int PLAFOND_QUESTIONS = 30;
    private static final int PLAFOND_ENIGMES = 10;
    private static final double SEUIL_NOTE_ALERTE = 3.0;
    private static final long MIN_AVIS_POUR_ALERTE = 5;
    private static final int RETENTION_CHAT_JOURS = 7;

    @Inject
    private GameSessionDAO gameSessionDAO;

    @Inject
    private SalleService salleService;

    @Inject
    private ReglesJeuService regles;

    @Inject
    private GenerateurQuestionsIA generateurIA;

    @Inject
    private ChallengeDAO challengeDAO;

    @Inject
    private QuestionDAO questionDAO;

    @Inject
    private EnigmeDAO enigmeDAO;

    @Inject
    private UserDAO userDAO;

    @Inject
    private FeedbackDAO feedbackDAO;

    @Inject
    private NotificationService notificationService;

    @Inject
    private ParametreJeuDAO parametreJeuDAO;

    @Inject
    private com.mysterycity.dao.ChatMessageDAO chatMessageDAO;

    @Inject
    private AlerteSystemeService alerteSysteme;

    /** Au démarrage : règles admin + annulation des parties interrompues (TB-10). */
    @PostConstruct
    void auDemarrage() {
        migrerTypesDefis();
        garantirDefiArene();
        regles.chargerSeuilNiveau();
        annulerPartiesInterrompues();
    }

    /**
     * L'Arène est un jeu à part entière (score boucliers/cristaux/pièges),
     * pas un quiz : la colonne challenges.type (ENUM MySQL) doit accepter
     * 'ARENA'. ddl-auto=update ne touche pas les ENUM → migration native
     * idempotente à chaque boot (via le DAO, gérée par le conteneur).
     */
    private void migrerTypesDefis() {
        try {
            challengeDAO.ajouterArenaALenumType();
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Migration enum challenges.type", e);
        }
    }

    /** Seed : le défi ARENE (localisation Arène) pour enregistrer les scores. */
    private void garantirDefiArene() {
        try {
            challengeDAO.creerDefiAreneSiAbsent(ArenaService.OFFICIAL_DURATION * 2,
                    ArenaService.PASS_THRESHOLD, ArenaService.OFFICIAL_DURATION);
        } catch (Exception e) {
            // Enum pas encore migré (droits BDD insuffisants) → log, on retentera au prochain boot
            LOG.log(Level.WARNING, "Seed défi ARENE impossible", e);
        }
    }

    /** Passage planifié chaque minute — expiration des rooms (TB-01/TB-11). */
    @Schedule(hour = "*", minute = "*", second = "0", persistent = false)
    public void nettoyerRooms() {
        try {
            LocalDateTime maintenant = LocalDateTime.now();
            List<GameSession> lobbies = gameSessionDAO
                    .findExpiredLobbies(maintenant.minusMinutes(DUREE_LOBBY_MINUTES));
            for (GameSession s : lobbies) {
                salleService.expirerSalle(s.getId());
                diffuserFermeture(s, true);
            }
            List<GameSession> terminees = gameSessionDAO
                    .findFinishedBefore(maintenant.minusMinutes(DUREE_FIN_MINUTES));
            for (GameSession s : terminees) {
                s.setStatus(GameSession.SessionStatus.CANCELLED);
                gameSessionDAO.update(s);
                // Pas de notification : la partie était déjà FINISHED,
                // les joueurs ont reçu game_ended + notification de fin.
                diffuserFermeture(s, false);
            }
        } catch (Exception e) {
            // Une erreur ne doit pas interrompre les passages suivants
            LOG.log(Level.WARNING, "Erreur PlanificateurSalles", e);
            alerteSysteme.signalerErreur("nettoyage_salles",
                    "La tâche de nettoyage des salles a échoué : "
                            + e.getClass().getSimpleName());
        }
    }

    /** Rétention chat : purge quotidienne des messages de plus de 7 jours. */
    @Schedule(hour = "4", minute = "10", persistent = false)
    public void purgerMessagesChat() {
        try {
            int supprimes = chatMessageDAO.purgeOlderThan(
                    LocalDateTime.now().minusDays(RETENTION_CHAT_JOURS));
            if (supprimes > 0) {
                LOG.log(Level.INFO, "Chat : {0} messages anciens purgés", supprimes);
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Purge chat impossible", e);
            alerteSysteme.signalerErreur("purge_chat",
                    "La purge quotidienne du chat a échoué : "
                            + e.getClass().getSimpleName());
        }
    }

    /** Passe en CANCELLED toutes les sessions encore RUNNING au boot — TB-10. */
    private void annulerPartiesInterrompues() {
        for (GameSession s : gameSessionDAO.findRunningSessions()) {
            s.setStatus(GameSession.SessionStatus.CANCELLED);
            s.setEndedAt(LocalDateTime.now());
            gameSessionDAO.update(s);
            // Les joueurs déconnectés par le redémarrage sont prévenus
            // par notification persistante (le WS ne peut pas les joindre).
            for (SessionPlayer p : s.getPlayers()) {
                if (p.getIsBot() || p.getPlayer() == null) continue;
                notificationService.notifySystem(p.getPlayer(),
                        "Partie interrompue",
                        "La partie " + s.getSessionCode()
                                + " a été interrompue par un redémarrage du serveur.",
                        "/rooms/" + s.getSessionCode());
            }
        }
    }

    /**
     * Informe les clients connectés que la room est fermée. Quand
     * {@code notifier} est vrai (lobby expiré avant le départ), persiste
     * aussi une notification par joueur humain — le WS seul serait perdu
     * si le joueur est déconnecté au moment de la fermeture.
     */
    private void diffuserFermeture(GameSession s, boolean notifier) {
        SalleWebSocket.diffuser(s.getSessionCode(), Map.of("type", "room_closed"));
        if (!notifier) return;
        String titre = "Salle fermée";
        String message = "La salle " + s.getSessionCode()
                + " a été fermée : la partie n'a pas pu démarrer à temps.";
        for (SessionPlayer p : s.getPlayers()) {
            if (p.getIsBot() || p.getPlayer() == null) continue;
            notificationService.notifySystem(p.getPlayer(), titre, message,
                    "/rooms/" + s.getSessionCode());
        }
    }

    // ------------------------------------------------------------------
    // Maintenance automatique — toutes les 6 h (heure :15)
    // ------------------------------------------------------------------

    /**
     * Auto-alimente le catalogue (questions/énigmes) via l'IA et prévient
     * les admins des problèmes détectés. L'admin n'a plus à générer
     * manuellement : le système complète seul ce qui descend sous le seuil.
     */
    // NOT_SUPPORTED : les appels IA (HTTP longs) ne doivent pas retenir
    // une transaction/connexion BDD — chaque DAO gère la sienne.
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    @Schedule(hour = "1,7,13,19", minute = "15", persistent = false)
    public void maintenanceAutomatique() {
        try {
            alimenterCatalogueIA();
            verifierSantePlateforme();
        } catch (Exception e) {
            // Une erreur ne doit pas interrompre les passages suivants
            LOG.log(Level.WARNING, "Erreur maintenance automatique", e);
            alerteSysteme.signalerErreur("maintenance_ia",
                    "La maintenance automatique (génération IA) a échoué : "
                            + e.getClass().getSimpleName());
        }
    }

    /**
     * Complète les catalogues sous le seuil minimum via l'IA.
     * Quiz → QCM, Énigmes → devinettes, Escape → énigmes coopératives.
     * Plafonds par passage pour préserver les quotas API.
     */
    private void alimenterCatalogueIA() {
        if (!generateurIA.disponible()) return;
        Question.QuestionCategory[] categories = Question.QuestionCategory.values();
        int budgetQuestions = PLAFOND_QUESTIONS;

        // Seul QUIZ consomme la table questions en jeu : le Laboratoire
        // (ENIGME) est un jeu d'objets cachés sans QCM — générer des
        // questions-énigmes pour lui serait du contenu mort + quota IA.
        for (Challenge.ChallengeType type : List.of(
                Challenge.ChallengeType.QUIZ)) {
            for (Challenge defi : challengeDAO.findByType(type)) {
                if (budgetQuestions <= 0) return;
                if (!Boolean.TRUE.equals(defi.getActive())) continue;
                List<Question> toutes = questionDAO.findByChallenge(defi.getId());
                long actives = toutes.stream()
                        .filter(q -> Boolean.TRUE.equals(q.getActive())).count();
                int manque = MIN_QUESTIONS_PAR_DEFI - (int) actives;
                if (manque <= 0) continue;
                int nombre = Math.min(manque, budgetQuestions);
                // Anti-doublon sur TOUTES les questions du défi (même
                // désactivées) : une question retirée ne doit pas revenir.
                List<String> dejaVus = toutes.stream()
                        .map(Question::getQuestionText).toList();
                // Catégorie tournante par défi pour varier le contenu
                Question.QuestionCategory cat =
                        categories[(int) (defi.getId() % categories.length)];
                List<Question> generees = type == Challenge.ChallengeType.QUIZ
                        ? generateurIA.generer(cat, nombre, dejaVus)
                        : generateurIA.genererEnigmes(nombre, dejaVus);
                int ordre = toutes.stream()
                        .mapToInt(q -> q.getSortOrder() != null ? q.getSortOrder() : 0)
                        .max().orElse(0);
                for (Question q : generees) {
                    q.setId(null);
                    q.setChallenge(defi);
                    q.setActive(true);
                    q.setOrigine(Question.Origine.GENEREE_IA);
                    q.setSortOrder(++ordre);
                    questionDAO.create(q);
                    budgetQuestions--;
                }
            }
        }

        // Catalogue Escape Room : garder nb_enigmes_escape + marge d'énigmes actives
        int actives = (int) enigmeDAO.findActives().size();
        int cible = Math.max(regles.entier("nb_enigmes_escape") + 3, 7);
        int manqueEnigmes = Math.min(cible - actives, PLAFOND_ENIGMES);
        if (manqueEnigmes > 0) {
            List<String> titres = enigmeDAO.findAll().stream()
                    .map(Enigme::getTitle).toList();
            for (Enigme e : generateurIA.genererEnigmesEscape(manqueEnigmes, titres)) {
                e.setId(null);
                e.setActive(true);
                enigmeDAO.create(e);
            }
        }
    }

    /**
     * Détecte les problèmes et notifie les admins (1 alerte / jour max par
     * type, dédoublonnée via les paramètres de jeu) :
     *  - IA indisponible (tous providers en échec ou sans clé) ;
     *  - note moyenne sous 3/5 avec au moins 5 avis sur un mode de jeu.
     */
    private void verifierSantePlateforme() {
        long aujourdhui = LocalDate.now().toEpochDay();
        if (!generateurIA.disponible()) {
            alerterAdminsUneFois("alerte_ia_indisponible", aujourdhui,
                    "IA indisponible",
                    "Aucun provider IA ne répond — le contenu généré à la volée "
                            + "et les boutons « Générer par IA » sont désactivés.");
        }
        verifierNotesJoueurs(aujourdhui);
    }

    /** Alerte les admins si la note moyenne d'un mode passe sous le seuil. */
    private void verifierNotesJoueurs(long aujourdhui) {
        for (Feedback.GameMode mode : Feedback.GameMode.values()) {
            List<Feedback> avis = feedbackDAO.findAll().stream()
                    .filter(f -> f.getGameMode() == mode && f.getRating() != null)
                    .toList();
            if (avis.size() < MIN_AVIS_POUR_ALERTE) continue;
            double moyenne = avis.stream()
                    .mapToInt(Feedback::getRating).average().orElse(0);
            if (moyenne >= SEUIL_NOTE_ALERTE) continue;
            alerterAdminsUneFois("alerte_note_" + mode.name().toLowerCase(), aujourdhui,
                    "Notes en baisse — " + mode,
                    "Note moyenne " + String.format(Locale.ROOT, "%.1f", moyenne)
                            + "/5 sur " + avis.size() + " avis. Des joueurs signalent "
                            + "des problèmes sur ce mode de jeu.");
        }
    }

    /**
     * Envoie une notification à tous les admins, au plus une fois par jour
     * pour une même alerte (date du jour stockée en paramètre de jeu).
     */
    private void alerterAdminsUneFois(String cleAlerte, long aujourdhui,
                                      String titre, String message) {
        if (parametreJeuDAO.getLong(cleAlerte, -1) == aujourdhui) return;
        parametreJeuDAO.definir(cleAlerte, aujourdhui);
        for (User u : userDAO.findAll()) {
            if (u.getRole() == User.UserRole.ADMIN) {
                // SYSTEM : remontée dans l'onglet Annonces admin avec
                // le badge « Système » (findActive inclut SYSTEM→ADMIN).
                Notification notification = new Notification(u,
                        Notification.NotificationType.SYSTEM, titre, message);
                notificationService.createNotification(notification);
            }
        }
    }
}
