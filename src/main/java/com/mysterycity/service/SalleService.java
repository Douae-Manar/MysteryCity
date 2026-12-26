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

/**
 * Service CDI pour la gestion des salles de jeu (Le Traître et Escape Room).
 * Bean unique pour toute l'application (@ApplicationScoped, TP3).
 * Gère : création, code d'invitation, rejoindre, quitter, expulser, réglages, invitation.
 */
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

    // Injection circulaire CDI tolérée (proxies) : expose le compte à
    // rebours du départ automatique dans /etat pour le lobby.
    @Inject
    private LanceurAutoSalles lanceurAutoSalles;

    @Inject
    private TraitorRoundDAO traitorRoundDAO;

    private static final String CODE_CARACTERES = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final SecureRandom aleatoire = new SecureRandom();
    // Noms des joueurs IA — partagés avec JeuTraitreService (même package)
    static final String[] NOMS_IA = {"Nova", "Pixel", "Orion", "Luna", "Atlas", "Zéphyr", "Iris", "Colt", "Maya"};

    /**
     * Génère un code unique de 6 caractères (sans O, 0, I, 1) — TB-01 / M1-05.
     * @return Code de la salle
     */
    public String genererCode() {
        // Collision possible (rare) : on retente jusqu'à trouver un code libre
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

    /**
     * Crée une salle (mode room + lien ou complétion IA) — TB-01 / M1-05, M3-04.
     * @param idCreateur ID du créateur (hôte)
     * @param typeJeu Type de jeu (TRAITOR ou ESCAPE_ROOM)
     * @param maxJoueurs Nombre maximum de joueurs
     * @param dureeDebat Durée du débat en secondes (60, 90 ou 120)
     * @param avecRobots Compléter avec des joueurs IA
     * @return La session créée
     */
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

        // Les IA ne sont PAS ajoutées ici : fillWithBots indique seulement
        // que les places restantes seront complétées par des IA au lancement
        // (completerAvecIA dans demarrerPartie). Ainsi les amis ont une
        // fenêtre pour rejoindre avant que les bots ne remplissent la salle.

        return gameSessionDAO.create(session);
    }

    /**
     * Crée une salle privée complétée par des joueurs IA — TB-01 / M3-04.
     * @param idCreateur ID du créateur
     * @param typeJeu Type de jeu
     * @param totalJoueurs Nombre total de joueurs (humains + IA)
     * @param dureeDebat Durée du débat
     * @return La session créée
     */
    @Transactional
    public GameSession creerSalleAvecIA(Long idCreateur, GameSession.GameType typeJeu, int totalJoueurs, Integer dureeDebat) {
        GameSession session = creerSalle(idCreateur, typeJeu, totalJoueurs, dureeDebat, true);
        session.setGameMode(GameSession.GameMode.IA);
        return gameSessionDAO.update(session);
    }

    /**
     * Rejoint une salle par son code avec les vérifications de M2-03, dans l'ordre.
     * @param code Code de la salle
     * @param idJoueur ID du joueur
     * @return La session rejointe
     * @throws IllegalArgumentException si la salle est introuvable (not_found)
     * @throws IllegalStateException avec le motif : started, full, expired, kicked, already_playing
     */
    @Transactional
    public GameSession rejoindreSalle(String code, Long idJoueur) {
        Optional<GameSession> session = gameSessionDAO.findBySessionCode(code.toUpperCase().trim());
        if (session.isEmpty()) {
            throw new IllegalArgumentException("not_found");
        }

        GameSession gs = session.get();

        // Vérifications dans l'ordre de M2-03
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

    /**
     * Vérifie si le joueur a été retiré de cette salle (statut LEFT).
     */
    private boolean estExclu(GameSession gs, Long idJoueur) {
        return sessionPlayerDAO.findBySessionAndPlayer(gs.getId(), idJoueur)
                .map(p -> p.getStatus() == SessionPlayer.PlayerStatus.LEFT
                        || p.getStatus() == SessionPlayer.PlayerStatus.REPLACED_BY_BOT)
                .orElse(false);
    }

    /**
     * Vérifie si le joueur est déjà dans une autre partie en cours — M2-03.
     */
    private boolean joueurDansAutrePartie(Long idJoueur) {
        return gameSessionDAO.findActiveSessionByPlayer(idJoueur).isPresent();
    }

    /**
     * Ajoute des joueurs IA jusqu'au nombre cible — M3-04.
     * @param session Session de jeu
     * @param nombreCible Nombre cible de joueurs
     */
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

    /**
     * Transfère le rôle d'hôte au joueur humain arrivé le plus tôt — D.9.
     * @param session Session de jeu
     */
    private void transfererHote(GameSession session) {
        session.getPlayers().stream()
                .filter(p -> !p.getIsBot() && p.getPlayer() != null
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .min(Comparator.comparing(SessionPlayer::getJoinedAt))
                .ifPresent(p -> session.setCreator(p.getPlayer()));
    }

    /**
     * Un joueur quitte la salle — M2-09, D.9 (transfert d'hôte).
     * @param idSession ID de la session
     * @param idJoueur ID de l'utilisateur
     */
    @Transactional
    public void quitterSalle(Long idSession, Long idJoueur) {
        Optional<GameSession> session = gameSessionDAO.findById(idSession);
        if (session.isEmpty()) {
            throw new IllegalArgumentException("Session introuvable");
        }
        GameSession gs = session.get();
        boolean etaitHote = gs.getCreator() != null && gs.getCreator().getId().equals(idJoueur);

        // Le SessionPlayer reste en base avec statut LEFT : l'historique et
        // les votes le référencent (FK) et estExclu() doit le retrouver pour
        // empêcher un joueur expulsé de revenir. On ne le retire JAMAIS de
        // la collection (orphanRemoval supprimerait la ligne).
        boolean trouve = false;
        for (SessionPlayer p : gs.getPlayers()) {
            // ALIVE ou EXCLUDED (éliminé mais spectateur) peuvent partir ;
            // LEFT/REPLACED_BY_BOT sont déjà hors jeu.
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

        // Si plus aucun humain : annulation — D.9 / TR32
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

    /**
     * L'hôte retire un joueur — D.6 (bouton croix). Le joueur ne peut plus rejoindre.
     * @param idSession ID de la session
     * @param idJoueur ID de l'utilisateur à retirer
     */
    @Transactional
    public void retirerJoueur(Long idSession, Long idJoueur) {
        Optional<GameSession> session = gameSessionDAO.findById(idSession);
        if (session.isEmpty()) {
            throw new IllegalArgumentException("Session introuvable");
        }
        GameSession gs = session.get();
        // Même règle que quitterSalle : statut LEFT conservé en base
        // (FK votes/historique + blocage réadmission via estExclu).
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

    /**
     * Modifie les réglages de la salle (hôte, en LOBBY) — D.10 PUT settings.
     * @param idSession ID de la session
     * @param maxJoueurs Nouveau maximum (nullable)
     * @param dureeDebat Nouvelle durée de débat (nullable)
     * @param avecRobots Nouveau mode complétion IA (nullable)
     */
    @Transactional
    public void modifierReglages(Long idSession, Integer maxJoueurs, Integer dureeDebat, Boolean avecRobots) {
        Optional<GameSession> session = gameSessionDAO.findById(idSession);
        if (session.isEmpty()) {
            throw new IllegalArgumentException("Session introuvable");
        }
        GameSession gs = session.get();
        // Bornes par type de jeu (mêmes règles que creerSalle)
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

    /**
     * Envoie une invitation à rejoindre la room — D.10, TB-01.
     * Règles : 1 invitation par joueur et par room, 20 invitations max par room,
     * uniquement en LOBBY, par l'hôte, vers un utilisateur existant hors de la room.
     * @param idSession ID de la session
     * @param idHote ID de l'utilisateur hôte
     * @param idInvite ID de l'utilisateur invité
     * @throws IllegalStateException avec le motif : not_host, locked, already_in_room,
     *         already_invited, invite_limit, self_invite
     */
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

        // Notification + diffusion WebSocket via le service dédié
        notificationService.notifyGameInvitation(idInvite,
                gs.getCreator().getUsername(), gs.getSessionCode());
    }

    /**
     * Marque un joueur comme prêt — M1-12 / WS "ready".
     * @param idSession ID de la session
     * @param idJoueur ID de l'utilisateur
     * @param pret État prêt
     */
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

    /**
     * Vérifie si la salle peut démarrer selon D.6, et retourne le motif de refus.
     * @param session Session de jeu
     * @return null si possible, sinon le motif ("players", "not_ready", "status")
     */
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
        // Le bouton « Prêt » a été retiré du lobby : le lancement ne dépend
        // plus de isReady — la salle démarre dès que le quota est atteint.
        return null;
    }

    /**
     * Marque la salle comme expirée (après 30 min en LOBBY) — TB-01.
     * @param idSession ID de la session
     */
    @Transactional
    public void expirerSalle(Long idSession) {
        Optional<GameSession> session = gameSessionDAO.findById(idSession);
        if (session.isPresent()) {
            GameSession gs = session.get();
            gs.setStatus(GameSession.SessionStatus.CANCELLED);
            gameSessionDAO.update(gs);
        }
    }

    /**
     * Retourne le DAO des sessions (utilisé par les resources et WebSocket).
     * @return Le DAO
     */
    public GameSessionDAO getGameSessionDAO() {
        return gameSessionDAO;
    }

    /**
     * Construit l'état JSON commun d'une room (champs + joueurs).
     * Source unique partagée par l'API REST (/etat) et le WebSocket (room_state) :
     * chaque appelant ajoute ensuite ses propres champs ("lien", "type", indices…).
     * Le rôle des joueurs n'est jamais exposé ici — RG10 / TR12.
     * @param s La session de jeu
     * @return La map d'état
     */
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
        // Résultat + id de session exposés une fois la partie terminée :
        // permet au client de réafficher l'écran de fin (Rejouer/Quitter/
        // feedback) même s'il a manqué le message game_ended.
        etat.put("gameResult", s.getGameResult());
        etat.put("sessionId", s.getId());
        etat.put("currentPhase", s.getCurrentPhase());
        etat.put("phaseEndsAt", s.getPhaseEndsAt() != null
                ? s.getPhaseEndsAt().atZone(ZoneId.systemDefault()).toOffsetDateTime().toString() : null);
        // Traître : nombre de traîtres encore en vie (visible par tous —
        // le compte est public, les identités restent secrètes — RG10).
        if (s.getGameType() == GameSession.GameType.TRAITOR
                && s.getStatus() == GameSession.SessionStatus.RUNNING) {
            etat.put("traitresRestants", s.getPlayers().stream()
                    .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE
                            && p.getRole() == SessionPlayer.PlayerRole.TRAITOR)
                    .count());
        }
        // Compte à rebours du départ automatique (null si non planifié)
        etat.put("departAutoDans", lanceurAutoSalles.secondesRestantesAvantDepart(s.getId()));
        // Traître : dernier résultat de vote — permet au client de
        // réafficher la phase RESULT même s'il a manqué le WS vote_result
        // (refresh, reconnexion). Le rôle de l'exclu n'est exposé qu'une
        // fois le vote clôturé (round COMPLETED — même règle que le WS).
        if (s.getGameType() == GameSession.GameType.TRAITOR) {
            Map<String, Object> voteResult = dernierVoteResultJson(s);
            if (voteResult != null) etat.put("voteResult", voteResult);
        }
        etat.put("players", s.getPlayers().stream().map(this::joueurJson).toList());
        return etat;
    }

    /**
     * Reconstruit le vote_result du dernier round clôturé (status COMPLETED)
     * pour /etat : round, exclu (+ rôle), égalité, voix par joueur.
     * Retourne null si aucun vote n'est terminé.
     */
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
        // Rôle de l'exclu : public une fois le vote clôturé (comme le WS)
        if (dernier.getExcludedPlayerId() != null) {
            s.getPlayers().stream()
                    .filter(p -> p.getId().equals(dernier.getExcludedPlayerId()))
                    .findFirst()
                    .ifPresent(p -> msg.put("excludedRole",
                            p.getRole() != null ? p.getRole().name() : null));
        }
        // Détail des voix : [{voter, target}] + décompte par cible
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

    /** Représentation JSON d'un joueur de room (sans son rôle — RG10). */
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
