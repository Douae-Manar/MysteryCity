package com.mysterycity.service;

import com.mysterycity.dao.*;
import com.mysterycity.entity.*;
import com.mysterycity.websocket.SalleWebSocket;
import jakarta.annotation.Resource;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.concurrent.ManagedScheduledExecutorService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Service CDI pour la Salle d'Évasion (Escape Room) — BK-12 à BK-15.
 * 3 à 5 joueurs coopératifs : le serveur tire 3 énigmes du catalogue,
 * répartit les indices (un indice par énigme et par joueur, round-robin),
 * fait tourner un minuteur global de 10 minutes (phase PLAYING) et
 * attribue l'XP une seule fois (150 à la première victoire).
 */
@ApplicationScoped
public class SalleEvasionService {

    private static final int NB_ENIGMES = 3;
    // Durée et XP configurables par l'admin (ParametreJeu — BK-20)

    @Inject
    private GameSessionDAO gameSessionDAO;

    @Inject
    private SessionPlayerDAO sessionPlayerDAO;

    @Inject
    private EscapePuzzleDAO escapePuzzleDAO;

    @Inject
    private EscapeClueDAO escapeClueDAO;

    @Inject
    private EnigmeDAO enigmeDAO;

    @Inject
    private UserService userService;

    @Inject
    private NotificationService notificationService;

    @Inject
    private ReglesJeuService regles;

    @Inject
    private SalleEvasionService self;

    @Inject
    private ServiceChatIA serviceChatIA;

    // Compteur d'indices IA par (énigme, joueur) — plafond anti-abus
    private static final int MAX_INDICES_IA = 3;
    private final Map<String, Integer> indicesIAFournis = new java.util.concurrent.ConcurrentHashMap<>();

    @Resource
    private ManagedScheduledExecutorService executeur;

    // ------------------------------------------------------------------
    // Démarrage — appelé par POST /api/rooms/{code}/start
    // ------------------------------------------------------------------

    /**
     * Lance la partie : tire les énigmes, répartit les indices,
     * démarre le minuteur global de 10 minutes.
     * @param idSession ID de la session
     * @return La session démarrée
     */
    @Transactional
    public GameSession demarrerPartie(Long idSession) {
        GameSession session = gameSessionDAO.findByIdForUpdate(idSession)
                .orElseThrow(() -> new IllegalArgumentException("Session introuvable"));
        if (session.getGameType() != GameSession.GameType.ESCAPE_ROOM) {
            throw new IllegalArgumentException("Ce n'est pas une partie Escape Room");
        }

        session.setStatus(GameSession.SessionStatus.RUNNING);
        session.setStartedAt(LocalDateTime.now());
        session.setCurrentPhase("PLAYING");
        int duree = regles.entier("duree_escape"); // 10 minutes par défaut — BK-14
        session.setPhaseEndsAt(LocalDateTime.now().plusSeconds(duree));
        gameSessionDAO.update(session);

        genererEnigmes(session);
        planifierTimeout(idSession, duree);
        diffuserEtatPartie(session);
        // Notifie chaque joueur humain du début de partie (BK-17)
        session.getPlayers().stream()
                .filter(p -> p.getPlayer() != null && !p.getIsBot())
                .forEach(p -> notificationService.notifyGameStarted(
                        p.getPlayer().getId(), "ESCAPE_ROOM"));
        return session;
    }

    /**
     * Tire NB_ENIGMES énigmes actives du catalogue et les copie dans la session.
     * Les indices sont répartis round-robin entre les joueurs humains (BK-13).
     */
    private void genererEnigmes(GameSession session) {
        List<Enigme> catalogue = new ArrayList<>(enigmeDAO.findActives());
        if (catalogue.size() < NB_ENIGMES) {
            throw new IllegalStateException("Catalogue d'énigmes insuffisant (" + catalogue.size() + ")");
        }
        Collections.shuffle(catalogue);
        List<Enigme> tirees = catalogue.subList(0, NB_ENIGMES);

        // Joueurs pouvant recevoir un indice (humains uniquement : FK vers User)
        List<SessionPlayer> receveurs = session.getPlayers().stream()
                .filter(p -> !p.getIsBot() && p.getPlayer() != null)
                .toList();

        int ordre = 1;
        for (Enigme source : tirees) {
            EscapePuzzle enigme = new EscapePuzzle(session, source.getTitle(), ordre);
            enigme.setDescription(source.getDescription());
            enigme.setSolution(source.getSolution());
            if (ordre == 1) enigme.start();
            escapePuzzleDAO.create(enigme);

            // Un seul joueur reçoit l'indice de cette énigme (coopération obligatoire)
            if (!receveurs.isEmpty() && source.getClueText() != null && !source.getClueText().isBlank()) {
                SessionPlayer chanceux = receveurs.get((ordre - 1) % receveurs.size());
                EscapeClue indice = new EscapeClue(enigme, chanceux.getPlayer(), source.getClueText());
                escapeClueDAO.create(indice);
            }
            ordre++;
        }
    }

