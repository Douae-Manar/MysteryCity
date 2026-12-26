package com.mysterycity.service;

import com.mysterycity.dao.*;
import com.mysterycity.entity.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Service CDI pour le jeu "Le Traître" (niveau 2).
 * Implémente TB-03 à TB-12 du cahier des charges : attribution des rôles (D.1),
 * votes avec égalités (D.9), enquêtes détective, conditions de victoire, XP (D.8),
 * comportement des joueurs IA (D.5) et remplacement en cas de déconnexion (TB-10).
 */
@ApplicationScoped
public class JeuTraitreService {

    @Inject
    private GameSessionDAO gameSessionDAO;

    @Inject
    private SessionPlayerDAO sessionPlayerDAO;

    @Inject
    private TraitorRoundDAO traitorRoundDAO;

    @Inject
    private TraitorVoteDAO traitorVoteDAO;

    @Inject
    private UserService userService;

    @Inject
    private NotificationService notificationService;

    @Inject
    private ReglesJeuService regles;

    @Inject
    private ServiceChatIA serviceChatIA;

    @Inject
    private ChatMessageDAO chatMessageDAO;

    // Injection circulaire CDI tolérée (proxies) : permet aux votes IA
    // de déclencher la clôture anticipée quand tout le monde a voté.
    @Inject
    private MoteurPhaseService moteurPhaseService;

    @Inject
    private GenerateurQuestionsIA generateurIA;

    // Montants d'XP configurables par l'admin (ParametreJeu — BK-20)
    private static final int MAX_ENQUETES_PAR_PARTIE = 2;
    private static final int MAX_PARTIES_XP_PAR_JOUR = 5;

    // Mentions de joueurs dans le chat, par round : roundId → (sessionPlayerId → nb mentions)
    private static final Map<Long, Map<Long, Integer>> ACCUSATIONS = new ConcurrentHashMap<>();

    // Messages types des IA pendant le débat (D.5) — {cible} = nom d'un joueur
    private static final String[] MESSAGES_IA = {
            "Je trouve que {cible} se comporte bizarrement depuis le début…",
            "{cible} n'a presque rien dit, c'est louche non ?",
            "Pour moi les indices pointent vers {cible}.",
            "On dirait que {cible} sait quelque chose, vous ne trouvez pas ?",
            "Bof, je ne sais pas… tout le monde est suspect de mon côté.",
            "Calmons-nous et réfléchissons aux indices avant de voter.",
            "J'ai l'impression que {cible} évite les questions.",
            "Si on élimine le mauvais, les traîtres gagnent. Réfléchissez bien."
    };

    // Anti-spam : dernier message réactif d'un bot par session (ms).
    // Un bot interpellé par son nom répond toujours ; sinon on laisse
    // un minimum de temps entre deux réactions pour éviter le flood.
    private static final Map<Long, Long> DERNIERE_REPONSE_IA = new ConcurrentHashMap<>();
    private static final long DELAI_REPONSE_IA_MS = 4000;

    // ------------------------------------------------------------------
    // TB-03 : Lancement et attribution des rôles (D.1)
    // ------------------------------------------------------------------

    /**
     * Lance la partie : ajoute les IA manquantes, tire les rôles, crée le round 1.
     * @param idSession ID de la session
     * @return La session démarrée
     */
    @Transactional
    public GameSession demarrerPartie(Long idSession) {
        GameSession session = gameSessionDAO.findById(idSession)
                .orElseThrow(() -> new IllegalArgumentException("Session introuvable"));
        if (session.getGameType() != GameSession.GameType.TRAITOR) {
            throw new IllegalArgumentException("Ce n'est pas une partie Le Traître");
        }

        if (Boolean.TRUE.equals(session.getFillWithBots())) {
            completerAvecIA(session);
        }

        // Tirage uniforme pour tous les joueurs, IA et humains confondus — L-06
        attribuerRoles(session);

        session.setStatus(GameSession.SessionStatus.RUNNING);
        session.setStartedAt(LocalDateTime.now());
        session.setCurrentRound(1);

        TraitorRound round = new TraitorRound(session, 1);
        round.setStartedAt(LocalDateTime.now());
        traitorRoundDAO.create(round);

        GameSession lancee = gameSessionDAO.update(session);
        // Notifications de début de partie désactivées : seules les
        // invitations et les messages admin sont conservés.
        // notifierDebutPartie(lancee);
        attribuerMissionsIA(lancee);
        return lancee;
    }

