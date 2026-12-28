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

@Singleton
@Startup
@Lock(LockType.READ)
public class PlanificateurSalles {

    private static final Logger LOG = Logger.getLogger(PlanificateurSalles.class.getName());

    private static final int DUREE_LOBBY_MINUTES = 30; //
    private static final int DUREE_FIN_MINUTES = 10; //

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

    @PostConstruct
    void auDemarrage() {
        garantirDefiArene();
        regles.chargerSeuilNiveau();
        annulerPartiesInterrompues();
    }

    // Garantit défi arène
    private void garantirDefiArene() {
        try {
            challengeDAO.creerDefiAreneSiAbsent(ArenaService.OFFICIAL_DURATION * 2,
                    ArenaService.PASS_THRESHOLD, ArenaService.OFFICIAL_DURATION);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Seed défi ARENE impossible", e);
        }
    }

    // Nettoie les salons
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
                diffuserFermeture(s, false);
            }
        } catch (Exception e) {
            // Continue malgré erreur
            LOG.log(Level.WARNING, "Erreur PlanificateurSalles", e);
            alerteSysteme.signalerErreur("nettoyage_salles",
                    "La tâche de nettoyage des salles a échoué : "
                            + e.getClass().getSimpleName());
        }
    }

    // Purge le chat ancien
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

    // Annule parties interrompues
    private void annulerPartiesInterrompues() {
        for (GameSession s : gameSessionDAO.findRunningSessions()) {
            s.setStatus(GameSession.SessionStatus.CANCELLED);
            s.setEndedAt(LocalDateTime.now());
            gameSessionDAO.update(s);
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

    // Diffuse la fermeture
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

    // Maintenance automatique — toutes les 6 h (heure:15)

    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    @Schedule(hour = "1,7,13,19", minute = "15", persistent = false)
    public void maintenanceAutomatique() {
        try {
            alimenterCatalogueIA();
            verifierSantePlateforme();
        } catch (Exception e) {
            // Continue malgré erreur
            LOG.log(Level.WARNING, "Erreur maintenance automatique", e);
            alerteSysteme.signalerErreur("maintenance_ia",
                    "La maintenance automatique (génération IA) a échoué : "
                            + e.getClass().getSimpleName());
        }
    }

    // Alimente catalogue IA
    private void alimenterCatalogueIA() {
        if (!generateurIA.disponible()) return;
        Question.QuestionCategory[] categories = Question.QuestionCategory.values();
        int budgetQuestions = PLAFOND_QUESTIONS;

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

        // Alimente le catalogue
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

    // Vérifie santé plateforme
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

    // Vérifie notes joueurs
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

    // Alerte admins une fois
    private void alerterAdminsUneFois(String cleAlerte, long aujourdhui,
                                      String titre, String message) {
        if (parametreJeuDAO.getLong(cleAlerte, -1) == aujourdhui) return;
        parametreJeuDAO.definir(cleAlerte, aujourdhui);
        for (User u : userDAO.findAll()) {
            if (u.getRole() == User.UserRole.ADMIN) {
                Notification notification = new Notification(u,
                        Notification.NotificationType.SYSTEM, titre, message);
                notificationService.createNotification(notification);
            }
        }
    }
}

