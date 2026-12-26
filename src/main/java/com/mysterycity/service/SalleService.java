package com.mysterycity.service;

import com.mysterycity.dao.GameSessionDAO;
import com.mysterycity.dao.NotificationDAO;
import com.mysterycity.dao.SessionPlayerDAO;
import com.mysterycity.dao.TraitorRoundDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.*;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.security.SecureRandom;
import java.time.ZoneId;
import java.util.*;

@ApplicationScoped
public class SalleService {

    @Inject
    private GameSessionDAO gameSessionDAO;

    @Inject
    private SessionPlayerDAO sessionPlayerDAO;

    @Inject
    private UserDAO userDAO;

    @Inject
    private NotificationDAO notificationDAO;

    @Inject
    private NotificationService notificationService;

    @Inject
    private LanceurAutoSalles lanceurAutoSalles;

    @Inject
    private TraitorRoundDAO traitorRoundDAO;

    private static final String CODE_CARACTERES = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom aleatoire = new SecureRandom();
    // Noms IA partagés
    static final String[] NOMS_IA = {"Nova", "Pixel", "Orion", "Luna", "Atlas", "Zéphyr", "Iris", "Colt", "Maya"};

    // Génère code de salle
    public String genererCode() {
        // Code unique
        for (int tentative = 0; tentative < 10; tentative++) {
            StringBuilder code = new StringBuilder(6);
            for (int i = 0; i < 6; i++) {
                code.append(CODE_CARACTERES.charAt(aleatoire.nextInt(CODE_CARACTERES.length())));
            }
            if (gameSessionDAO.findBySessionCode(code.toString()).isEmpty()) {
                return code.toString();
            }
        }
        throw new IllegalStateException("Impossible de générer un code de salle unique");
    }

    // Crée une salle
    @Transactional
    public GameSession creerSalle(Long idCreateur, GameSession.GameType typeJeu, int maxJoueurs,
                                  Integer dureeDebat, boolean avecRobots) {
        Optional<User> createur = userDAO.findById(idCreateur);
        if (createur.isEmpty()) {
            throw new IllegalArgumentException("Créateur introuvable");
        }

        if (typeJeu == GameSession.GameType.TRAITOR && (maxJoueurs < 6 || maxJoueurs > 10)) {
            throw new IllegalArgumentException("Le Traître nécessite 6 à 10 joueurs");
        }
        if (typeJeu == GameSession.GameType.ESCAPE_ROOM && (maxJoueurs < 3 || maxJoueurs > 5)) {
            throw new IllegalArgumentException("L'Escape Room nécessite 3 à 5 joueurs");
        }

        GameSession session = new GameSession();
        session.setCreator(createur.get());
        session.setSessionCode(genererCode());
        session.setGameType(typeJeu);
        session.setStatus(GameSession.SessionStatus.LOBBY);
        session.setMaxPlayers(maxJoueurs);
        session.setMinPlayers(typeJeu == GameSession.GameType.TRAITOR ? 6 : 3);
        session.setDebateSeconds(dureeDebat);
        session.setFillWithBots(avecRobots);
        session.setTotalRounds(typeJeu == GameSession.GameType.TRAITOR ? 5 : 3);

        SessionPlayer hote = new SessionPlayer(session, createur.get());
        hote.setIsReady(true);
        session.getPlayers().add(hote);

        return gameSessionDAO.create(session);
    }

    // Crée salle avec IA
    @Transactional
    public GameSession creerSalleAvecIA(Long idCreateur, GameSession.GameType typeJeu, int totalJoueurs, Integer dureeDebat) {
        GameSession session = creerSalle(idCreateur, typeJeu, totalJoueurs, dureeDebat, true);
        session.setGameMode(GameSession.GameMode.IA);
        return gameSessionDAO.update(session);
    }

    // Rejoint une salle
    @Transactional
    public GameSession rejoindreSalle(String code, Long idJoueur) {
        Optional<GameSession> session = gameSessionDAO.findBySessionCode(code.toUpperCase().trim());
        if (session.isEmpty()) {
            throw new IllegalArgumentException("not_found");
        }

        GameSession gs = session.get();

        // Vérifications dans l'ordre de
        if (gs.getStatus() == GameSession.SessionStatus.RUNNING
                || gs.getStatus() == GameSession.SessionStatus.IN_PROGRESS
                || gs.getStatus() == GameSession.SessionStatus.COMPLETED
                || gs.getStatus() == GameSession.SessionStatus.FINISHED) {
            throw new IllegalStateException("started");
        }
        if (gs.isFull()) {
            throw new IllegalStateException("full");
        }
        if (gs.isCancelled()) {
            throw new IllegalStateException("expired");
        }
        if (estExclu(gs, idJoueur)) {
            throw new IllegalStateException("kicked");
        }
        if (joueurDansAutrePartie(idJoueur)) {
            throw new IllegalStateException("already_playing");
        }

        Optional<User> joueur = userDAO.findById(idJoueur);
        if (joueur.isEmpty()) {
            throw new IllegalArgumentException("Joueur introuvable");
        }

        SessionPlayer sp = new SessionPlayer(gs, joueur.get());
        gs.getPlayers().add(sp);

        return gameSessionDAO.update(gs);
    }