    /**
     * Grande mission collective style « Imposster » : TOUS les joueurs
     * non-traîtres partagent LA MÊME carte secrète (emoji + nom de l'objet).
     * Chacun doit donner au débat UN mot lié à sa carte sans la nommer.
     * Le traître ne connaît pas l'objet : ses mots seront hors-sujet.
     * « Révéler ma carte » prouve l'innocence — mais le traître ne peut
     * pas la révéler (il n'a pas de carte) et apprend l'objet si un
     * citoyen la montre : beau dilemme stratégique.
     */
    private void attribuerMissionsIA(GameSession session) {
        List<SessionPlayer> innocents = session.getPlayers().stream()
                .filter(p -> p.getRole() != null
                        && p.getRole() != SessionPlayer.PlayerRole.TRAITOR
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .collect(Collectors.toList());
        if (innocents.isEmpty()) return;

        // LA carte commune : un seul objet tiré au sort pour toute la salle
        jakarta.json.JsonObject carte = genererCarte();

        for (SessionPlayer joueur : innocents) {
            String mission = "Mission collective : tous les innocents partagent la MÊME carte secrète. "
                    + "Au débat, donnez UN mot lié à votre carte SANS la nommer. "
                    + "Révélez votre carte pour prouver votre innocence — attention, "
                    + "le traître apprendra l'objet !";
            if (joueur.getMission() == null) {
                joueur.setMission(mission);
            }
            if (joueur.getMissionTask() == null) {
                joueur.setMissionTask(tacheCarteJson(carte));
            }
            sessionPlayerDAO.update(joueur);
        }

        // L'envoi WS se fait APRÈS le role_assigned (ordre logique :
        // d'abord « voici votre rôle », puis « voici votre carte ») —
        // voir envoyerMissionsInitiales(), appelé par le moteur de phases.
    }

    /**
     * Envoie en privé à chaque humain sa carte du Sceau (secret_mission)
     * et aux traîtres la notification hasMission:false. Appelé par le
     * moteur de phases juste après la diffusion des rôles — ainsi le
     * joueur reçoit D'ABORD son rôle, ENSUITE sa carte.
     */
    public void envoyerMissionsInitiales(GameSession session) {
        for (SessionPlayer joueur : session.getPlayers()) {
            if (joueur.getIsBot() || joueur.getPlayer() == null) continue;
            Map<String, Object> msg = new HashMap<>();
            msg.put("type", "secret_mission");
            if (joueur.getRole() == SessionPlayer.PlayerRole.TRAITOR
                    || joueur.getMission() == null) {
                // Traître (ou joueur sans mission) : pas de carte, on
                // efface toute mission d'une partie précédente côté client.
                msg.put("hasMission", false);
            } else {
                msg.put("text", joueur.getMission());
                if (joueur.getMissionTask() != null) {
                    msg.put("task", tachePublique(joueur.getMissionTask()));
                }
            }
            com.mysterycity.websocket.SalleWebSocket.envoyerPriveRoom(
                    session.getSessionCode(), joueur.getPlayer().getId(), msg);
        }
    }

    // ------------------------------------------------------------------
    // Carte commune du « Sceau » — tous les innocents ont le même objet
    // ------------------------------------------------------------------

    /** Objets possibles de la carte secrète commune. */
    private static final String[][] OBJETS_CARTE = {
            {"🗼", "une tour"}, {"🕯️", "une bougie"}, {"⚓", "une ancre"},
            {"🍄", "un champignon"}, {"🐉", "un dragon"}, {"🔔", "une cloche"},
            {"🌙", "une lune"}, {"⚔️", "une épée"}, {"🧭", "une boussole"},
            {"🕰️", "une horloge"}, {"🦅", "un aigle"}, {"🐚", "un coquillage"},
            {"🗝️", "une clé"}, {"🏰", "un château"}, {"🌋", "un volcan"},
            {"🐙", "une pieuvre"}, {"📚", "une pile de livres"}, {"🎭", "un masque"}
    };

    /** Tire la carte commune : objet inventé par l'IA, sinon liste de secours. */
    private jakarta.json.JsonObject genererCarte() {
        jakarta.json.JsonObject ia = generateurIA.genererObjetCarte();
        if (ia != null) return ia;
        String[] o = OBJETS_CARTE[new java.util.Random().nextInt(OBJETS_CARTE.length)];
        return jakarta.json.Json.createObjectBuilder()
                .add("emoji", o[0]).add("nom", o[1]).build();
    }

    /** JSON complet de la « tâche » = la carte commune du joueur. */
    private String tacheCarteJson(jakarta.json.JsonObject carte) {
        return jakarta.json.Json.createObjectBuilder()
                .add("type", "CARTE")
                .add("mission", "Le Sceau de la Cité")
                .add("objet", carte)
                .add("revealed", false)
                .build().toString();
    }

    /**
     * Partie publique de la carte : l'objet est LE secret — envoyé
     * uniquement en privé au porteur (citoyens uniquement, jamais au traître).
     */
    public Map<String, Object> tachePublique(String tacheJson) {
        try {
            jakarta.json.JsonObject t = jakarta.json.Json.createReader(
                    new java.io.StringReader(tacheJson)).readObject();
            if (!"CARTE".equals(t.getString("type"))) {
                return Map.of("type", "NONE");
            }
            jakarta.json.JsonObject obj = t.getJsonObject("objet");
            Map<String, Object> pub = new HashMap<>();
            pub.put("type", "CARTE");
            pub.put("mission", t.getString("mission"));
            Map<String, Object> carte = new HashMap<>();
            carte.put("emoji", obj.getString("emoji"));
            carte.put("nom", obj.getString("nom"));
            pub.put("objet", carte);
            pub.put("revealed", t.getBoolean("revealed"));
            return pub;
        } catch (Exception e) {
            return Map.of("type", "NONE");
        }
    }

    /**
     * Nouvelle carte commune à chaque round : tire un nouvel objet et le
     * distribue à tous les non-traîtres encore en vie, puis le renvoie
     * en privé aux humains. Le traître ne reçoit jamais rien.
     */
    @Transactional
    public void nouvelleRondeCartes(GameSession session) {
        // Round 1 : la carte a déjà été distribuée au démarrage de la
        // partie (attribuerMissionsIA + envoyerMissionsInitiales) — ne
        // pas en tirer une seconde, sinon les joueurs verraient deux
        // cartes différentes pour le même round.
        if (session.getCurrentRound() == null || session.getCurrentRound() <= 1) {
            return;
        }
        List<SessionPlayer> innocents = session.getPlayers().stream()
                .filter(p -> p.getRole() != null
                        && p.getRole() != SessionPlayer.PlayerRole.TRAITOR
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .collect(Collectors.toList());
        if (innocents.isEmpty()) return;

        jakarta.json.JsonObject carte = genererCarte();
        for (SessionPlayer joueur : innocents) {
            String mission = joueur.getMission() != null ? joueur.getMission()
                    : "Mission collective : tous les innocents partagent la MÊME carte secrète. "
                            + "Au débat, donnez UN mot lié à votre carte SANS la nommer. "
                            + "Révélez votre carte pour prouver votre innocence — attention, "
                            + "le traître apprendra l'objet !";
            if (joueur.getMission() == null) {
                joueur.setMission(mission);
            }
            joueur.setMissionTask(tacheCarteJson(carte)); // nouvelle carte à chaque round
            sessionPlayerDAO.update(joueur);
            if (!joueur.getIsBot() && joueur.getPlayer() != null) {
                Map<String, Object> msg = new HashMap<>();
                msg.put("type", "secret_mission");
                msg.put("text", joueur.getMission());
                msg.put("task", tachePublique(joueur.getMissionTask()));
                msg.put("round", session.getCurrentRound());
                com.mysterycity.websocket.SalleWebSocket.envoyerPriveRoom(
                        session.getSessionCode(), joueur.getPlayer().getId(), msg);
            }
        }
    }

    /**
     * La carte commune de la partie (objet du premier porteur trouvé) —
     * utilisée pour la révélation finale quand le jeu se termine.
     */
    public Map<String, Object> carteCommune(GameSession session) {
        return session.getPlayers().stream()
                .map(SessionPlayer::getMissionTask)
                .filter(t -> t != null && t.contains("\"CARTE\""))
                .findFirst()
                .map(this::tachePublique)
                .map(pub -> (Map<String, Object>) pub.get("objet"))
                .orElse(null);
    }

    /**
     * Révèle publiquement sa carte : diffuse l'objet à toute la salle.
     * Seuls les joueurs qui ONT une carte peuvent la révéler — le traître
     * reçoit no_mission_task et ne peut pas prouver son innocence.
     * @return Map à diffuser {type:"carte_reveal", pseudo, emoji, nom}
     */
    @Transactional
    public Map<String, Object> revelerFragment(Long idSession, Long idSessionJoueur) {
        GameSession session = gameSessionDAO.findById(idSession)
                .orElseThrow(() -> new IllegalArgumentException("Session introuvable"));
        SessionPlayer joueur = sessionPlayerDAO.findById(idSessionJoueur)
                .orElseThrow(() -> new IllegalArgumentException("Joueur introuvable"));
        if (joueur.getMissionTask() == null || joueur.getMissionTask().isBlank()) {
            throw new IllegalStateException("no_mission_task");
        }
        jakarta.json.JsonObject t = jakarta.json.Json.createReader(
                new java.io.StringReader(joueur.getMissionTask())).readObject();
        if (!"CARTE".equals(t.getString("type"))) {
            throw new IllegalStateException("no_mission_task");
        }

        // Marque la carte comme révélée (persisté)
        jakarta.json.JsonObjectBuilder nb = jakarta.json.Json.createObjectBuilder();
        t.keySet().forEach(k -> nb.add(k, t.get(k)));
        nb.add("revealed", true);
        joueur.setMissionTask(nb.build().toString());
        sessionPlayerDAO.update(joueur);

        jakarta.json.JsonObject obj = t.getJsonObject("objet");
        Map<String, Object> res = new HashMap<>();
        res.put("type", "carte_reveal");
        res.put("playerId", joueur.getId());
        res.put("pseudo", joueur.getDisplayName());
        Map<String, Object> carte = new HashMap<>();
        carte.put("emoji", obj.getString("emoji"));
        carte.put("nom", obj.getString("nom"));
        res.put("objet", carte);
        return res;
    }

    /**
     * Carte d'un joueur exclu : le serveur la révèle à TOUTE la salle quand
     * le joueur sort du jeu (preuve de son innocence ou de son bluff).
     * Le traître n'a pas de carte → null (rien à révéler).
     * @param exclu Le joueur exclu
     * @return Map {type:"carte_reveal", pseudo, emoji, nom} ou null
     */
    public Map<String, Object> carteDeExclu(SessionPlayer exclu) {
        if (exclu == null || exclu.getMissionTask() == null || exclu.getMissionTask().isBlank()) {
            return null;
        }
        try {
            jakarta.json.JsonObject t = jakarta.json.Json.createReader(
                    new java.io.StringReader(exclu.getMissionTask())).readObject();
            if (!"CARTE".equals(t.getString("type"))) return null;
            jakarta.json.JsonObject obj = t.getJsonObject("objet");
            Map<String, Object> res = new HashMap<>();
            res.put("type", "carte_reveal");
            res.put("playerId", exclu.getId());
            res.put("pseudo", exclu.getDisplayName());
            Map<String, Object> carte = new HashMap<>();
            carte.put("emoji", obj.getString("emoji"));
            carte.put("nom", obj.getString("nom"));
            res.put("objet", carte);
            res.put("exclu", true);
            return res;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Notifie chaque joueur humain que la partie démarre (BK-17).
     */
    private void notifierDebutPartie(GameSession session) {
        // Notifications de début de partie désactivées (trop de spam) —
        // seules les notifications système utiles sont conservées.
    }

    /**
     * Complète la room avec des IA jusqu'au minimum requis — L-03.
     */
    private void completerAvecIA(GameSession session) {
        int minimum = session.getGameType() == GameSession.GameType.TRAITOR ? 6 : 3;
        int manquants = minimum - (int) session.nbJoueursActifs();
        if (manquants <= 0) return;

        String[] noms = SalleService.NOMS_IA; // noms partagés (pas de doublon)
        Set<String> utilises = new HashSet<>();
        session.getPlayers().forEach(p -> utilises.add(p.getDisplayName()));

        for (int i = 0; i < manquants; i++) {
            String nom = noms[i % noms.length];
            int suffixe = 1;
            while (utilises.contains(nom)) {
                nom = noms[i % noms.length] + suffixe++;
            }
            utilises.add(nom);
            SessionPlayer ia = new SessionPlayer(session, nom, true);
            ia.setIsReady(true);
            ia.setJoinedAt(LocalDateTime.now());
            session.getPlayers().add(ia);
        }
    }

    /**
     * Attribue les rôles selon le tableau D.1 : compteurs fixes par taille
     * de room (6→1T/1D/4C … 10→2T/2D/6C), mais distribution ÉQUITABLE :
     * chaque rôle revient en priorité au joueur qui l'a eu le moins
     * récemment — un joueur ne retombe jamais toujours sur le même rôle.
     * Les bots restent purement aléatoires (pas d'historique).
     */
    private void attribuerRoles(GameSession session) {
        int n = session.getPlayers().size();
        int traitres, detecteurs;
        switch (n) {
            case 6 -> { traitres = 1; detecteurs = 1; }
            case 7 -> { traitres = 1; detecteurs = 1; }
            case 8 -> { traitres = 2; detecteurs = 1; }
            case 9 -> { traitres = 2; detecteurs = 1; }
            case 10 -> { traitres = 2; detecteurs = 2; }
            default -> { traitres = 1; detecteurs = 1; }
        }

        // Seuls les joueurs encore présents (ALIVE) reçoivent un rôle —
        // les SessionPlayer LEFT/REPLACED_BY_BOT restent en base sans rôle.
        List<SessionPlayer> melanges = session.getPlayers().stream()
                .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        Collections.shuffle(melanges);

        List<SessionPlayer> restants = attribuerRoleEquitable(
                melanges, traitres, SessionPlayer.PlayerRole.TRAITOR, session.getId());
        restants = attribuerRoleEquitable(
                restants, detecteurs, SessionPlayer.PlayerRole.DETECTIVE, session.getId());
        restants.forEach(p -> p.setRole(SessionPlayer.PlayerRole.CITIZEN));
    }

    /**
     * Distribue un rôle aux {@code nombre} joueurs les plus « méritants » :
     * priorité = jours écoulés depuis leur dernière attribution de ce rôle
     * (jamais eu le rôle = priorité maximale ; bots = tirage aléatoire).
     * Le tri est stable sur la liste déjà mélangée → équité + variabilité.
     * @return les joueurs restants (non attribués)
     */
    private List<SessionPlayer> attribuerRoleEquitable(List<SessionPlayer> candidats,
            int nombre, SessionPlayer.PlayerRole role, Long sessionId) {
        if (nombre <= 0 || candidats.isEmpty()) return candidats;
        java.util.Random hasard = new java.util.Random();

        Map<SessionPlayer, Long> priorites = new java.util.IdentityHashMap<>();
        for (SessionPlayer p : candidats) {
            if (p.getIsBot() || p.getPlayer() == null) {
                priorites.put(p, (long) hasard.nextInt(365)); // bots : aléatoire
            } else {
                LocalDateTime dernier = sessionPlayerDAO
                        .findDerniereAttributionRole(p.getPlayer().getId(), role, sessionId)
                        .orElse(null);
                priorites.put(p, dernier == null ? Long.MAX_VALUE
                        : java.time.Duration.between(dernier, LocalDateTime.now()).toDays() + 1);
            }
        }

        List<SessionPlayer> tries = new ArrayList<>(candidats);
        tries.sort(Comparator.comparingLong(p -> -priorites.get(p))); // stable : ex æquo = ordre du shuffle
        int attribues = Math.min(nombre, tries.size());
        for (int i = 0; i < attribues; i++) {
            tries.get(i).setRole(role);
        }
        return new ArrayList<>(tries.subList(attribues, tries.size()));
    }

    // ------------------------------------------------------------------
    // TB-07 : Vote (D.7 phase 5, D.9 égalités)
    // ------------------------------------------------------------------

    /**
     * Enregistre ou remplace le vote d'un joueur — V-03 à V-05.
     * @param idRound ID du round (null = round courant de la session)
     * @param idSessionJoueur ID du SessionPlayer votant
     * @param idCible ID du SessionPlayer cible, null pour "Passer"
     * @return Le vote enregistré
     */
    @Transactional
    public TraitorVote voter(Long idSession, Long idSessionJoueur, Long idCible) {
        GameSession session = gameSessionDAO.findById(idSession)
                .orElseThrow(() -> new IllegalArgumentException("Session introuvable"));
        if (session.getStatus() != GameSession.SessionStatus.RUNNING) {
            throw new IllegalStateException("invalid_phase");
        }

        TraitorRound round = roundCourant(session);
        if (round == null || round.getStatus() != TraitorRound.RoundStatus.VOTING) {
            throw new IllegalStateException("invalid_phase");
        }

        SessionPlayer votant = sessionPlayerDAO.findById(idSessionJoueur)
                .orElseThrow(() -> new IllegalArgumentException("Votant introuvable"));
        if (votant.getStatus() == SessionPlayer.PlayerStatus.EXCLUDED) {
            // Spectateur : il voit et parle (chat privé D.7) mais ne vote pas.
            throw new IllegalStateException("exclu_ne_peut_pas_voter");
        }
        if (votant.getStatus() != SessionPlayer.PlayerStatus.ALIVE
                || votant.getLeftAt() != null) {
            throw new IllegalStateException("forbidden_action");
        }
        if (!votant.getGameSession().getId().equals(session.getId())) {
            throw new IllegalStateException("forbidden_action");
        }

        // Cible : null = "Passer" ; sinon doit être un joueur vivant de la même room
        SessionPlayer cible = null;
        if (idCible != null) {
            cible = sessionPlayerDAO.findById(idCible).orElse(null);
            if (cible == null || !cible.getGameSession().getId().equals(session.getId())) {
                throw new IllegalArgumentException("Cible introuvable");
            }
            if (cible.getId().equals(votant.getId())) {
                throw new IllegalStateException("forbidden_action"); // pas d'auto-vote
            }
            if (cible.getStatus() != SessionPlayer.PlayerStatus.ALIVE) {
                throw new IllegalStateException("forbidden_action"); // pas de vote sur un exclu
            }
            // Un traître PEUT voter pour un autre traître (cas dangereux
            // voulu par le jeu) — le frontend affiche juste ses alliés.
        }

        // V-04 : le dernier vote confirmé remplace le précédent
        Optional<TraitorVote> existant = traitorVoteDAO.findByRoundAndVoter(round.getId(), votant.getId());
        TraitorVote vote;
        if (existant.isPresent()) {
            vote = existant.get();
            vote.setTarget(cible);
            vote.setCastAt(LocalDateTime.now());
            vote = traitorVoteDAO.update(vote);
        } else {
            vote = new TraitorVote(round, votant, cible);
            vote = traitorVoteDAO.create(vote);
        }
        return vote;
    }

    /**
     * true si le joueur a déjà un vote enregistré sur le round courant —
     * utilisé pour notifier le client qu'il CHANGE son vote (V-04).
     */
    public boolean voteDejaExprime(Long idSession, Long idSessionJoueur) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null) return false;
        TraitorRound round = roundCourant(session);
        if (round == null) return false;
        return traitorVoteDAO.findByRoundAndVoter(round.getId(), idSessionJoueur).isPresent();
    }

    /**
     * Retourne le round en cours de la session.
     */
    public TraitorRound roundCourant(GameSession session) {
        return traitorRoundDAO.findBySession(session.getId()).stream()
                .filter(r -> r.getStatus() == TraitorRound.RoundStatus.DISCUSSION
                        || r.getStatus() == TraitorRound.RoundStatus.VOTING)
                .findFirst()
                .orElse(null);
    }

    /**
     * Passe le round de discussion à la phase de vote — TB-04.
     * Appelé par le moteur de phases (minuteur) ou manuellement.
     * @param idRound ID du round
     */
    @Transactional
    public void commencerVote(Long idRound) {
        TraitorRound round = traitorRoundDAO.findById(idRound)
                .orElseThrow(() -> new IllegalArgumentException("Round introuvable"));
        if (round.getStatus() == TraitorRound.RoundStatus.DISCUSSION) {
            round.startVoting();
            traitorRoundDAO.update(round);
        }
    }

    /**
     * Clôt le vote et calcule l'exclusion — TB-07, D.7 phase 6, D.9.
     * @param idRound ID du round
     * @return Map avec excludedPlayerId (null si égalité) et isTie
     */
    @Transactional
    public Map<String, Object> cloturerVote(Long idRound) {
        TraitorRound round = traitorRoundDAO.findById(idRound)
                .orElseThrow(() -> new IllegalArgumentException("Round introuvable"));
        if (round.getStatus() != TraitorRound.RoundStatus.VOTING) {
            throw new IllegalStateException("invalid_phase");
        }

        GameSession session = round.getGameSession();
        List<SessionPlayer> vivants = session.getPlayers().stream()
                .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .toList();

        // Comptage des votes par cible (SessionPlayer ID), les "Passer" ne comptent pas
        Map<Long, Integer> comptage = new HashMap<>();
        for (TraitorVote v : round.getVotes()) {
            if (v.getTarget() != null) {
                comptage.merge(v.getTarget().getId(), 1, Integer::sum);
            }
        }

        int maxVotes = comptage.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        List<Long> exAequo = comptage.entrySet().stream()
                .filter(e -> e.getValue() == maxVotes)
                .map(Map.Entry::getKey)
                .toList();

        boolean toutAbstention = comptage.isEmpty();
        boolean egalite = toutAbstention || exAequo.size() > 1;

        // Égalité au 1er vote → on REFAIT le vote une fois : les votes sont
        // effacés et le round reste en VOTING. Au 2e vote, si encore
        // égalité → personne n'est exclu (round suivant).
        int tentatives = round.getVoteAttempts() != null ? round.getVoteAttempts() : 0;
        if (egalite && tentatives == 0) {
            round.getVotes().clear(); // orphanRemoval supprime les votes
            round.setVoteAttempts(1);
            round.setVoteStart(LocalDateTime.now());
            traitorRoundDAO.update(round);
            Map<String, Object> reVote = new HashMap<>();
            reVote.put("revote", true);
            reVote.put("isTie", true);
            reVote.put("excludedPlayerId", null);
            reVote.put("winnerSide", session.getWinnerSide());
            return reVote;
        }

        Long excluId = null;
        if (egalite) {
            // Règle : en cas d'égalité (même au re-vote), PERSONNE n'est
            // éliminé — le round se termine sans exclusion.
            round.setIsTie(true);
        } else {
            excluId = exAequo.get(0);
        }

        if (excluId != null) {
            final Long excluFinal = excluId;
            vivants.stream()
                    .filter(p -> p.getId().equals(excluFinal))
                    .findFirst()
                    .ifPresent(p -> {
                        p.setStatus(SessionPlayer.PlayerStatus.EXCLUDED);
                        p.setIsAlive(false);
                        p.setIsEliminated(true);
                        p.setExcludedRound(round.getRoundNumber());
                        sessionPlayerDAO.update(p);
                    });
            round.setExcludedPlayerId(excluId);
        }

        round.setStatus(TraitorRound.RoundStatus.COMPLETED);
        round.setEndedAt(LocalDateTime.now());
        traitorRoundDAO.update(round);
        ACCUSATIONS.remove(round.getId()); // purge : plus utile après le vote

        // D.9 : le compteur d'égalités repart à 0 après chaque exclusion
        if (excluId != null) {
            session.setConsecutiveTies(0);
        } else {
            session.setConsecutiveTies(session.getConsecutiveTies() + 1);
        }
        gameSessionDAO.update(session);

        // Vérification des conditions de victoire — D.1
        verifierFinDePartie(session);

        Map<String, Object> resultat = new HashMap<>();
        resultat.put("excludedPlayerId", excluId);
        resultat.put("isTie", egalite);
        resultat.put("winnerSide", session.getWinnerSide());
        return resultat;
    }

    /**
     * Vérifie les conditions de victoire de D.1 après chaque exclusion.
     * Innocents gagnent : tous les traîtres exclus.
     * Traîtres gagnent : traîtres vivants >= innocents vivants.
     */
    private void verifierFinDePartie(GameSession session) {
        long traitresVivants = session.getPlayers().stream()
                .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE
                        && p.getRole() == SessionPlayer.PlayerRole.TRAITOR)
                .count();
        long innocentsVivants = session.getPlayers().stream()
                .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE
                        && p.getRole() != SessionPlayer.PlayerRole.TRAITOR)
                .count();

        if (traitresVivants == 0) {
            terminerPartie(session, "INNOCENTS");
        } else if (traitresVivants >= innocentsVivants) {
            terminerPartie(session, "TRAITORS");
        }
    }

