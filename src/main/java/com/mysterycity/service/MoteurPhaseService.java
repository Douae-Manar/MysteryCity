package com.mysterycity.service;

import com.mysterycity.dao.GameSessionDAO;
import com.mysterycity.dao.TraitorRoundDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.GameSession;
import com.mysterycity.entity.SessionPlayer;
import com.mysterycity.entity.TraitorRound;
import com.mysterycity.entity.User;
import com.mysterycity.websocket.SalleWebSocket;
import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;

/**
 * Moteur de phases serveur pour "Le Traître" — TB-04 / BK-25.
 * Fait avancer la partie sur minuteur : INSTRUCTIONS (20 s) → ROLE_REVEAL (10 s)
 * → pour chaque round : INVESTIGATION (15 s) → DEBATE (debateSeconds)
 * → VOTE (30 s) → RESULT (10 s) → round suivant ou fin de partie.
 * Le temps est vérifié côté serveur à chaque transition ; le polling
 * GET /api/rooms/{code}/etat sert de filet de sécurité (verifierEtAvancer).
 */
@ApplicationScoped
public class MoteurPhaseService {

    // Phases (stockées dans GameSession.currentPhase)
    public static final String INSTRUCTIONS = "INSTRUCTIONS";
    public static final String ROLE_REVEAL = "ROLE_REVEAL";
    public static final String INVESTIGATION = "INVESTIGATION";
    public static final String DEBATE = "DEBATE";
    public static final String VOTE = "VOTE";
    public static final String RESULT = "RESULT";
    public static final String FINISHED = "FINISHED";

    // Les durées sont configurables par l'admin (ParametreJeu — BK-20)

    @Inject
    private GameSessionDAO gameSessionDAO;

    @Inject
    private TraitorRoundDAO traitorRoundDAO;

    @Inject
    private JeuTraitreService jeuTraitreService;

    @Inject
    private UserDAO userDAO;

    @Inject
    private NotificationService notificationService;

    @Inject
    private ReglesJeuService regles;

    // Auto-injection via le proxy client : garantit que les transitions
    // planifiées s'exécutent chacune dans leur propre transaction JTA.
    @Inject
    private MoteurPhaseService self;

    @Resource
    private ManagedScheduledExecutorService executeur;

    // ------------------------------------------------------------------
    // Point d'entrée : appelé après JeuTraitreService.demarrerPartie
    // ------------------------------------------------------------------

    /**
     * Démarre le moteur : game_started, role_assigned privés, phase INSTRUCTIONS.
     * @param idSession ID de la session
     */
    public void demarrerPartieTraitre(Long idSession) {
        Optional<GameSession> opt = gameSessionDAO.findById(idSession);
        if (opt.isEmpty()) return;
        String code = opt.get().getSessionCode();

        // Countdown 3-2-1 avant game_started (D.7)
        for (int n = 3; n >= 1; n--) {
            int valeur = n;
            executeur.schedule(() -> SalleWebSocket.diffuser(code,
                    Map.of("type", "countdown", "value", valeur)), 3 - n, TimeUnit.SECONDS);
        }
        executeur.schedule(() -> self.demarrerDiffuse(idSession), 3, TimeUnit.SECONDS);
    }