    // Vérifie exclusion
    private boolean estExclu(GameSession gs, Long idJoueur) {
        return sessionPlayerDAO.findBySessionAndPlayer(gs.getId(), idJoueur)
                .map(p -> p.getStatus() == SessionPlayer.PlayerStatus.LEFT
                        || p.getStatus() == SessionPlayer.PlayerStatus.REPLACED_BY_BOT)
                .orElse(false);
    }

    // Déjà en autre partie
    private boolean joueurDansAutrePartie(Long idJoueur) {
        return gameSessionDAO.findActiveSessionByPlayer(idJoueur).isPresent();
    }

    // Ajoute joueurs IA
    private void ajouterJoueursIA(GameSession session, int nombreCible) {
        int robotsAAjouter = Math.max(0, nombreCible - session.getPlayers().size());
        Set<String> nomsUtilises = new HashSet<>();
        session.getPlayers().forEach(p -> nomsUtilises.add(p.getDisplayName()));

        for (int i = 0; i < robotsAAjouter; i++) {
            String nom = NOMS_IA[i % NOMS_IA.length];
            int suffixe = 1;
            while (nomsUtilises.contains(nom)) {
                nom = NOMS_IA[i % NOMS_IA.length] + suffixe++;
            }
            nomsUtilises.add(nom);
            SessionPlayer ia = new SessionPlayer(session, nom, true);
            ia.setIsReady(true);
            session.getPlayers().add(ia);
        }
    }