    /**
     * Termine la partie et calcule l'XP — D.8, E-01 à E-06.
     * @param session Session de jeu
     * @param campVainqueur "INNOCENTS" ou "TRAITORS"
     */
    @Transactional
    public void terminerPartie(GameSession session, String campVainqueur) {
        if (session.getStatus() == GameSession.SessionStatus.FINISHED) return;

        session.setWinnerSide(campVainqueur);
        session.setGameResult(campVainqueur.equals("INNOCENTS") ? "INNOCENTS_WIN" : "TRAITORS_WIN");
        session.setStatus(GameSession.SessionStatus.FINISHED);
        session.setEndedAt(LocalDateTime.now());
        gameSessionDAO.update(session);

        attribuerXp(session, campVainqueur);

        // Notification persistante de fin de partie pour les joueurs
        // déconnectés — le game_ended WS seul serait perdu.
        String resultat = "INNOCENTS".equals(campVainqueur)
                ? "Les innocents ont gagné" : "Les traîtres ont gagné";
        for (SessionPlayer p : session.getPlayers()) {
            if (p.getIsBot() || p.getPlayer() == null) continue;
            notificationService.notifySystem(p.getPlayer(),
                    "Partie terminée — Le Traître",
                    "Le Traître est terminé : " + resultat + ".",
                    "/rooms/" + session.getSessionCode());
        }
    }

