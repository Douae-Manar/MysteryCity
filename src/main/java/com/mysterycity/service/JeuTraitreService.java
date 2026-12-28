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

    @Inject
    private MoteurPhaseService moteurPhaseService;

    @Inject
    private GenerateurQuestionsIA generateurIA;

    // XP configurables
    private static final int MAX_ENQUETES_PAR_PARTIE = 2;
    private static final int MAX_PARTIES_XP_PAR_JOUR = 5;

    private static final Map<Long, Map<Long, Integer>> ACCUSATIONS = new ConcurrentHashMap<>();

    // Messages types IA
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

    private static final Map<Long, Long> DERNIERE_REPONSE_IA = new ConcurrentHashMap<>();
    private static final long DELAI_REPONSE_IA_MS = 4000;

    // Lancement et rôles

    // Démarre la partie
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

        // Tirage uniforme
        attribuerRoles(session);

        session.setStatus(GameSession.SessionStatus.RUNNING);
        session.setStartedAt(LocalDateTime.now());
        session.setCurrentRound(1);

        TraitorRound round = new TraitorRound(session, 1);
        round.setStartedAt(LocalDateTime.now());
        traitorRoundDAO.create(round);

        GameSession lancee = gameSessionDAO.update(session);
        attribuerMissionsIA(lancee);
        return lancee;
    }

    // Attribue missions aux IA
    private void attribuerMissionsIA(GameSession session) {
        List<SessionPlayer> innocents = session.getPlayers().stream()
                .filter(p -> p.getRole() != null
                        && p.getRole() != SessionPlayer.PlayerRole.TRAITOR
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .collect(Collectors.toList());
        if (innocents.isEmpty()) return;

        // Une carte commune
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

    }

    // Distribue missions initiales
    public void envoyerMissionsInitiales(GameSession session) {
        for (SessionPlayer joueur : session.getPlayers()) {
            if (joueur.getIsBot() || joueur.getPlayer() == null) continue;
            Map<String, Object> msg = new HashMap<>();
            msg.put("type", "secret_mission");
            if (joueur.getRole() == SessionPlayer.PlayerRole.TRAITOR
                    || joueur.getMission() == null) {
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

    // Carte commune du Sceau

    private static final String[][] OBJETS_CARTE = {
            {"🗼", "une tour"}, {"🕯️", "une bougie"}, {"⚓", "une ancre"},
            {"🍄", "un champignon"}, {"🐉", "un dragon"}, {"🔔", "une cloche"},
            {"🌙", "une lune"}, {"⚔️", "une épée"}, {"🧭", "une boussole"},
            {"🕰️", "une horloge"}, {"🦅", "un aigle"}, {"🐚", "un coquillage"},
            {"🗝️", "une clé"}, {"🏰", "un château"}, {"🌋", "un volcan"},
            {"🐙", "une pieuvre"}, {"📚", "une pile de livres"}, {"🎭", "un masque"}
    };

    // Tire la carte commune
    private jakarta.json.JsonObject genererCarte() {
        jakarta.json.JsonObject ia = generateurIA.genererObjetCarte();
        if (ia != null) return ia;
        String[] o = OBJETS_CARTE[new java.util.Random().nextInt(OBJETS_CARTE.length)];
        return jakarta.json.Json.createObjectBuilder()
                .add("emoji", o[0]).add("nom", o[1]).build();
    }

    // Sérialise la tâche carte
    private String tacheCarteJson(jakarta.json.JsonObject carte) {
        return jakarta.json.Json.createObjectBuilder()
                .add("type", "CARTE")
                .add("mission", "Le Sceau de la Cité")
                .add("objet", carte)
                .add("revealed", false)
                .build().toString();
    }

    // Expose la tâche publique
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

    // Nouvelle ronde de cartes
    @Transactional
    public void nouvelleRondeCartes(GameSession session) {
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

    // Carte commune de la salle
    public Map<String, Object> carteCommune(GameSession session) {
        return session.getPlayers().stream()
                .map(SessionPlayer::getMissionTask)
                .filter(t -> t != null && t.contains("\"CARTE\""))
                .findFirst()
                .map(this::tachePublique)
                .map(pub -> (Map<String, Object>) pub.get("objet"))
                .orElse(null);
    }

    // Révèle un fragment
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

    // Carte du joueur exclu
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

    // Notifie début de partie
    private void notifierDebutPartie(GameSession session) {
    }

    // Complète avec des IA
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

    // Attribue les rôles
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

    // Répartit rôles équitablement
    private List<SessionPlayer> attribuerRoleEquitable(List<SessionPlayer> candidats,
            int nombre, SessionPlayer.PlayerRole role, Long sessionId) {
        if (nombre <= 0 || candidats.isEmpty()) return candidats;
        java.util.Random hasard = new java.util.Random();

        Map<SessionPlayer, Long> priorites = new java.util.IdentityHashMap<>();
        for (SessionPlayer p : candidats) {
            if (p.getIsBot() || p.getPlayer() == null) {
                priorites.put(p, (long) hasard.nextInt(365)); // bots: aléatoire
            } else {
                LocalDateTime dernier = sessionPlayerDAO
                        .findDerniereAttributionRole(p.getPlayer().getId(), role, sessionId)
                        .orElse(null);
                priorites.put(p, dernier == null ? Long.MAX_VALUE
                        : java.time.Duration.between(dernier, LocalDateTime.now()).toDays() + 1);
            }
        }

        List<SessionPlayer> tries = new ArrayList<>(candidats);
        tries.sort(Comparator.comparingLong(p -> -priorites.get(p))); // stable: ex æquo = ordre du shuffle
        int attribues = Math.min(nombre, tries.size());
        for (int i = 0; i < attribues; i++) {
            tries.get(i).setRole(role);
        }
        return new ArrayList<>(tries.subList(attribues, tries.size()));
    }

    // Vote et égalités

    // Enregistre un vote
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
            // Spectateur: pas de vote
            throw new IllegalStateException("exclu_ne_peut_pas_voter");
        }
        if (votant.getStatus() != SessionPlayer.PlayerStatus.ALIVE
                || votant.getLeftAt() != null) {
            throw new IllegalStateException("forbidden_action");
        }
        if (!votant.getGameSession().getId().equals(session.getId())) {
            throw new IllegalStateException("forbidden_action");
        }

        // Cible: null = passer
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
        }

        // Dernier vote fait foi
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

    // Vote déjà exprimé
    public boolean voteDejaExprime(Long idSession, Long idSessionJoueur) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null) return false;
        TraitorRound round = roundCourant(session);
        if (round == null) return false;
        return traitorVoteDAO.findByRoundAndVoter(round.getId(), idSessionJoueur).isPresent();
    }

    // Round courant
    public TraitorRound roundCourant(GameSession session) {
        return traitorRoundDAO.findBySession(session.getId()).stream()
                .filter(r -> r.getStatus() == TraitorRound.RoundStatus.DISCUSSION
                        || r.getStatus() == TraitorRound.RoundStatus.VOTING)
                .findFirst()
                .orElse(null);
    }

    // Ouvre la phase vote
    @Transactional
    public void commencerVote(Long idRound) {
        TraitorRound round = traitorRoundDAO.findById(idRound)
                .orElseThrow(() -> new IllegalArgumentException("Round introuvable"));
        if (round.getStatus() == TraitorRound.RoundStatus.DISCUSSION) {
            round.startVoting();
            traitorRoundDAO.update(round);
        }
    }

    // Compte et clôture les votes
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

        // Compte les votes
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
        ACCUSATIONS.remove(round.getId()); // purge: plus utile après le vote

        // Égalités remises à zéro
        if (excluId != null) {
            session.setConsecutiveTies(0);
        } else {
            session.setConsecutiveTies(session.getConsecutiveTies() + 1);
        }
        gameSessionDAO.update(session);

        // Vérification des conditions de victoire —
        verifierFinDePartie(session);

        Map<String, Object> resultat = new HashMap<>();
        resultat.put("excludedPlayerId", excluId);
        resultat.put("isTie", egalite);
        resultat.put("winnerSide", session.getWinnerSide());
        return resultat;
    }

    // Vérifie conditions victoire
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

    // Termine la partie
    @Transactional
    public void terminerPartie(GameSession session, String campVainqueur) {
        if (session.getStatus() == GameSession.SessionStatus.FINISHED) return;

        session.setWinnerSide(campVainqueur);
        session.setGameResult(campVainqueur.equals("INNOCENTS") ? "INNOCENTS_WIN" : "TRAITORS_WIN");
        session.setStatus(GameSession.SessionStatus.FINISHED);
        session.setEndedAt(LocalDateTime.now());
        gameSessionDAO.update(session);

        attribuerXp(session, campVainqueur);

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

    // Distribue l'XP
    private void attribuerXp(GameSession session, String campVainqueur) {
        boolean majoritairementIA = session.getPlayers().stream()
                .filter(p -> !p.getIsBot() && p.getPlayer() != null)
                .count() <= 1;

        boolean innocentsGagnent = "INNOCENTS".equals(campVainqueur);

        for (SessionPlayer joueur : session.getPlayers()) {
            if (joueur.getIsBot() || joueur.getPlayer() == null) continue; // les IA ne gagnent pas d'XP

            boolean aGagne = (joueur.getRole() == SessionPlayer.PlayerRole.TRAITOR) != innocentsGagnent;
            int xp = aGagne ? regles.entier("xp_pre_victoire") : regles.entier("xp_defaite");

            // XP réduit si déjà gagné
            if (aGagne && aDejaGagne(session.getId(), joueur.getPlayer().getId())) {
                xp = regles.entier("xp_victoire_suivante");
            }
            // Partie sans autre humain: moitié arrondie
            if (majoritairementIA) {
                xp = xp / 2;
            }
            // Limite: 5 parties avec XP par jour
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

    // Déjà gagné cette session
    private boolean aDejaGagne(Long idSession, Long idJoueur) {
        return gameSessionDAO.findFinishedByPlayer(idJoueur).stream()
                .filter(s -> s.getId() != null && !s.getId().equals(idSession)
                        && s.getWinnerSide() != null)
                .anyMatch(s -> aGagneCettePartie(s, idJoueur));
    }

    // Victoire sur cette partie
    private boolean aGagneCettePartie(GameSession s, Long idJoueur) {
        boolean innocentsGagnent = "INNOCENTS".equals(s.getWinnerSide());
        return s.getPlayers().stream()
                .filter(p -> p.getPlayer() != null && p.getPlayer().getId().equals(idJoueur))
                .findFirst()
                .map(p -> (p.getRole() == SessionPlayer.PlayerRole.TRAITOR) != innocentsGagnent)
                .orElse(false);
    }

    // Compte victoires du jour
    private int compterPartiesXpAujourdhui(Long idJoueur) {
        LocalDateTime debutJour = LocalDateTime.now().toLocalDate().atStartOfDay();
        return (int) gameSessionDAO.countXpSessionsByPlayerSince(idJoueur, debutJour);
    }

    // Enquête détective

    // Enquête du détective
    @Transactional
    public Map<String, Object> enquete(Long idSession, Long idDetective, Long idCible) {
        GameSession session = gameSessionDAO.findById(idSession)
                .orElseThrow(() -> new IllegalArgumentException("Session introuvable"));
        if (session.getStatus() != GameSession.SessionStatus.RUNNING) {
            throw new IllegalStateException("invalid_phase");
        }

        SessionPlayer detective = sessionPlayerDAO.findById(idDetective)
                .orElseThrow(() -> new IllegalArgumentException("Détective introuvable"));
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
        // Enquêtes en phase enquête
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

    // Compte les enquêtes
    private int compterEnquetesPartie(Long idSession) {
        return sessionPlayerDAO.findBySession(idSession).stream()
                .mapToInt(p -> p.getInvestigationsUsed() != null ? p.getInvestigationsUsed() : 0)
                .sum();
    }

    // Comportement IA

    // IA votent à la clôture
    @Transactional
    public void faireVoterLesIA(GameSession session) {
        TraitorRound round = roundCourant(session);
        if (round == null || round.getStatus() != TraitorRound.RoundStatus.VOTING) return;

        List<SessionPlayer> vivants = session.getPlayers().stream()
                .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .toList();
        if (vivants.isEmpty()) return;

        // IA votent à la clôture
        Random random = new Random();
        for (SessionPlayer ia : vivants) {
            if (!ia.getIsBot()) continue;
            boolean aVote = round.getVotes().stream()
                    .anyMatch(v -> v.getVoter() != null && v.getVoter().getId().equals(ia.getId()));
            if (aVote) continue;
            deposerVoteIA(round, ia, vivants, random);
        }
    }

    // Programme vote IA différé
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

        // Clôture anticipée
        try {
            moteurPhaseService.cloturerVoteAnticipe(idSession);
        } catch (Exception ignore) {
            // Minuteur = filet de sécurité
        }
    }

    // Dépose le vote de l'IA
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
            // Détective IA vote traître
            Optional<SessionPlayer> traitre = candidats.stream()
                    .filter(p -> p.getRole() == SessionPlayer.PlayerRole.TRAITOR)
                    .findFirst();
            cible = traitre.orElse(candidats.get(random.nextInt(candidats.size())));
        } else if (!accusations.isEmpty()) {
            // IA vote le plus nommé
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

    // Note les accusations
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

    // Message IA de débat
    @Transactional
    public Map<String, Object> messageIA(Long idSession) {
        return messageIA(idSession, null, null);
    }

    // Réagit à un message
    @Transactional
    public Map<String, Object> messageIA(Long idSession, String triggerTexte, String triggerPseudo) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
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

        List<String> nomsVivants = autres.stream()
                .map(SessionPlayer::getDisplayName).toList();
        // Bot lit le chat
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
            // Bot ne révèle pas son rôle
            String bas = texte.toLowerCase();
            if (bas.contains("traître") || bas.contains("traitre")
                    || bas.contains("citoyen") || bas.contains("détective")
                    || bas.contains("detective")) {
                texte = MESSAGES_IA[new Random().nextInt(MESSAGES_IA.length)]
                        .replace("{cible}", autres.isEmpty() ? "personne"
                                : autres.get(new Random().nextInt(autres.size())).getDisplayName());
            }
        }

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

    // Objet de la carte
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

    // Réaction après exclusion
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

    // IA enquêtent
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

    // Rejouer et fin de room

    // Rejoue la partie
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
        // Historique conservé
        return gameSessionDAO.update(session);
    }

    // Remplace par une IA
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

    // Vérifie humains restants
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

