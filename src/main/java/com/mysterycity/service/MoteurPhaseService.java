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

    // Durées configurables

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

    @Inject
    private MoteurPhaseService self;

    @Resource
    private ManagedScheduledExecutorService executeur;

    // Démarre la diffusion

    public void demarrerPartieTraitre(Long idSession) {
        Optional<GameSession> opt = gameSessionDAO.findById(idSession);
        if (opt.isEmpty()) return;
        String code = opt.get().getSessionCode();

        // Countdown 3-2-1 avant game_started
        for (int n = 3; n >= 1; n--) {
            int valeur = n;
            executeur.schedule(() -> SalleWebSocket.diffuser(code,
                    Map.of("type", "countdown", "value", valeur)), 3 - n, TimeUnit.SECONDS);
        }
        executeur.schedule(() -> self.demarrerDiffuse(idSession), 3, TimeUnit.SECONDS);
    }

    // Démarre la diffusion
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

        // Rôle en privé
        for (SessionPlayer p : session.getPlayers()) {
            if (p.getIsBot() || p.getPlayer() == null) continue;
            Map<String, Object> roleMsg = new HashMap<>();
            roleMsg.put("type", "role_assigned");
            roleMsg.put("role", p.getRole() != null ? p.getRole().name() : null);
            if (p.getRole() == SessionPlayer.PlayerRole.TRAITOR) {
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

        jeuTraitreService.envoyerMissionsInitiales(session);

        self.entreePhase(idSession, INVESTIGATION, regles.entier("duree_investigation"), 1);
    }

    // Filet de sécurité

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

    // Machine à phases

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

        // Détectives IA enquêtent
        if (INVESTIGATION.equals(phase)) {
            jeuTraitreService.faireEnqueterLesIA(session);
            // Nouvelle carte par round
            jeuTraitreService.nouvelleRondeCartes(session);
            // Discussion: les IA envoient 1 à 3 messages chacun
            self.programmerChatIA(idSession);
        }

        executeur.schedule(() -> self.avancerPhase(idSession), dureeSecondes, TimeUnit.SECONDS);
    }

    // Avance à la phase suivante
    @Transactional
    public void avancerPhase(Long idSession) {
        // Verrou anti-concurrence
        GameSession session = gameSessionDAO.findByIdForUpdate(idSession).orElse(null);
        if (session == null || session.getStatus() != GameSession.SessionStatus.RUNNING) return;
        String phase = session.getCurrentPhase();
        if (phase == null || FINISHED.equals(phase)) return;

        // N'avance pas trop tôt
        if (session.getPhaseEndsAt() != null
                && LocalDateTime.now().isBefore(session.getPhaseEndsAt())) {
            return;
        }

        int round = session.getCurrentRound() != null ? session.getCurrentRound() : 1;
        TraitorRound roundCourant = jeuTraitreService.roundCourant(session);

        switch (phase) {
            case INSTRUCTIONS ->
                self.entreePhase(idSession, INVESTIGATION, regles.entier("duree_investigation"), round);

            case INVESTIGATION -> {
                if (roundCourant != null) {
                    jeuTraitreService.commencerVote(roundCourant.getId());
                }
                self.entreePhase(idSession, VOTE, regles.entier("duree_vote"), round);
                // Bots votent après délai
                self.programmerVotesIA(idSession);
            }

            case VOTE -> {
                if (roundCourant != null) {
                    jeuTraitreService.faireVoterLesIA(session);
                    Map<String, Object> resultat = jeuTraitreService.cloturerVote(roundCourant.getId());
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
                // Vote peut finir la partie
                self.entreePhase(idSession, RESULT, regles.entier("duree_resultat"), round);
            }

            case RESULT -> {
                GameSession fin = gameSessionDAO.findById(idSession).orElse(session);
                if (fin.getStatus() == GameSession.SessionStatus.FINISHED) {
                    terminerPartie(fin);
                    return;
                }
                if (fin.getCurrentRound() >= fin.getTotalRounds()) {
                    long traitresVivants = fin.getPlayers().stream()
                            .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE
                                    && p.getRole() == SessionPlayer.PlayerRole.TRAITOR)
                            .count();
                    String campVainqueur = traitresVivants > 0 ? "TRAITORS" : "INNOCENTS";
                    jeuTraitreService.terminerPartie(fin, campVainqueur);
                    terminerPartie(fin);
                    return;
                }
                // Ouvre le round suivant
                int prochainRound = fin.getCurrentRound() + 1;
                fin.setCurrentRound(prochainRound);
                TraitorRound nouveau = new TraitorRound(fin, prochainRound);
                nouveau.setStartedAt(LocalDateTime.now());
                traitorRoundDAO.create(nouveau);
                gameSessionDAO.update(fin);
                self.entreePhase(idSession, INVESTIGATION,
                        regles.entier("duree_investigation"), prochainRound);
            }

            default -> {  }
        }
    }

    // Clôture vote anticipé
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

        session.setPhaseEndsAt(LocalDateTime.now().minusSeconds(1));
        gameSessionDAO.update(session);
        self.avancerPhase(idSession);
    }

    // Programme votes IA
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

    // Programme chat IA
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

    // Diffuse message IA
    private void diffuserMessageIA(Long idSession) {
        Map<String, Object> msg = jeuTraitreService.messageIA(idSession);
        if (msg == null) return;
        gameSessionDAO.findById(idSession)
                .ifPresent(s -> SalleWebSocket.diffuser(s.getSessionCode(), msg));
    }

    // Diffuse résultat du vote
    private void diffuserResultatVote(GameSession session, TraitorRound round, Map<String, Object> resultat) {
        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "vote_result");
        msg.put("round", round.getRoundNumber());
        msg.put("excludedPlayerId", resultat.get("excludedPlayerId"));
        // Rôle révélé après vote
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
        Map<Long, Integer> voix = new HashMap<>();
        round.getVotes().forEach(v -> {
            if (v.getTarget() != null) voix.merge(v.getTarget().getId(), 1, Integer::sum);
        });
        msg.put("voteCounts", voix);
        SalleWebSocket.diffuser(session.getSessionCode(), msg);

        if (round.getExcludedPlayerId() != null) {
            session.getPlayers().stream()
                    .filter(p -> p.getId().equals(round.getExcludedPlayerId()))
                    .findFirst()
                    .map(jeuTraitreService::carteDeExclu)
                    .ifPresent(carte -> SalleWebSocket.diffuser(session.getSessionCode(), carte));
        }

        // Bot réagit au résultat
        jeuTraitreService.reactionVote(session, roleExclu,
                Boolean.TRUE.equals(resultat.get("isTie")));
    }

    // Termine la partie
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

        // Révèle la carte commune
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
            }
        }

        session.setCurrentPhase(FINISHED);
        session.setPhaseEndsAt(null);
        gameSessionDAO.update(session);
        SalleWebSocket.diffuser(code, Map.of("type", "phase_ended", "phase", FINISHED));

        SalleWebSocket.effacerHistoriqueChat(code);
    }
}