    /**
     * Calcule et enregistre l'XP selon D.8 :
     * première victoire 120, victoire suivante 30, défaite 10,
     * moitié si partie 100% IA, 0 si >5 parties XP dans la journée, 0 pour les IA.
     */
    private void attribuerXp(GameSession session, String campVainqueur) {
        boolean majoritairementIA = session.getPlayers().stream()
                .filter(p -> !p.getIsBot() && p.getPlayer() != null)
                .count() <= 1;

        boolean innocentsGagnent = "INNOCENTS".equals(campVainqueur);

        for (SessionPlayer joueur : session.getPlayers()) {
            if (joueur.getIsBot() || joueur.getPlayer() == null) continue; // les IA ne gagnent pas d'XP

            boolean aGagne = (joueur.getRole() == SessionPlayer.PlayerRole.TRAITOR) != innocentsGagnent;
            int xp = aGagne ? regles.entier("xp_pre_victoire") : regles.entier("xp_defaite");

            // Victoire suivante : montant réduit si déjà une victoire Traître
            if (aGagne && aDejaGagne(session.getId(), joueur.getPlayer().getId())) {
                xp = regles.entier("xp_victoire_suivante");
            }
            // Partie sans autre humain : moitié arrondie
            if (majoritairementIA) {
                xp = xp / 2;
            }
            // Limite : 5 parties avec XP par jour
            if (compterPartiesXpAujourdhui(joueur.getPlayer().getId()) >= MAX_PARTIES_XP_PAR_JOUR) {
                xp = 0;
            }

            if (xp > 0) {
                userService.addXp(joueur.getPlayer().getId(), xp);
                joueur.setXpEarned(xp);
                sessionPlayerDAO.update(joueur);
            }
        }
    }