    /** Diffuse game_started + rôles privés puis entre en phase INSTRUCTIONS. */
    @Transactional
    public void demarrerDiffuse(Long idSession) {
        Optional<GameSession> opt = gameSessionDAO.findById(idSession);
        if (opt.isEmpty()) return;
        GameSession session = opt.get();
        String code = session.getSessionCode().toUpperCase().trim(); // normalisation pour SALLES

        Map<String, Object> demarrage = new HashMap<>();
        demarrage.put("type", "game_started");
        demarrage.put("code", code);
        demarrage.put("totalRounds", session.getTotalRounds());
        demarrage.put("maxPlayers", session.getMaxPlayers());
        SalleWebSocket.diffuser(code, demarrage);

        // Rôle envoyé en privé à chaque joueur humain — jamais aux autres (RG10)
        for (SessionPlayer p : session.getPlayers()) {
            if (p.getIsBot() || p.getPlayer() == null) continue;
            Map<String, Object> roleMsg = new HashMap<>();
            roleMsg.put("type", "role_assigned");
            roleMsg.put("role", p.getRole() != null ? p.getRole().name() : null);
            if (p.getRole() == SessionPlayer.PlayerRole.TRAITOR) {
                // Le traître connaît TOUS ses complices (id + nom) pour ne
                // pas voter contre eux — le serveur refuse déjà ces votes.
                List<Map<String, Object>> allies = session.getPlayers().stream()
                        .filter(a -> a != p && a.getRole() == SessionPlayer.PlayerRole.TRAITOR)
                        .map(a -> {
                            Map<String, Object> m = new HashMap<>();
                            m.put("playerId", a.getId());
                            m.put("name", a.getDisplayName());
                            return m;
                        })
                        .toList();
                if (!allies.isEmpty()) {
                    roleMsg.put("allies", allies);
                }
            }
            SalleWebSocket.envoyerPrive(p.getPlayer().getId(), roleMsg);
        }

        // Ordre logique : APRÈS les rôles, on envoie la carte du Sceau
        // à chaque joueur (secret_mission) — le traître reçoit hasMission:false.
        jeuTraitreService.envoyerMissionsInitiales(session);

        // Phase INSTRUCTIONS supprimée : les rôles et cartes sont déjà
        // envoyés en privé — on entre directement dans la phase de jeu.
        self.entreePhase(idSession, INVESTIGATION, regles.entier("duree_investigation"), 1);
    }

    // ------------------------------------------------------------------
    // Filet de sécurité : appelé par GET /api/rooms/{code}/etat
    // ------------------------------------------------------------------

    /**
     * Si la phase courante est expirée, déclenche la transition immédiatement
     * (le minuteur planifié reste la voie normale — TB-04).
     */
    public void verifierEtAvancer(Long idSession) {
        Optional<GameSession> opt = gameSessionDAO.findById(idSession);
        if (opt.isEmpty()) return;
        GameSession session = opt.get();
        if (session.getStatus() != GameSession.SessionStatus.RUNNING
                || session.getCurrentPhase() == null
                || FINISHED.equals(session.getCurrentPhase())) {
            return;
        }
        if (session.getPhaseEndsAt() != null
                && LocalDateTime.now().isBefore(session.getPhaseEndsAt())) {
            return; // phase encore en cours
        }
        self.avancerPhase(idSession);
    }

    // ------------------------------------------------------------------
    // Machine à phases
    // ------------------------------------------------------------------