    // Transfère l'hôte
    private void transfererHote(GameSession session) {
        session.getPlayers().stream()
                .filter(p -> !p.getIsBot() && p.getPlayer() != null
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .min(Comparator.comparing(SessionPlayer::getJoinedAt))
                .ifPresent(p -> session.setCreator(p.getPlayer()));
    }

    // Quitte la salle
    @Transactional
    public void quitterSalle(Long idSession, Long idJoueur) {
        Optional<GameSession> session = gameSessionDAO.findById(idSession);
        if (session.isEmpty()) {
            throw new IllegalArgumentException("Session introuvable");
        }
        GameSession gs = session.get();
        boolean etaitHote = gs.getCreator() != null && gs.getCreator().getId().equals(idJoueur);

        boolean trouve = false;
        for (SessionPlayer p : gs.getPlayers()) {
            if (p.getPlayer() != null && p.getPlayer().getId().equals(idJoueur)
                    && p.getStatus() != SessionPlayer.PlayerStatus.LEFT
                    && p.getStatus() != SessionPlayer.PlayerStatus.REPLACED_BY_BOT) {
                p.setStatus(SessionPlayer.PlayerStatus.LEFT);
                p.setLeftAt(java.time.LocalDateTime.now());
                sessionPlayerDAO.update(p);
                trouve = true;
                break;
            }
        }
        if (!trouve) {
            throw new IllegalStateException("not_in_room");
        }

        // Si plus aucun humain: annulation — /
        boolean resteHumain = gs.getPlayers().stream()
                .anyMatch(p -> !p.getIsBot() && p.getPlayer() != null
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE);
        if (!resteHumain) {
            gs.setStatus(GameSession.SessionStatus.CANCELLED);
        } else if (etaitHote) {
            transfererHote(gs);
        }
        gameSessionDAO.update(gs);
    }

    // Retire un joueur
    @Transactional
    public void retirerJoueur(Long idSession, Long idJoueur) {
        Optional<GameSession> session = gameSessionDAO.findById(idSession);
        if (session.isEmpty()) {
            throw new IllegalArgumentException("Session introuvable");
        }
        GameSession gs = session.get();
        gs.getPlayers().stream()
                .filter(p -> p.getPlayer() != null && p.getPlayer().getId().equals(idJoueur)
                        && p.getStatus() != SessionPlayer.PlayerStatus.LEFT
                        && p.getStatus() != SessionPlayer.PlayerStatus.REPLACED_BY_BOT)
                .findFirst()
                .ifPresent(p -> {
                    p.setStatus(SessionPlayer.PlayerStatus.LEFT);
                    p.setLeftAt(java.time.LocalDateTime.now());
                    sessionPlayerDAO.update(p);
                });
        gameSessionDAO.update(gs);
    }

    // Modifie les réglages
    @Transactional
    public void modifierReglages(Long idSession, Integer maxJoueurs, Integer dureeDebat, Boolean avecRobots) {
        Optional<GameSession> session = gameSessionDAO.findById(idSession);
        if (session.isEmpty()) {
            throw new IllegalArgumentException("Session introuvable");
        }
        GameSession gs = session.get();
        // Bornes par type de jeu
        if (maxJoueurs != null) {
            int mini = gs.getGameType() == GameSession.GameType.TRAITOR ? 6 : 3;
            int maxi = gs.getGameType() == GameSession.GameType.TRAITOR ? 10 : 5;
            if (maxJoueurs < mini || maxJoueurs > maxi
                    || maxJoueurs < gs.nbJoueursActifs()) {
                throw new IllegalArgumentException("maxPlayers invalide pour ce jeu");
            }
            gs.setMaxPlayers(maxJoueurs);
        }
        if (dureeDebat != null && (dureeDebat < 30 || dureeDebat > 600)) {
            throw new IllegalArgumentException("dureeDebat doit être entre 30 et 600 s");
        }
        if (dureeDebat != null) gs.setDebateSeconds(dureeDebat);
        if (avecRobots != null) gs.setFillWithBots(avecRobots);
        gameSessionDAO.update(gs);
    }

    // Invite un joueur
    @Transactional
    public void inviterJoueur(Long idSession, Long idHote, Long idInvite) {
        GameSession gs = gameSessionDAO.findById(idSession)
                .orElseThrow(() -> new IllegalArgumentException("Session introuvable"));

        if (gs.getCreator() == null || !gs.getCreator().getId().equals(idHote)) {
            throw new IllegalStateException("not_host");
        }
        if (gs.getStatus() != GameSession.SessionStatus.LOBBY
                && gs.getStatus() != GameSession.SessionStatus.WAITING) {
            throw new IllegalStateException("locked");
        }
        if (idHote.equals(idInvite)) {
            throw new IllegalStateException("self_invite");
        }
        boolean dejaDansLaRoom = gs.getPlayers().stream()
                .anyMatch(p -> p.getPlayer() != null && p.getPlayer().getId().equals(idInvite));
        if (dejaDansLaRoom) {
            throw new IllegalStateException("already_in_room");
        }
        userDAO.findById(idInvite)
                .orElseThrow(() -> new IllegalArgumentException("Utilisateur introuvable"));

        if (notificationDAO.dejaInvitePourRoom(idInvite, gs.getSessionCode())) {
            throw new IllegalStateException("already_invited");
        }
        if (notificationDAO.compterInvitationsRoom(gs.getSessionCode()) >= 20) {
            throw new IllegalStateException("invite_limit");
        }

        // Notification + diffusion
        notificationService.notifyGameInvitation(idInvite,
                gs.getCreator().getUsername(), gs.getSessionCode());
    }

    // Marque prêt/pas prêt
    @Transactional
    public void setPret(Long idSession, Long idJoueur, boolean pret) {
        Optional<GameSession> session = gameSessionDAO.findById(idSession);
        if (session.isEmpty()) return;
        GameSession gs = session.get();
        gs.getPlayers().stream()
                .filter(p -> p.getPlayer() != null && p.getPlayer().getId().equals(idJoueur))
                .findFirst()
                .ifPresent(p -> {
                    p.setIsReady(pret);
                    sessionPlayerDAO.update(p);
                });
    }

    // Motif refus de départ
    public String motifRefusDemarrage(GameSession session) {
        if (session.getStatus() != GameSession.SessionStatus.LOBBY
                && session.getStatus() != GameSession.SessionStatus.WAITING) {
            return "status";
        }
        int minimum = session.getGameType() == GameSession.GameType.TRAITOR ? 6 : 3;
        int total = (int) session.nbJoueursActifs();
        boolean peutAtteindreMinimum = session.getFillWithBots() || total >= minimum;
        if (!peutAtteindreMinimum) {
            return "players";
        }
        return null;
    }

    // Expire la salle
    @Transactional
    public void expirerSalle(Long idSession) {
        Optional<GameSession> session = gameSessionDAO.findById(idSession);
        if (session.isPresent()) {
            GameSession gs = session.get();
            gs.setStatus(GameSession.SessionStatus.CANCELLED);
            gameSessionDAO.update(gs);
        }
    }

    // Retourne jeu session DAO
    public GameSessionDAO getGameSessionDAO() {
        return gameSessionDAO;
    }

    // État de la salle en JSON
    public Map<String, Object> etatJson(GameSession s) {
        Map<String, Object> etat = new HashMap<>();
        etat.put("code", s.getSessionCode());
        etat.put("game", s.getGameType().name());
        etat.put("status", s.getStatus().name());
        etat.put("maxPlayers", s.getMaxPlayers());
        etat.put("minPlayers", s.getMinPlayers());
        etat.put("debateSeconds", s.getDebateSeconds());
        etat.put("fillWithBots", s.getFillWithBots());
        etat.put("currentRound", s.getCurrentRound());
        etat.put("winnerSide", s.getWinnerSide());
        etat.put("gameResult", s.getGameResult());
        etat.put("sessionId", s.getId());
        etat.put("currentPhase", s.getCurrentPhase());
        etat.put("phaseEndsAt", s.getPhaseEndsAt() != null
                ? s.getPhaseEndsAt().atZone(ZoneId.systemDefault()).toOffsetDateTime().toString() : null);
        if (s.getGameType() == GameSession.GameType.TRAITOR
                && s.getStatus() == GameSession.SessionStatus.RUNNING) {
            etat.put("traitresRestants", s.getPlayers().stream()
                    .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE
                            && p.getRole() == SessionPlayer.PlayerRole.TRAITOR)
                    .count());
        }
        // Compte à rebours départ
        etat.put("departAutoDans", lanceurAutoSalles.secondesRestantesAvantDepart(s.getId()));
        if (s.getGameType() == GameSession.GameType.TRAITOR) {
            Map<String, Object> voteResult = dernierVoteResultJson(s);
            if (voteResult != null) etat.put("voteResult", voteResult);
        }
        etat.put("players", s.getPlayers().stream().map(this::joueurJson).toList());
        return etat;
    }