    /**
     * Vérifie si le joueur a déjà GAGNÉ une partie de Traître (peu importe
     * qui a créé la room — on cherche dans les parties où il a joué).
     */
    private boolean aDejaGagne(Long idSession, Long idJoueur) {
        return gameSessionDAO.findFinishedByPlayer(idJoueur).stream()
                .filter(s -> s.getId() != null && !s.getId().equals(idSession)
                        && s.getWinnerSide() != null)
                .anyMatch(s -> aGagneCettePartie(s, idJoueur));
    }

    /** Vrai si le joueur faisait partie du camp vainqueur de cette session. */
    private boolean aGagneCettePartie(GameSession s, Long idJoueur) {
        boolean innocentsGagnent = "INNOCENTS".equals(s.getWinnerSide());
        return s.getPlayers().stream()
                .filter(p -> p.getPlayer() != null && p.getPlayer().getId().equals(idJoueur))
                .findFirst()
                .map(p -> (p.getRole() == SessionPlayer.PlayerRole.TRAITOR) != innocentsGagnent)
                .orElse(false);
    }

    /**
     * Compte les parties avec XP du joueur aujourd'hui (limite D.8) —
     * parties où il a joué ET gagné de l'XP, pas seulement les siennes.
     */
    private int compterPartiesXpAujourdhui(Long idJoueur) {
        LocalDateTime debutJour = LocalDateTime.now().toLocalDate().atStartOfDay();
        return (int) gameSessionDAO.countXpSessionsByPlayerSince(idJoueur, debutJour);
    }