    /**
     * Entre dans une phase : met à jour la session, diffuse phase_started
     * et planifie la transition suivante.
     */
    @Transactional
    public void entreePhase(Long idSession, String phase, int dureeSecondes, int round) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null) return;

        LocalDateTime fin = LocalDateTime.now().plusSeconds(dureeSecondes);
        session.setCurrentPhase(phase);
        session.setPhaseEndsAt(fin);
        gameSessionDAO.update(session);

        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "phase_started");
        msg.put("phase", phase);
        msg.put("round", round);
        msg.put("endsAt", fin.atZone(ZoneId.systemDefault()).toOffsetDateTime().toString());
        msg.put("durationSeconds", dureeSecondes);
        SalleWebSocket.diffuser(session.getSessionCode(), msg);

        // IA : chaque détective bot enquête une cible pendant la phase (TB-08)
        if (INVESTIGATION.equals(phase)) {
            jeuTraitreService.faireEnqueterLesIA(session);
            // Nouvelle carte commune à chaque round (Traître) — carte privée
            jeuTraitreService.nouvelleRondeCartes(session);
            // Discussion : les IA envoient 1 à 3 messages chacun (D.5)
            self.programmerChatIA(idSession);
        }

        executeur.schedule(() -> self.avancerPhase(idSession), dureeSecondes, TimeUnit.SECONDS);
    }

    /**
     * Transition de phase : appelée par le minuteur ou par verifierEtAvancer.
     * Chaque exécution est transactionnelle via le proxy self.
     */
    @Transactional
    public void avancerPhase(Long idSession) {
        // Verrou pessimiste : évite les transitions concurrentes (minuteur + polling)
        GameSession session = gameSessionDAO.findByIdForUpdate(idSession).orElse(null);
        if (session == null || session.getStatus() != GameSession.SessionStatus.RUNNING) return;
        String phase = session.getCurrentPhase();
        if (phase == null || FINISHED.equals(phase)) return;

        // Garde-fou : ne pas avancer si la phase n'est pas encore expirée
        if (session.getPhaseEndsAt() != null
                && LocalDateTime.now().isBefore(session.getPhaseEndsAt())) {
            return;
        }

        int round = session.getCurrentRound() != null ? session.getCurrentRound() : 1;
        TraitorRound roundCourant = jeuTraitreService.roundCourant(session);

        switch (phase) {
            // INSTRUCTIONS inclut la révélation des rôles (déjà envoyés
            // en privé au démarrage) — on passe directement à l'enquête.
            case INSTRUCTIONS ->
                self.entreePhase(idSession, INVESTIGATION, regles.entier("duree_investigation"), round);

            case INVESTIGATION -> {
                // Enquête ET débat fusionnés : une seule phase de
                // discussion (chat ouvert + enquêtes détective) puis vote.
                if (roundCourant != null) {
                    jeuTraitreService.commencerVote(roundCourant.getId());
                }
                self.entreePhase(idSession, VOTE, regles.entier("duree_vote"), round);
                // IA : chaque bot vote entre 5 et 25 s après l'ouverture (D.5)
                self.programmerVotesIA(idSession);
            }

            case VOTE -> {
                if (roundCourant != null) {
                    jeuTraitreService.faireVoterLesIA(session);
                    Map<String, Object> resultat = jeuTraitreService.cloturerVote(roundCourant.getId());
                    // Égalité au 1er vote → re-vote : on reste en phase VOTE
                    // avec les mêmes joueurs (les votes ont été effacés).
                    if (Boolean.TRUE.equals(resultat.get("revote"))) {
                        Map<String, Object> msgRevote = new HashMap<>();
                        msgRevote.put("type", "vote_result");
                        msgRevote.put("round", roundCourant.getRoundNumber());
                        msgRevote.put("isTie", true);
                        msgRevote.put("revote", true);
                        SalleWebSocket.diffuser(session.getSessionCode(), msgRevote);
                        self.entreePhase(idSession, VOTE, regles.entier("duree_vote"), round);
                        return;
                    }
                    diffuserResultatVote(session, roundCourant, resultat);
                }
                // cloturerVote peut terminer la partie (conditions de victoire D.1)
                self.entreePhase(idSession, RESULT, regles.entier("duree_resultat"), round);
            }

            case RESULT -> {
                GameSession fin = gameSessionDAO.findById(idSession).orElse(session);
                if (fin.getStatus() == GameSession.SessionStatus.FINISHED) {
                    terminerPartie(fin);
                    return;
                }
                // Limite de rounds : si on atteint totalRounds (5), départage
                // et terminaison pour éviter les parties infinies (M2).
                if (fin.getCurrentRound() >= fin.getTotalRounds()) {
                    // Si des traîtres sont encore vivants, ils ont gagné
                    // (non démasqués) ; sinon les innocents gagnent.
                    long traitresVivants = fin.getPlayers().stream()
                            .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE
                                    && p.getRole() == SessionPlayer.PlayerRole.TRAITOR)
                            .count();
                    String campVainqueur = traitresVivants > 0 ? "TRAITORS" : "INNOCENTS";
                    jeuTraitreService.terminerPartie(fin, campVainqueur);
                    terminerPartie(fin);
                    return;
                }
                // Round suivant : currentRound + nouveau TraitorRound en DISCUSSION
                int prochainRound = fin.getCurrentRound() + 1;
                fin.setCurrentRound(prochainRound);
                TraitorRound nouveau = new TraitorRound(fin, prochainRound);
                nouveau.setStartedAt(LocalDateTime.now());
                traitorRoundDAO.create(nouveau);
                gameSessionDAO.update(fin);
                self.entreePhase(idSession, INVESTIGATION,
                        regles.entier("duree_investigation"), prochainRound);
            }

            default -> { /* phase inconnue : ignorée */ }
        }
    }

    /**
     * Clôture anticipée du vote : appelée à chaque vote reçu. Si TOUS les
     * joueurs vivants ont voté (y compris "Passer"), on avance immédiatement
     * vers RESULT au lieu d'attendre la fin du minuteur (duree_vote).
     * Le détail des voix par joueur est diffusé par la transition normale.
     */
    @Transactional
    public void cloturerVoteAnticipe(Long idSession) {
        GameSession session = gameSessionDAO.findByIdForUpdate(idSession).orElse(null);
        if (session == null
                || session.getStatus() != GameSession.SessionStatus.RUNNING
                || !VOTE.equals(session.getCurrentPhase())) {
            return;
        }
        TraitorRound round = jeuTraitreService.roundCourant(session);
        if (round == null
                || round.getStatus() != TraitorRound.RoundStatus.VOTING) {
            return;
        }
        long nbVotes = round.getVotes().size();
        long nbAttendus = session.getPlayers().stream()
                .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .count();
        if (nbVotes < nbAttendus) return;

        // Marque la phase comme expirée puis déclenche la transition
        // normale (cloturerVote → vote_result → phase RESULT).
        session.setPhaseEndsAt(LocalDateTime.now().minusSeconds(1));
        gameSessionDAO.update(session);
        self.avancerPhase(idSession);
    }

    /**
     * Planifie les votes des IA : chaque bot vote aléatoirement entre
     * 5 et 25 s après l'ouverture de la phase VOTE (D.5, TB-08).
     */
    public void programmerVotesIA(Long idSession) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null) return;
        java.util.Random hasard = new java.util.Random();
        for (SessionPlayer bot : session.getPlayers()) {
            if (!bot.getIsBot()
                    || bot.getStatus() != SessionPlayer.PlayerStatus.ALIVE) continue;
            int delai = 5 + hasard.nextInt(21); // 5–25 s
            executeur.schedule(() -> jeuTraitreService.voteIADiffere(idSession, bot.getId()),
                    delai, TimeUnit.SECONDS);
        }
    }

    /**
     * Planifie les messages de chat des IA pendant le débat : 1 à 3 messages
     * par bot, diffusés aléatoirement entre 5 et 60 s (D.5, TB-08).
     */
    public void programmerChatIA(Long idSession) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null) return;
        java.util.Random hasard = new java.util.Random();
        int nbBots = (int) session.getPlayers().stream()
                .filter(p -> p.getIsBot()
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .count();
        for (int i = 0; i < nbBots; i++) {
            int nbMessages = 1 + hasard.nextInt(3); // 1–3 messages par IA
            for (int m = 0; m < nbMessages; m++) {
                int delai = 5 + hasard.nextInt(56); // 5–60 s
                executeur.schedule(() -> diffuserMessageIA(idSession), delai, TimeUnit.SECONDS);
            }
        }
    }

    /** Demande un message IA et le diffuse si la phase débat est toujours active. */
    private void diffuserMessageIA(Long idSession) {
        Map<String, Object> msg = jeuTraitreService.messageIA(idSession);
        if (msg == null) return;
        gameSessionDAO.findById(idSession)
                .ifPresent(s -> SalleWebSocket.diffuser(s.getSessionCode(), msg));
    }

    /**
     * Diffuse vote_result après clôture du vote (D.7 phase 6).
     * Inclut le rôle de l'exclu (révélé uniquement à ce moment — RG10).
     */
    private void diffuserResultatVote(GameSession session, TraitorRound round, Map<String, Object> resultat) {
        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "vote_result");
        msg.put("round", round.getRoundNumber());
        msg.put("excludedPlayerId", resultat.get("excludedPlayerId"));
        // Rôle de l'exclu : résolu côté serveur, jamais avant la fin du vote
        String roleExclu = round.getExcludedPlayerId() != null
                ? session.getPlayers().stream()
                        .filter(p -> p.getId().equals(round.getExcludedPlayerId()))
                        .findFirst()
                        .map(p -> p.getRole() != null ? p.getRole().name() : null)
                        .orElse(null)
                : null;
        msg.put("excludedRole", roleExclu);
        msg.put("isTie", resultat.get("isTie"));
        msg.put("winnerSide", resultat.get("winnerSide"));
        msg.put("votes", round.getVotes().stream().map(v -> {
            Map<String, Object> vote = new HashMap<String, Object>();
            vote.put("voter", v.getVoter() != null ? v.getVoter().getId() : null);
            vote.put("target", v.getTarget() != null ? v.getTarget().getId() : null);
            return vote;
        }).toList());
        // Voix par joueur : {playerId: nbVoix} — affiché au résultat
        // sans révéler la carte de l'exclu dans ce message.
        Map<Long, Integer> voix = new HashMap<>();
        round.getVotes().forEach(v -> {
            if (v.getTarget() != null) voix.merge(v.getTarget().getId(), 1, Integer::sum);
        });
        msg.put("voteCounts", voix);
        SalleWebSocket.diffuser(session.getSessionCode(), msg);

        // Le joueur exclu sort du jeu : le serveur révèle SA carte à tous
        // (innocence prouvée ou bluff du traître). Pas de carte → rien.
        if (round.getExcludedPlayerId() != null) {
            session.getPlayers().stream()
                    .filter(p -> p.getId().equals(round.getExcludedPlayerId()))
                    .findFirst()
                    .map(jeuTraitreService::carteDeExclu)
                    .ifPresent(carte -> SalleWebSocket.diffuser(session.getSessionCode(), carte));
        }

        // Un bot réagit au résultat dans le chat — participation humaine
        jeuTraitreService.reactionVote(session, roleExclu,
                Boolean.TRUE.equals(resultat.get("isTie")));
    }

    /**
     * Fin de partie : game_ended public + xp_awarded privés + notifications.
     */
    private void terminerPartie(GameSession session) {
        String code = session.getSessionCode();

        List<Map<String, Object>> classement = session.getPlayers().stream().map(p -> {
            Map<String, Object> j = new HashMap<>();
            j.put("playerId", p.getId());
            j.put("pseudo", p.getDisplayName());
            j.put("isBot", p.getIsBot());
            // Rôles révélés uniquement en fin de partie
            j.put("role", p.getRole() != null ? p.getRole().name() : null);
            j.put("xpEarned", p.getXpEarned() != null ? p.getXpEarned() : 0);
            return j;
        }).toList();

        Map<String, Object> fin = new HashMap<>();
        fin.put("type", "game_ended");
        fin.put("code", code);
        fin.put("sessionId", session.getId()); // pour l'avis de fin de partie
        fin.put("winnerSide", session.getWinnerSide());
        fin.put("gameResult", session.getGameResult());
        fin.put("standings", classement);
        SalleWebSocket.diffuser(code, fin);

        // Fin de partie : révéler la carte commune du Sceau à tous
        Map<String, Object> carte = jeuTraitreService.carteCommune(session);
        if (carte != null) {
            Map<String, Object> reveal = new HashMap<>();
            reveal.put("type", "carte_reveal");
            reveal.put("pseudo", "🏛️ LE SCEAU");
            reveal.put("objet", carte);
            reveal.put("finale", true);
            SalleWebSocket.diffuser(code, reveal);
        }

        for (SessionPlayer p : session.getPlayers()) {
            if (p.getIsBot() || p.getPlayer() == null) continue;
            Long userId = p.getPlayer().getId();
            int xp = p.getXpEarned() != null ? p.getXpEarned() : 0;

            if (xp > 0) {
                SalleWebSocket.envoyerXpAwarded(userId, xp);
                // Notification XP/fin de partie désactivée (plus de spam) —
                // seules les invitations et messages admin restent actifs.
            }
        }

        session.setCurrentPhase(FINISHED);
        session.setPhaseEndsAt(null);
        gameSessionDAO.update(session);
        SalleWebSocket.diffuser(code, Map.of("type", "phase_ended", "phase", FINISHED));

        // Fin de partie : le chat de la partie est effacé (mémoire + BDD)
        // — un éventuel replay repart avec un historique vide.
        SalleWebSocket.effacerHistoriqueChat(code);
    }
}