    // Dernier vote en JSON
    private Map<String, Object> dernierVoteResultJson(GameSession s) {
        TraitorRound dernier = traitorRoundDAO.findBySession(s.getId()).stream()
                .filter(r -> r.getStatus() == TraitorRound.RoundStatus.COMPLETED)
                .max(Comparator.comparing(TraitorRound::getRoundNumber))
                .orElse(null);
        if (dernier == null) return null;

        Map<String, Object> msg = new HashMap<>();
        msg.put("round", dernier.getRoundNumber());
        msg.put("excludedPlayerId", dernier.getExcludedPlayerId());
        msg.put("isTie", Boolean.TRUE.equals(dernier.getIsTie()));
        // Rôle après clôture
        if (dernier.getExcludedPlayerId() != null) {
            s.getPlayers().stream()
                    .filter(p -> p.getId().equals(dernier.getExcludedPlayerId()))
                    .findFirst()
                    .ifPresent(p -> msg.put("excludedRole",
                            p.getRole() != null ? p.getRole().name() : null));
        }
        // Détail des voix
        List<Map<String, Object>> votes = new ArrayList<>();
        Map<Long, Integer> voix = new HashMap<>();
        for (TraitorVote v : dernier.getVotes()) {
            Map<String, Object> vote = new HashMap<>();
            vote.put("voter", v.getVoter() != null ? v.getVoter().getId() : null);
            vote.put("target", v.getTarget() != null ? v.getTarget().getId() : null);
            votes.add(vote);
            if (v.getTarget() != null) {
                voix.merge(v.getTarget().getId(), 1, Integer::sum);
            }
        }
        msg.put("votes", votes);
        msg.put("voteCounts", voix);
        return msg;
    }

    // Joueur en JSON
    private Map<String, Object> joueurJson(SessionPlayer p) {
        Map<String, Object> j = new HashMap<>();
        j.put("playerId", p.getId());
        j.put("userId", p.getPlayer() != null ? p.getPlayer().getId() : null);
        j.put("pseudo", p.getDisplayName());
        j.put("isBot", p.getIsBot());
        j.put("isReady", p.getIsReady());
        j.put("isHost", p.getPlayer() != null && p.getGameSession().getCreator() != null
                && p.getPlayer().getId().equals(p.getGameSession().getCreator().getId()));
        j.put("status", p.getStatus() != null ? p.getStatus().name() : "ALIVE");
        return j;
    }
}