    // ------------------------------------------------------------------
    // TB-05 : Enquête détective (D.7 phase 3)
    // ------------------------------------------------------------------

    /**
     * Enquête du détective : réponse privée "TRAÎTRE" ou "INNOCENT".
     * Maximum 2 enquêtes par partie, une par round.
     * @param idSession ID de la session
     * @param idDetective ID du SessionPlayer détective
     * @param idCible ID du SessionPlayer à enquêter
     * @return Map avec targetId, isTraitor, investigationsRemaining
     */
    @Transactional
    public Map<String, Object> enquete(Long idSession, Long idDetective, Long idCible) {
        GameSession session = gameSessionDAO.findById(idSession)
                .orElseThrow(() -> new IllegalArgumentException("Session introuvable"));
        if (session.getStatus() != GameSession.SessionStatus.RUNNING) {
            throw new IllegalStateException("invalid_phase");
        }

        SessionPlayer detective = sessionPlayerDAO.findById(idDetective)
                .orElseThrow(() -> new IllegalArgumentException("Détective introuvable"));
        // Le détective doit appartenir à CETTE session (défense en profondeur :
        // le REST filtre déjà, mais le service ne doit pas faire confiance).
        if (detective.getGameSession() == null
                || !detective.getGameSession().getId().equals(session.getId())
                || detective.getLeftAt() != null) {
            throw new IllegalStateException("forbidden_action");
        }
        if (detective.getRole() != SessionPlayer.PlayerRole.DETECTIVE
                || detective.getStatus() != SessionPlayer.PlayerStatus.ALIVE) {
            throw new IllegalStateException("forbidden_action");
        }

        TraitorRound round = roundCourant(session);
        if (round == null || round.getStatus() != TraitorRound.RoundStatus.DISCUSSION) {
            throw new IllegalStateException("invalid_phase");
        }
        // Les enquêtes ne sont possibles que pendant la phase INVESTIGATION (D.7)
        if (session.getCurrentPhase() != null
                && !MoteurPhaseService.INVESTIGATION.equals(session.getCurrentPhase())) {
            throw new IllegalStateException("invalid_phase");
        }
        // Une enquête par round et par détective
        boolean dejaEnqueteCeRound = detective.getLastInvestigationRound() != null
                && detective.getLastInvestigationRound().equals(round.getId());
        if (dejaEnqueteCeRound) {
            throw new IllegalStateException("forbidden_action");
        }

        int enquetesPartie = compterEnquetesPartie(session.getId());
        if (enquetesPartie >= MAX_ENQUETES_PAR_PARTIE) {
            throw new IllegalStateException("forbidden_action");
        }

        SessionPlayer cible = sessionPlayerDAO.findById(idCible).orElse(null);
        if (cible == null || !cible.getGameSession().getId().equals(session.getId())
                || cible.getId().equals(detective.getId())) {
            throw new IllegalArgumentException("Cible invalide");
        }

        detective.setInvestigationsUsed(detective.getInvestigationsUsed() + 1);
        detective.setLastInvestigationRound(round.getId());
        sessionPlayerDAO.update(detective);

        Map<String, Object> resultat = new HashMap<>();
        resultat.put("targetId", cible.getId());
        resultat.put("isTraitor", cible.getRole() == SessionPlayer.PlayerRole.TRAITOR);
        resultat.put("investigationsRemaining", MAX_ENQUETES_PAR_PARTIE - enquetesPartie - 1);
        return resultat;
    }

    /**
     * Compte le total d'enquêtes utilisées dans la partie.
     */
    private int compterEnquetesPartie(Long idSession) {
        return sessionPlayerDAO.findBySession(idSession).stream()
                .mapToInt(p -> p.getInvestigationsUsed() != null ? p.getInvestigationsUsed() : 0)
                .sum();
    }

    // ------------------------------------------------------------------
    // TB-08 : Comportement des joueurs IA (D.5)
    // ------------------------------------------------------------------

    /**
     * Fait voter les IA présents — appelé à la clôture du temps de vote.
     * Règles D.5 : citoyen vote le plus accusé ou au hasard ;
     * traître vote un innocent (jamais son complice) ;
     * détective vote le traître confirmé s'il en a trouvé un.
     * @param session Session de jeu
     */
    @Transactional
    public void faireVoterLesIA(GameSession session) {
        TraitorRound round = roundCourant(session);
        if (round == null || round.getStatus() != TraitorRound.RoundStatus.VOTING) return;

        List<SessionPlayer> vivants = session.getPlayers().stream()
                .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .toList();
        if (vivants.isEmpty()) return;

        // Filet de sécurité : les IA qui n'ont pas voté à temps votent à la clôture
        Random random = new Random();
        for (SessionPlayer ia : vivants) {
            if (!ia.getIsBot()) continue;
            boolean aVote = round.getVotes().stream()
                    .anyMatch(v -> v.getVoter() != null && v.getVoter().getId().equals(ia.getId()));
            if (aVote) continue;
            deposerVoteIA(round, ia, vivants, random);
        }
    }