    // ------------------------------------------------------------------
    // Minuteur serveur — BK-14 / BK-25
    // ------------------------------------------------------------------

    /** Planifie la vérification du timeout à la fin des 10 minutes. */
    private void planifierTimeout(Long idSession, int delaiSecondes) {
        executeur.schedule(() -> self.verifierEtAvancer(idSession), delaiSecondes, TimeUnit.SECONDS);
    }

    /**
     * Filet de sécurité appelé par GET /api/rooms/{code}/etat :
     * si phaseEndsAt est dépassé, termine la partie par échec.
     */
    public void verifierEtAvancer(Long idSession) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null || session.getStatus() != GameSession.SessionStatus.RUNNING
                || !"PLAYING".equals(session.getCurrentPhase())) {
            return;
        }
        if (session.getPhaseEndsAt() != null
                && LocalDateTime.now().isBefore(session.getPhaseEndsAt())) {
            return; // temps restant
        }
        self.timeoutPartie(idSession);
    }

    /** Échec par temps écoulé : FINISHED + TIME_OUT + diffusion. */
    @Transactional
    public void timeoutPartie(Long idSession) {
        GameSession session = gameSessionDAO.findByIdForUpdate(idSession).orElse(null);
        if (session == null || session.getStatus() != GameSession.SessionStatus.RUNNING) return;
        session.setStatus(GameSession.SessionStatus.FINISHED);
        session.setEndedAt(LocalDateTime.now());
        session.setGameResult("TIME_OUT");
        session.setCurrentPhase("FINISHED");
        session.setPhaseEndsAt(null);
        gameSessionDAO.update(session);
        diffuserFinPartie(session, "TIME_OUT");
    }

    // ------------------------------------------------------------------
    // Énigmes et indices
    // ------------------------------------------------------------------

    /**
     * Soumet une réponse d'énigme — vérifiée côté serveur.
     * @param idEnigme ID de l'énigme
     * @param idJoueur ID de l'utilisateur
     * @param solution Solution proposée
     */
    @Transactional
    public Map<String, Object> soumettreSolution(Long idEnigme, Long idJoueur, String solution) {
        EscapePuzzle enigme = escapePuzzleDAO.findById(idEnigme)
                .orElseThrow(() -> new IllegalArgumentException("Énigme introuvable"));
        GameSession session = enigme.getGameSession();
        verifierMembre(session, idJoueur);
        verifierPartieEnCours(session);

        if (enigme.getStatus() != EscapePuzzle.PuzzleStatus.IN_PROGRESS) {
            throw new IllegalStateException("Cette énigme n'est pas en cours");
        }

        Map<String, Object> resultat = new HashMap<>();
        if (enigme.checkSolution(solution)) {
            enigme.solve();
            escapePuzzleDAO.update(enigme);
            resultat.put("succes", true);
            resultat.put("message", "Énigme résolue !");

            // Diffuser la résolution à toute la room
            Map<String, Object> msg = new HashMap<>();
            msg.put("type", "puzzle_solved");
            msg.put("puzzleId", enigme.getId());
            msg.put("order", enigme.getPuzzleOrder());
            SalleWebSocket.diffuser(session.getSessionCode(), msg);

            debloquerEnigmeSuivante(enigme);
            if (toutesEnigmesResolues(session)) {
                terminerAvecSucces(session);
            }
        } else {
            resultat.put("succes", false);
            resultat.put("message", "Solution incorrecte");
        }
        return resultat;
    }

    /** Révèle l'indice personnel du joueur — réponse privée clue_revealed (BK-13). */
    @Transactional
    public EscapeClue revelerIndice(Long idEnigme, Long idJoueur) {
        EscapePuzzle enigme = escapePuzzleDAO.findById(idEnigme)
                .orElseThrow(() -> new IllegalArgumentException("Énigme introuvable"));
        GameSession session = enigme.getGameSession();
        verifierMembre(session, idJoueur);
        verifierPartieEnCours(session);

        List<EscapeClue> indices = escapeClueDAO.findByPuzzleAndPlayer(idEnigme, idJoueur);
        EscapeClue indice = indices.stream()
                .filter(i -> !Boolean.TRUE.equals(i.getIsRevealed()))
                .findFirst()
                .orElse(null);

        // Quota d'indices fixes épuisé → indice IA contextuel si configuré
        if (indice == null) {
            return indiceIA(session, enigme, indices, idJoueur);
        }

        indice.reveal();
        EscapeClue revele = escapeClueDAO.update(indice);

        // Indice envoyé en privé uniquement au joueur concerné
        SalleWebSocket.envoyerPriveRoom(session.getSessionCode(), idJoueur, Map.of(
                "type", "clue_revealed",
                "puzzleId", enigme.getId(),
                "clueId", revele.getId(),
                "clueText", revele.getClueText()));
        return revele;
    }

    /**
     * Indice généré par IA quand les indices fixes sont épuisés (max 3 par
     * énigme et par joueur). Envoyé en privé comme un indice normal avec
     * ia=true ; non persisté — l'IA en invente un nouveau à chaque fois.
     */
    private EscapeClue indiceIA(GameSession session, EscapePuzzle enigme,
                                List<EscapeClue> indices, Long idJoueur) {
        String cle = enigme.getId() + ":" + idJoueur;
        int deja = indicesIAFournis.getOrDefault(cle, 0);
        if (deja >= MAX_INDICES_IA || !serviceChatIA.disponible()) {
            throw new IllegalStateException("Aucun indice disponible");
        }
        List<String> textes = indices.stream()
                .filter(i -> Boolean.TRUE.equals(i.getIsRevealed()))
                .map(EscapeClue::getClueText).toList();
        String texte = serviceChatIA.indiceEscape(enigme.getTitle(),
                enigme.getDescription(), enigme.getSolution(), textes);
        if (texte == null) {
            throw new IllegalStateException("Aucun indice disponible");
        }
        indicesIAFournis.put(cle, deja + 1);

        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "clue_revealed");
        msg.put("puzzleId", enigme.getId());
        msg.put("clueText", texte);
        msg.put("ia", true);
        SalleWebSocket.envoyerPriveRoom(session.getSessionCode(), idJoueur, msg);

        // Entité transiente (non persistée) : le REST renvoie id=null → ia=true
        EscapeClue transient_ = new EscapeClue();
        transient_.setClueText(texte);
        transient_.setIsRevealed(true);
        return transient_;
    }

    /** Tous les indices du joueur sur une énigme (révélés ou non). */
    public List<EscapeClue> indicesDuJoueur(Long idEnigme, Long idJoueur) {
        return escapeClueDAO.findByPuzzleAndPlayer(idEnigme, idJoueur);
    }

    /** Énigmes de la session avec leur statut (sans la solution — sécurité). */
    public List<EscapePuzzle> enigmesDeLaSession(Long idSession) {
        return escapePuzzleDAO.findBySession(idSession);
    }

    /**
     * Construit le JSON des énigmes d'une room Escape Room pour un joueur :
     * SANS la solution, avec uniquement les indices propres à ce joueur
     * (clueText visible seulement si l'indice est révélé). Source unique
     * partagée par l'API REST (/etat) et le WebSocket (room_state).
     * @param s La session de jeu
     * @param idJoueur ID de l'utilisateur (null → aucun indice personnel)
     * @return Liste de maps JSON
     */
    public List<Map<String, Object>> puzzlesJson(GameSession s, Long idJoueur) {
        return enigmesDeLaSession(s.getId()).stream()
                .map(p -> {
                    Map<String, Object> pj = new HashMap<String, Object>();
                    pj.put("puzzleId", p.getId());
                    pj.put("title", p.getTitle());
                    pj.put("description", p.getDescription());
                    pj.put("status", p.getStatus().name());
                    pj.put("order", p.getPuzzleOrder());
                    pj.put("timeLimit", p.getTimeLimit());
                    pj.put("startedAt", p.getStartedAt() != null ? p.getStartedAt().toString() : null);
                    var indices = idJoueur != null ? indicesDuJoueur(p.getId(), idJoueur) : List.<EscapeClue>of();
                    pj.put("clues", indices.stream()
                            .map(c -> {
                                Map<String, Object> cj = new HashMap<String, Object>();
                                cj.put("clueId", c.getId());
                                cj.put("revealed", Boolean.TRUE.equals(c.getIsRevealed()));
                                cj.put("clueText", Boolean.TRUE.equals(c.getIsRevealed()) ? c.getClueText() : null);
                                return cj;
                            }).toList());
                    return pj;
                }).toList();
    }

    // ------------------------------------------------------------------
    // Fin de partie
    // ------------------------------------------------------------------

    /** Débloque l'énigme suivante dans l'ordre. */
    private void debloquerEnigmeSuivante(EscapePuzzle enigmeCourante) {
        int ordreSuivant = enigmeCourante.getPuzzleOrder() + 1;
        escapePuzzleDAO.findBySessionAndOrder(
                enigmeCourante.getGameSession().getId(), ordreSuivant)
                .forEach(suivante -> {
                    suivante.start();
                    escapePuzzleDAO.update(suivante);
                    // L'IA « partage » un indice dans le chat peu après le déblocage — BK-15
                    planifierPartageIA(suivante.getGameSession(), suivante);
                });
    }

    private boolean toutesEnigmesResolues(GameSession session) {
        return escapePuzzleDAO.findBySession(session.getId()).stream()
                .allMatch(p -> p.getStatus() == EscapePuzzle.PuzzleStatus.SOLVED);
    }

    /**
     * Victoire : FINISHED + ESCAPED + XP une seule fois (150 1re victoire, 50 ensuite)
     * + xp_awarded privés + notifications + game_ended.
     */
    private void terminerAvecSucces(GameSession session) {
        session.setStatus(GameSession.SessionStatus.FINISHED);
        session.setEndedAt(LocalDateTime.now());
        session.setGameResult("ESCAPED");
        session.setCurrentPhase("FINISHED");
        session.setPhaseEndsAt(null);
        gameSessionDAO.update(session);

        // XP : 150 à la première victoire, 50 aux suivantes — une fois par joueur
        for (SessionPlayer joueur : session.getPlayers()) {
            if (joueur.getIsBot() || joueur.getPlayer() == null) continue;
            Long userId = joueur.getPlayer().getId();
            // Première victoire = aucune AUTRE session Escape Room terminée
            boolean premiere = gameSessionDAO.findByCreator(userId).stream()
                    .noneMatch(s -> !s.getId().equals(session.getId())
                            && s.getGameType() == GameSession.GameType.ESCAPE_ROOM
                            && (s.getStatus() == GameSession.SessionStatus.COMPLETED
                                || s.getStatus() == GameSession.SessionStatus.FINISHED));
            int xp = premiere ? regles.entier("xp_escape_pre") : regles.entier("xp_escape_suivante");

            boolean leveledUp = userService.addXp(userId, xp);
            if (leveledUp) {
                userService.getUserById(userId).ifPresent(u ->
                        notificationService.notifyLevelUp(u.getId(), u.getLevel()));
            }
            notificationService.notifyXpGained(userId, xp);
            notificationService.notifyGameCompleted(userId, "ESCAPED");
            SalleWebSocket.envoyerXpAwarded(userId, xp);
        }
        diffuserFinPartie(session, "ESCAPED");
    }

    /** Diffuse game_ended à la room (victoire ou échec). */
    private void diffuserFinPartie(GameSession session, String resultat) {
        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "game_ended");
        msg.put("code", session.getSessionCode());
        msg.put("gameResult", resultat);
        msg.put("winnerSide", "COLLECTIF");
        SalleWebSocket.diffuser(session.getSessionCode(), msg);
        SalleWebSocket.diffuser(session.getSessionCode(),
                Map.of("type", "phase_ended", "phase", "FINISHED"));
    }

    /** Diffuse l'état de départ : énigmes (sans solution) + indices du joueur. */
    private void diffuserEtatPartie(GameSession session) {
        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "game_started");
        msg.put("code", session.getSessionCode());
        msg.put("game", "ESCAPE_ROOM");
        int duree = regles.entier("duree_escape");
        msg.put("durationSeconds", duree);
        msg.put("endsAt", session.getPhaseEndsAt().toString());
        SalleWebSocket.diffuser(session.getSessionCode(), msg);

        Map<String, Object> etat = new HashMap<>();
        etat.put("type", "phase_started");
        etat.put("phase", "PLAYING");
        etat.put("round", 1);
        etat.put("endsAt", session.getPhaseEndsAt().toString());
        etat.put("durationSeconds", duree);
        SalleWebSocket.diffuser(session.getSessionCode(), etat);
    }

    // ------------------------------------------------------------------
    // IA — partage d'indices dans le chat (BK-15)
    // ------------------------------------------------------------------

    /**
     * Planifie 1 à 2 messages d'IA qui « partagent » un indice de l'énigme
     * dans le chat public, entre 10 et 50 secondes après son déblocage.
     */
    private void planifierPartageIA(GameSession session, EscapePuzzle enigme) {
        List<EscapeClue> indices = escapeClueDAO.findByPuzzle(enigme.getId());
        if (indices.isEmpty()) return;
        List<SessionPlayer> bots = session.getPlayers().stream()
                .filter(p -> p.getIsBot() && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .toList();
        if (bots.isEmpty()) return;

        Random alea = new Random();
        int nbMessages = 1 + alea.nextInt(2);
        String texte = indices.get(alea.nextInt(indices.size())).getClueText();
        for (int i = 0; i < nbMessages; i++) {
            int delai = 10 + alea.nextInt(41);
            SessionPlayer bot = bots.get(alea.nextInt(bots.size()));
            // Le texte est généré par l'IA au moment de l'envoi (contexte frais),
            // avec le texte d'indice en fallback si l'IA est indisponible
            executeur.schedule(() -> self.partagerIndiceIA(
                    session.getId(), enigme.getId(), bot.getDisplayName(),
                    texte, enigme.getTitle()),
                    delai, TimeUnit.SECONDS);
        }
    }

    /**
     * Envoie le message « partage d'indice » d'un bot : reformulé par l'IA
     * selon l'énigme, ou texte brut en fallback. Vérifie que la partie
     * est toujours en cours avant d'envoyer.
     */
    @Transactional
    public void partagerIndiceIA(Long idSession, Long idEnigme, String pseudoIA,
                                 String indiceTexte, String titreEnigme) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null || session.getStatus() != GameSession.SessionStatus.RUNNING) return;
        EscapePuzzle enigme = escapePuzzleDAO.findById(idEnigme).orElse(null);
        if (enigme == null || enigme.getStatus() != EscapePuzzle.PuzzleStatus.IN_PROGRESS) return;
        String texte = serviceChatIA.messagePartageIndice(pseudoIA, indiceTexte, titreEnigme);
        envoyerMessageIA(idSession, idEnigme, pseudoIA, texte != null ? texte : indiceTexte);
    }

    /** Envoie un message de chat au nom d'une IA si la partie est toujours en cours. */
    @Transactional
    public void envoyerMessageIA(Long idSession, Long idEnigme, String pseudoIA, String texte) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null || session.getStatus() != GameSession.SessionStatus.RUNNING) return;

        EscapePuzzle enigme = escapePuzzleDAO.findById(idEnigme).orElse(null);
        if (enigme == null || enigme.getStatus() != EscapePuzzle.PuzzleStatus.IN_PROGRESS) return;

        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "chat");
        msg.put("pseudo", pseudoIA);
        msg.put("isBot", true);
        msg.put("text", texte);
        msg.put("time", LocalDateTime.now().toString());
        SalleWebSocket.diffuser(session.getSessionCode(), msg);
    }

    // ------------------------------------------------------------------
    // Vérifications
    // ------------------------------------------------------------------

    private void verifierMembre(GameSession session, Long idJoueur) {
        boolean membre = session.getPlayers().stream()
                .anyMatch(p -> p.getPlayer() != null && p.getPlayer().getId().equals(idJoueur));
        if (!membre) throw new IllegalStateException("forbidden_action");
    }

    private void verifierPartieEnCours(GameSession session) {
        if (session.getStatus() != GameSession.SessionStatus.RUNNING) {
            throw new IllegalStateException("invalid_phase");
        }
    }
}