    /**
     * Vote d'une IA à un instant aléatoire (5–25 s après l'ouverture — D.5, TB-08).
     * Appelé par le minuteur du moteur de phases ; ignoré si la phase a changé.
     * @param idSession ID de la session
     * @param idSessionJoueur ID du SessionPlayer IA
     */
    @Transactional
    public void voteIADiffere(Long idSession, Long idSessionJoueur) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null) return;
        TraitorRound round = roundCourant(session);
        if (round == null || round.getStatus() != TraitorRound.RoundStatus.VOTING) return;

        SessionPlayer ia = sessionPlayerDAO.findById(idSessionJoueur).orElse(null);
        if (ia == null || !ia.getIsBot()
                || ia.getStatus() != SessionPlayer.PlayerStatus.ALIVE) return;
        boolean aVote = round.getVotes().stream()
                .anyMatch(v -> v.getVoter() != null && v.getVoter().getId().equals(ia.getId()));
        if (aVote) return;

        List<SessionPlayer> vivants = session.getPlayers().stream()
                .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .toList();
        deposerVoteIA(round, ia, vivants, new Random());

        // Si c'était le dernier vote attendu, on clôt sans attendre le minuteur.
        try {
            moteurPhaseService.cloturerVoteAnticipe(idSession);
        } catch (Exception ignore) {
            // La transition normale par minuteur reste le filet de sécurité.
        }
    }

    /**
     * Choisit la cible d'une IA et enregistre son vote — règles D.5.
     */
    private void deposerVoteIA(TraitorRound round, SessionPlayer ia,
                               List<SessionPlayer> vivants, Random random) {
        List<SessionPlayer> candidats = vivants.stream()
                .filter(p -> !p.getId().equals(ia.getId()))
                .filter(p -> ia.getRole() != SessionPlayer.PlayerRole.TRAITOR
                        || p.getRole() != SessionPlayer.PlayerRole.TRAITOR)
                .toList();
        if (candidats.isEmpty()) return;

        Map<Long, Integer> accusations = ACCUSATIONS.getOrDefault(round.getId(), Map.of());
        SessionPlayer cible;
        if (ia.getRole() == SessionPlayer.PlayerRole.DETECTIVE) {
            // Le détective IA vote pour un traître s'il en connaît un
            Optional<SessionPlayer> traitre = candidats.stream()
                    .filter(p -> p.getRole() == SessionPlayer.PlayerRole.TRAITOR)
                    .findFirst();
            cible = traitre.orElse(candidats.get(random.nextInt(candidats.size())));
        } else if (!accusations.isEmpty()) {
            // Citoyen/traître IA : joueur le plus nommé dans le chat
            Long plusNomme = accusations.entrySet().stream()
                    .max(Map.Entry.comparingByValue())
                    .map(Map.Entry::getKey).orElse(null);
            cible = candidats.stream()
                    .filter(p -> p.getId().equals(plusNomme))
                    .findFirst()
                    .orElse(candidats.get(random.nextInt(candidats.size())));
        } else {
            cible = candidats.get(random.nextInt(candidats.size()));
        }

        traitorVoteDAO.create(new TraitorVote(round, ia, cible));
    }

    /**
     * Enregistre les mentions de joueurs dans un message de chat — alimente
     * la logique de vote des IA (D.5). Appelé par le WebSocket.
     */
    public void noterAccusations(GameSession session, String texte) {
        TraitorRound round = roundCourant(session);
        if (round == null || texte == null || texte.isBlank()) return;
        String minuscule = texte.toLowerCase();
        Map<Long, Integer> mentions = ACCUSATIONS.computeIfAbsent(round.getId(), k -> new HashMap<>());
        for (SessionPlayer p : session.getPlayers()) {
            if (p.getStatus() != SessionPlayer.PlayerStatus.ALIVE) continue;
            String nom = p.getDisplayName();
            if (nom != null && minuscule.contains(nom.toLowerCase())) {
                mentions.merge(p.getId(), 1, Integer::sum);
            }
        }
    }

    /**
     * Produit un message de chat d'IA pendant le débat (D.5, TB-08) — 1 à 3
     * messages par IA entre 5 et 60 s, certains citent un joueur.
     * @return Le message à diffuser, ou null si la phase débat est terminée
     */
    @Transactional
    public Map<String, Object> messageIA(Long idSession) {
        return messageIA(idSession, null, null);
    }

    /**
     * Message de chat d'IA en réponse à un message humain (ou spontané
     * pendant le débat). Le bot interpellé par son pseudo répond en
     * priorité ; sinon tirage aléatoire avec anti-spam. Le prompt reçoit
     * la carte du bot (innocents), le message déclencheur et l'historique.
     * @param triggerTexte  texte du message humain qui déclenche la réponse
     * @param triggerPseudo pseudo de l'auteur du message déclencheur
     */
    @Transactional
    public Map<String, Object> messageIA(Long idSession, String triggerTexte, String triggerPseudo) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        // Réponses autorisées pendant toute la discussion : enquête, débat
        // et vote (le chat reste ouvert — les bots peuvent réagir aux
        // derniers messages des joueurs pendant le scrutin).
        if (session == null
                || !(MoteurPhaseService.INVESTIGATION.equals(session.getCurrentPhase())
                        || MoteurPhaseService.DEBATE.equals(session.getCurrentPhase())
                        || MoteurPhaseService.VOTE.equals(session.getCurrentPhase()))) {
            return null;
        }
        List<SessionPlayer> bots = session.getPlayers().stream()
                .filter(p -> p.getIsBot() && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .toList();
        if (bots.isEmpty()) return null;

        // Le bot cité par son nom répond en priorité (question posée à
        // une IA précise) ; sinon tirage aléatoire avec garde anti-spam.
        SessionPlayer ia = ServiceChatIA.botInterpole(bots, triggerTexte);
        boolean botNomme = ia != null;
        if (ia == null) {
            Long dernier = DERNIERE_REPONSE_IA.get(idSession);
            if (dernier != null && System.currentTimeMillis() - dernier < DELAI_REPONSE_IA_MS) {
                return null;
            }
            ia = bots.get(new Random().nextInt(bots.size()));
        }
        DERNIERE_REPONSE_IA.put(idSession, System.currentTimeMillis());
        final SessionPlayer botChoisi = ia;
        List<SessionPlayer> autres = session.getPlayers().stream()
                .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE
                        && !p.getId().equals(botChoisi.getId()))
                .toList();

        // IA LLM d'abord : message contextuel selon le rôle du bot ;
        // fallback sur les gabarits si l'IA est indisponible
        List<String> nomsVivants = autres.stream()
                .map(SessionPlayer::getDisplayName).toList();
        // 15 derniers messages : le bot lit tout l'échange avant de parler
        List<String> historiqueChat = chatMessageDAO.findRecentBySessionCode(
                session.getSessionCode(), 15).stream()
                .map(m -> m.getPseudo() + ": " + m.getText())
                .toList();
        String echange = triggerTexte != null && !triggerTexte.isBlank()
                ? (triggerPseudo != null ? triggerPseudo : "Un joueur")
                  + " a écrit : « " + ServiceChatIA.abbrege(triggerTexte, 140) + " »"
                : null;
        String texte = serviceChatIA.messageDebat(session, ia, nomsVivants, historiqueChat,
                carteObjet(ia), echange, botNomme);
        if (texte == null) {
            String gabarit = MESSAGES_IA[new Random().nextInt(MESSAGES_IA.length)];
            if (gabarit.contains("{cible}") && !autres.isEmpty()) {
                SessionPlayer cite = autres.get(new Random().nextInt(autres.size()));
                texte = gabarit.replace("{cible}", cite.getDisplayName());
            } else {
                texte = gabarit;
            }
        } else {
            // Garde-fou : le bot ne doit jamais révéler un rôle dans son message
            String bas = texte.toLowerCase();
            if (bas.contains("traître") || bas.contains("traitre")
                    || bas.contains("citoyen") || bas.contains("détective")
                    || bas.contains("detective")) {
                texte = MESSAGES_IA[new Random().nextInt(MESSAGES_IA.length)]
                        .replace("{cible}", autres.isEmpty() ? "personne"
                                : autres.get(new Random().nextInt(autres.size())).getDisplayName());
            }
        }

        // Les soupçons portés par les IA alimentent le vote comme ceux
        // des humains (D.5) — sinon leurs accusations ne pesaient jamais.
        noterAccusations(session, texte);

        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "chat");
        msg.put("userId", ia.getId());
        msg.put("pseudo", ia.getDisplayName());
        msg.put("text", texte);
        msg.put("isBot", true);
        msg.put("time", LocalDateTime.now().toString());
        return msg;
    }

    /** Objet de la carte commune du joueur (« emoji nom »), null pour le traître. */
    private String carteObjet(SessionPlayer p) {
        String t = p.getMissionTask();
        if (t == null || t.isBlank()) return null;
        try {
            jakarta.json.JsonObject o = jakarta.json.Json.createReader(
                    new java.io.StringReader(t)).readObject();
            if (!o.containsKey("objet")) return null;
            jakarta.json.JsonObject obj = o.getJsonObject("objet");
            return obj.getString("emoji", "") + " " + obj.getString("nom", "");
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Réaction d'un bot dans le chat après le résultat d'un vote —
     * les IA commentent les événements comme des joueurs humains.
     * Appelé après la diffusion de vote_result.
     */
    public void reactionVote(GameSession session, String roleExclu, boolean isTie) {
        if (session.getStatus() != GameSession.SessionStatus.RUNNING) return;
        List<SessionPlayer> bots = session.getPlayers().stream()
                .filter(p -> p.getIsBot() && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .toList();
        if (bots.isEmpty()) return;
        SessionPlayer bot = bots.get(new Random().nextInt(bots.size()));

        String[] options;
        if (session.getWinnerSide() != null) {
            options = new String[]{"🏁 La partie est terminée !",
                    "🎮 Thanks pour la partie, à la prochaine !"};
        } else if (isTie) {
            options = new String[]{"🤝 Égalité ! On revote — restons vigilants.",
                    "😬 Personne n'est sorti, on refait le vote !"};
        } else if ("TRAITOR".equals(roleExclu)) {
            options = new String[]{"🎉 On l'a démasqué ! C'était bien le traître.",
                    "🔥 Excellent vote — on avance !"};
        } else {
            options = new String[]{"😬 Dommage, c'était un innocent...",
                    "💔 On s'est trompé — les traîtres sont toujours en jeu."};
        }
        String texte = options[new Random().nextInt(options.length)];

        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "chat");
        msg.put("userId", bot.getId());
        msg.put("pseudo", bot.getDisplayName());
        msg.put("text", texte);
        msg.put("isBot", true);
        msg.put("time", LocalDateTime.now().toString());
        com.mysterycity.websocket.SalleWebSocket.diffuser(session.getSessionCode(), msg);
    }

    /**
     * IA enquête aléatoirement — phase enquête (D.5).
     * @param session Session de jeu
     */
    @Transactional
    public void faireEnqueterLesIA(GameSession session) {
        TraitorRound round = roundCourant(session);
        if (round == null || round.getStatus() != TraitorRound.RoundStatus.DISCUSSION) return;

        List<SessionPlayer> detecteursIA = session.getPlayers().stream()
                .filter(p -> p.getIsBot() && p.getRole() == SessionPlayer.PlayerRole.DETECTIVE
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .toList();
        for (SessionPlayer ia : detecteursIA) {
            if (compterEnquetesPartie(session.getId()) >= MAX_ENQUETES_PAR_PARTIE) break;
            List<SessionPlayer> cibles = session.getPlayers().stream()
                    .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE
                            && !p.getId().equals(ia.getId()))
                    .toList();
            if (cibles.isEmpty()) break;
            SessionPlayer cible = cibles.get(new Random().nextInt(cibles.size()));
            ia.setInvestigationsUsed(ia.getInvestigationsUsed() + 1);
            ia.setLastInvestigationRound(round.getId());
            sessionPlayerDAO.update(ia);
        }
    }

    // ------------------------------------------------------------------
    // TB-09 : Rejouer et fin de room (TB-11)
    // ------------------------------------------------------------------

    /**
     * Remet la room en lobby pour rejouer — P17 / TR31.
     * @param idSession ID de la session
     * @return La session réinitialisée
     */
    @Transactional
    public GameSession rejouer(Long idSession) {
        GameSession session = gameSessionDAO.findById(idSession)
                .orElseThrow(() -> new IllegalArgumentException("Session introuvable"));

        session.setStatus(GameSession.SessionStatus.LOBBY);
        session.setCurrentRound(0);
        session.setWinnerSide(null);
        session.setGameResult(null);
        session.setStartedAt(null);
        session.setEndedAt(null);
        session.setConsecutiveTies(0);
        session.setCurrentPhase(null);
        session.setPhaseEndsAt(null);

        for (SessionPlayer joueur : session.getPlayers()) {
            // Les joueurs partis (LEFT) ou remplacés (REPLACED_BY_BOT) ne
            // reviennent pas en jeu ; les exclus sont réactivés.
            if (joueur.getStatus() == SessionPlayer.PlayerStatus.LEFT
                    || joueur.getStatus() == SessionPlayer.PlayerStatus.REPLACED_BY_BOT) {
                continue;
            }
            joueur.setStatus(SessionPlayer.PlayerStatus.ALIVE);
            joueur.setIsAlive(true);
            joueur.setIsEliminated(false);
            joueur.setIsReady(false);
            joueur.setRole(null);
            joueur.setMission(null);
            joueur.setMissionTask(null);
            joueur.setXpEarned(0);
            joueur.setExcludedRound(null);
            joueur.setInvestigationsUsed(0);
            joueur.setLastInvestigationRound(null);
        }
        // Les rounds et votes sont conservés en base pour l'historique
        return gameSessionDAO.update(session);
    }

    /**
     * TB-10 : remplace un joueur déconnectu par une IA avec le même rôle — D.9.
     * @param idSessionJoueur ID du SessionPlayer déconnecté
     */
    @Transactional
    public void remplacerParIA(Long idSessionJoueur) {
        SessionPlayer joueur = sessionPlayerDAO.findById(idSessionJoueur).orElse(null);
        if (joueur == null || joueur.getIsBot()) return;
        joueur.setIsBot(true);
        joueur.setDisplayName(joueur.getDisplayName() + " (IA)");
        joueur.setStatus(SessionPlayer.PlayerStatus.REPLACED_BY_BOT);
        joueur.setLeftAt(LocalDateTime.now());
        sessionPlayerDAO.update(joueur);
    }

    /**
     * Vérifie s'il reste au moins un humain dans la partie — sinon annulation (TR32).
     * @param idSession ID de la session
     */
    @Transactional
    public void verifierHumainsRestants(Long idSession) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null || session.getStatus() != GameSession.SessionStatus.RUNNING) return;
        boolean resteHumain = session.getPlayers().stream()
                .anyMatch(p -> !p.getIsBot() && p.getPlayer() != null
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE
                        && p.getLeftAt() == null);
        if (!resteHumain) {
            session.setStatus(GameSession.SessionStatus.CANCELLED);
            session.setEndedAt(LocalDateTime.now());
            gameSessionDAO.update(session);
        }
    }
}
