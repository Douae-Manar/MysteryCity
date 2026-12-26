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
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * Service CDI pour la Salle d'Évasion (Escape Room) — BK-12 à BK-15.
 * 3 à 5 joueurs coopératifs : le serveur tire N énigmes (7 par défaut,
 * catalogue BDD complété par l'IA si besoin), répartit les indices entre
 * tous les joueurs humains (chacun ≥ 1 indice). Chaque énigme donne
 * 3 essais partagés par l'équipe : 3 fautes → énigme suivante. Il faut
 * résoudre au moins 4 énigmes pour sortir ; sinon les joueurs restent
 * prisonniers. Minuteur global de 7 minutes (phase PLAYING) et XP
 * une seule fois (150 à la première victoire).
 */
@ApplicationScoped
public class SalleEvasionService {

    // Nombre d'énigmes, quota requis et essais : paramétrables (ReglesJeuService)
    // — défauts : 7 énigmes, 4 requises, 3 essais d'équipe par énigme.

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

    @Inject
    private GenerateurQuestionsIA generateurIA;

    @Inject
    private ClientIA clientIA;

    @Inject
    private ChatMessageDAO chatMessageDAO;

    // Compteur d'indices IA par (énigme, joueur) — plafond anti-abus
    private static final int MAX_INDICES_IA = 3;
    private final Map<String, Integer> indicesIAFournis = new java.util.concurrent.ConcurrentHashMap<>();

    // Anti-spam : délai minimum entre deux soumissions de réponse
    private static final long DELAI_MIN_REPONSE_MS = 1500;
    private final Map<String, Long> dernieresReponses = new java.util.concurrent.ConcurrentHashMap<>();
    // Compteur pour purge périodique (m12)
    private final java.util.concurrent.atomic.AtomicLong compteurReponses = new java.util.concurrent.atomic.AtomicLong(0);
    private static final long PURGE_EVERY = 256;

    @Resource
    private ManagedScheduledExecutorService executeur;

    // ------------------------------------------------------------------
    // Démarrage — appelé par POST /api/rooms/{code}/start
    // ------------------------------------------------------------------

    /**
     * Lance la partie : tire les énigmes, répartit les indices,
     * démarre le minuteur global de 7 minutes.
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

        // fillWithBots : complète avec des IA jusqu'au minimum (3) — comme Le Traître
        if (Boolean.TRUE.equals(session.getFillWithBots())) {
            completerAvecIA(session);
        }

        session.setStatus(GameSession.SessionStatus.RUNNING);
        session.setStartedAt(LocalDateTime.now());
        session.setCurrentPhase("PLAYING");
        int duree = regles.entier("duree_escape"); // 7 minutes par défaut — BK-14
        session.setPhaseEndsAt(LocalDateTime.now().plusSeconds(duree));
        gameSessionDAO.update(session);

        genererEnigmes(session);
        planifierTimeout(idSession, duree);
        diffuserEtatPartie(session);
        // Notifications de début/fin de partie désactivées : seules les
        // invitations et les messages admin sont conservés.
        // session.getPlayers().stream()
        //         .filter(p -> p.getPlayer() != null && !p.getIsBot())
        //         .forEach(p -> notificationService.notifyGameStarted(
        //                 p.getPlayer().getId(), "ESCAPE_ROOM"));
        return session;
    }

    /**
     * Tire NB_ENIGMES énigmes et les copie dans la session.
     * L'IA génère les énigmes à la volée (fraîches à chaque partie) ;
     * le catalogue BDD ne sert que de secours si l'IA est indisponible
     * ou insuffisante — avec exclusion des énigmes des parties récentes.
     * Les indices sont répartis entre TOUS les joueurs humains : chacun
     * reçoit au moins un indice — aucun spectateur (BK-13).
     */
    private void genererEnigmes(GameSession session) {
        int nbEnigmes = regles.entier("nb_enigmes_escape");
        List<Enigme> catalogue = new ArrayList<>();

        // 1) IA d'abord : énigmes fraîches à chaque partie
        if (generateurIA.disponible()) {
            catalogue.addAll(generateurIA.genererEnigmesEscape(nbEnigmes + 2, List.of()));
        }

        // 2) Secours BDD si l'IA est indisponible/insuffisante
        if (catalogue.size() < nbEnigmes) {
            Set<String> deja = new HashSet<>();
            catalogue.forEach(e -> deja.add(e.getTitle()));
            List<Enigme> bd = new ArrayList<>(enigmeDAO.findActives());
            // Fenêtres dégressives (5 → 2 → 0 sessions) : si le catalogue
            // filtré ne suffit pas, on élargit jusqu'à tout le catalogue.
            for (int fenetre : new int[]{5, 2, 0}) {
                Set<String> recentes = fenetre == 0
                        ? Set.of() : enigmeDAO.findTitresSessionsRecents(fenetre);
                List<Enigme> filtre = bd.stream()
                        .filter(e -> !recentes.contains(e.getTitle())
                                && !deja.contains(e.getTitle()))
                        .toList();
                if (filtre.size() + catalogue.size() >= nbEnigmes || fenetre == 0) {
                    bd = new ArrayList<>(filtre);
                    break;
                }
            }
            Collections.shuffle(bd);
            catalogue.addAll(bd);
        }
        if (catalogue.isEmpty()) {
            throw new IllegalStateException("Aucune énigme disponible");
        }

        // Joueurs pouvant recevoir un indice (humains uniquement : FK vers User)
        List<SessionPlayer> receveurs = session.getPlayers().stream()
                .filter(p -> !p.getIsBot() && p.getPlayer() != null)
                .toList();

        // Crée les énigmes et collecte leurs indices
        List<EscapePuzzle> puzzles = new ArrayList<>();
        Map<EscapePuzzle, List<String>> indicesParEnigme = new LinkedHashMap<>();
        int ordre = 1;
        for (Enigme source : catalogue.stream().limit(nbEnigmes).toList()) {
            EscapePuzzle enigme = new EscapePuzzle(session, source.getTitle(), ordre);
            enigme.setDescription(source.getDescription());
            enigme.setSolution(source.getSolution());
            if (ordre == 1) enigme.start();
            escapePuzzleDAO.create(enigme);
            puzzles.add(enigme);

            List<String> textes = new ArrayList<>();
            if (source.getClueText() != null && !source.getClueText().isBlank()) {
                textes.add(source.getClueText().trim());
            }
            indicesParEnigme.put(enigme, textes);
            ordre++;
        }

        // Garde-fou : moins d'énigmes que le quota requis = partie injouable
        if (puzzles.size() < enigmesRequises()) {
            throw new IllegalStateException("Énigmes insuffisantes (" + puzzles.size()
                    + ") pour le quota requis (" + enigmesRequises() + ")");
        }

        // Bots : sur l'énigme 1, partagent des indices et proposent des
        // réponses comme de vrais coéquipiers (indépendant des indices humains)
        puzzles.stream().filter(p -> p.getPuzzleOrder() == 1).findFirst()
                .ifPresent(p -> {
                    planifierPartageIA(session, p);
                    planifierReponsesIA(session, p);
                });

        if (receveurs.isEmpty()) return;

        // Ne distribue que les énigmes ayant au moins un indice
        List<EscapePuzzle> puzzlesAvecIndice = puzzles.stream()
                .filter(p -> !indicesParEnigme.get(p).isEmpty())
                .toList();
        if (puzzlesAvecIndice.isEmpty()) return; // aucun indice → indices IA en jeu

        // Garantit ≥ 1 indice par joueur : complète par IA puis duplique en secours
        int curseurEnigme = 0;
        while (totalIndices(indicesParEnigme) < receveurs.size() && serviceChatIA.disponible()) {
            EscapePuzzle p = puzzlesAvecIndice.get(curseurEnigme++ % puzzlesAvecIndice.size());
            List<String> textes = indicesParEnigme.get(p);
            String idx = serviceChatIA.indiceEscape(
                    p.getTitle(), p.getDescription(), p.getSolution(), textes);
            if (idx == null) break;
            textes.add(idx);
        }
        while (totalIndices(indicesParEnigme) < receveurs.size()) {
            EscapePuzzle p = puzzlesAvecIndice.stream()
                    .min(Comparator.comparingInt(x -> indicesParEnigme.get(x).size()))
                    .orElseThrow();
            indicesParEnigme.get(p).add(indicesParEnigme.get(p).get(0));
        }

        // Distribution round-robin en alternant les énigmes : chaque joueur
        // reçoit au moins un indice, réparti sur des énigmes différentes.
        int curseurJoueur = 0;
        boolean reste = true;
        while (reste) {
            reste = false;
            for (EscapePuzzle p : puzzlesAvecIndice) {
                List<String> pool = indicesParEnigme.get(p);
                if (!pool.isEmpty()) {
                    SessionPlayer receveur = receveurs.get(curseurJoueur % receveurs.size());
                    curseurJoueur++;
                    escapeClueDAO.create(new EscapeClue(p, receveur.getPlayer(), pool.remove(0)));
                    reste = true;
                }
            }
        }
    }

    /**
     * Complète la room avec des IA jusqu'au minimum requis (3) — L-03.
     * Équivalent du completerAvecIA du Traître.
     */
    private void completerAvecIA(GameSession session) {
        int manquants = 3 - (int) session.nbJoueursActifs();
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

    /** Total des indices disponibles à distribuer (toutes énigmes confondues). */
    private int totalIndices(Map<EscapePuzzle, List<String>> indices) {
        return indices.values().stream().mapToInt(List::size).sum();
    }

    // ------------------------------------------------------------------
    // Minuteur serveur — BK-14 / BK-25
    // ------------------------------------------------------------------

    /** Planifie la vérification du timeout à la fin des 7 minutes. */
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
        nettoyerCompteurs(session);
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

        // Anti-spam : 1 réponse toutes les 1,5 s par joueur et par énigme
        String cleReponse = idEnigme + ":" + idJoueur;
        long maintenant = System.currentTimeMillis();
        Long precedent = dernieresReponses.get(cleReponse);
        if (precedent != null && maintenant - precedent < DELAI_MIN_REPONSE_MS) {
            throw new IllegalStateException("Attendez avant de répondre à nouveau");
        }
        dernieresReponses.put(cleReponse, maintenant);

        // m12 : purge périodique des compteurs anti-abus pour éviter fuite mémoire
        if (compteurReponses.incrementAndGet() % PURGE_EVERY == 0) {
            purgerCompteurs();
        }

        return evaluerReponse(enigme, solution);
    }

    /**
     * Cœur de la validation d'une réponse d'énigme — partagé entre les
     * joueurs (soumettreSolution) et les bots (reponseBotIA). Suppose
     * l'énigme IN_PROGRESS et la session RUNNING déjà vérifiés.
     */
    private Map<String, Object> evaluerReponse(EscapePuzzle enigme, String solution) {
        GameSession session = enigme.getGameSession();
        Map<String, Object> resultat = new HashMap<>();
        int maxEssais = regles.entier("essais_par_enigme");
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
            msg.put("resolues", nbEnigmesResolues(session));
            msg.put("requises", enigmesRequises());
            SalleWebSocket.diffuser(session.getSessionCode(), msg);
            // Un bot réagit dans le chat — l'équipe semble jouer ensemble
            reactionBot(session, "🎉 On avance ! " + nbEnigmesResolues(session)
                    + "/" + enigmesRequises() + " énigmes résolues.");

            if (nbEnigmesResolues(session) >= enigmesRequises()) {
                terminerAvecSucces(session); // assez d'énigmes → sortie de la room
            } else {
                debloquerEnigmeSuivante(enigme);
                evaluerFinPartie(session); // dernière énigme résolue mais pas assez → échec
            }
        } else {
            // Essais partagés par l'équipe : 3 fautes → énigme suivante
            int tentatives = enigme.getWrongAttempts() + 1;
            enigme.setWrongAttempts(tentatives);
            escapePuzzleDAO.update(enigme);
            int restants = maxEssais - tentatives;
            resultat.put("succes", false);
            resultat.put("attemptsLeft", Math.max(0, restants));

            // Toute l'équipe voit le compteur d'essais restants
            SalleWebSocket.diffuser(session.getSessionCode(), Map.of(
                    "type", "puzzle_wrong_attempt",
                    "puzzleId", enigme.getId(),
                    "order", enigme.getPuzzleOrder(),
                    "attemptsLeft", Math.max(0, restants)));

            if (tentatives >= maxEssais) {
                enigme.skip();
                escapePuzzleDAO.update(enigme);
                resultat.put("message", "Essais épuisés — énigme suivante !");
                resultat.put("puzzleSkipped", true);

                SalleWebSocket.diffuser(session.getSessionCode(), Map.of(
                        "type", "puzzle_skipped",
                        "puzzleId", enigme.getId(),
                        "order", enigme.getPuzzleOrder(),
                        "reason", "MAX_ATTEMPTS"));
                // Un bot commente l'échec dans le chat
                reactionBot(session, "😅 Dommage pour celle-là — 3 essais épuisés, on passe à la suivante !");

                debloquerEnigmeSuivante(enigme);
                evaluerFinPartie(session);
            } else {
                resultat.put("message", "Solution incorrecte (" + restants + " essai(s) restant(s))");
                // Un bot encourage l'équipe de temps en temps
                if (new Random().nextInt(10) < 4) {
                    reactionBot(session, "🤔 On est proches — continuez à réfléchir ensemble !");
                }
            }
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
        // Un bot remercie parfois dans le chat — participation humaine
        if (new Random().nextInt(10) < 3) {
            reactionBot(session, "💡 Merci pour l'indice, ça aide !");
        }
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
                    pj.put("attempts", p.getWrongAttempts());
                    pj.put("maxAttempts", regles.entier("essais_par_enigme"));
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
                    // Les bots « jouent » : proposent des réponses étalées dans le temps
                    planifierReponsesIA(suivante.getGameSession(), suivante);
                });
    }

    /** Nombre d'énigmes résolues dans la session. */
    private long nbEnigmesResolues(GameSession session) {
        return escapePuzzleDAO.findBySession(session.getId()).stream()
                .filter(p -> p.getStatus() == EscapePuzzle.PuzzleStatus.SOLVED)
                .count();
    }

    /** Nombre d'énigmes à résoudre pour sortir de la room (paramétrable). */
    private int enigmesRequises() {
        return regles.entier("enigmes_requises_escape");
    }

    /**
     * Évalue la fin de partie quand toutes les énigmes sont traitées
     * (résolues ou épuisées) : si le quota requis n'est pas atteint,
     * les joueurs restent prisonniers → échec.
     */
    private void evaluerFinPartie(GameSession session) {
        List<EscapePuzzle> puzzles = escapePuzzleDAO.findBySession(session.getId());
        boolean toutesTerminees = puzzles.stream().allMatch(p ->
                p.getStatus() == EscapePuzzle.PuzzleStatus.SOLVED
                        || p.getStatus() == EscapePuzzle.PuzzleStatus.SKIPPED);
        if (toutesTerminees && nbEnigmesResolues(session) < enigmesRequises()) {
            terminerAvecEchec(session);
        }
    }

    /** Échec : énigmes épuisées sans assez de réussites — les joueurs restent prisonniers. */
    private void terminerAvecEchec(GameSession session) {
        session.setStatus(GameSession.SessionStatus.FINISHED);
        session.setEndedAt(LocalDateTime.now());
        session.setGameResult("FAILED");
        session.setCurrentPhase("FINISHED");
        session.setPhaseEndsAt(null);
        gameSessionDAO.update(session);
        nettoyerCompteurs(session);
        // Notifications de fin désactivées (plus de spam).
        diffuserFinPartie(session, "FAILED");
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
        nettoyerCompteurs(session);

        // XP : 150 à la première victoire, 50 aux suivantes — une fois par joueur
        for (SessionPlayer joueur : session.getPlayers()) {
            if (joueur.getIsBot() || joueur.getPlayer() == null) continue;
            Long userId = joueur.getPlayer().getId();
            // Première victoire = aucune AUTRE session Escape Room terminée
            // où le joueur a PARTICIPÉ (pas seulement celles qu'il a créées)
            boolean premiere = gameSessionDAO.findFinishedByPlayer(userId).stream()
                    .noneMatch(s -> !s.getId().equals(session.getId())
                            && s.getGameType() == GameSession.GameType.ESCAPE_ROOM);
            int xp = premiere ? regles.entier("xp_escape_pre") : regles.entier("xp_escape_suivante");

            userService.addXp(userId, xp);
            // Notifications niveau/XP/fin désactivées (plus de spam).
            SalleWebSocket.envoyerXpAwarded(userId, xp);
        }
        diffuserFinPartie(session, "ESCAPED");
    }

    /**
     * Remet la room en lobby pour rejouer — les énigmes de la partie
     * terminée sont supprimées (les indices partent en cascade) et les
     * joueurs réactivés ; une nouvelle partie tirera de nouvelles énigmes.
     * @param idSession ID de la session
     * @return La session réinitialisée
     */
    @Transactional
    public GameSession rejouer(Long idSession) {
        GameSession session = gameSessionDAO.findById(idSession)
                .orElseThrow(() -> new IllegalArgumentException("Session introuvable"));

        nettoyerCompteurs(session);
        escapePuzzleDAO.findBySession(session.getId())
                .forEach(escapePuzzleDAO::delete);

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
            joueur.setXpEarned(0);
        }
        return gameSessionDAO.update(session);
    }

    /** Purge les compteurs anti-abus de la session (indices IA, anti-spam). */
    private void nettoyerCompteurs(GameSession session) {
        escapePuzzleDAO.findBySession(session.getId()).forEach(p -> {
            String prefixe = p.getId() + ":";
            indicesIAFournis.keySet().removeIf(k -> k.startsWith(prefixe));
            dernieresReponses.keySet().removeIf(k -> k.startsWith(prefixe));
        });
    }

    /** Purge globale périodique (m12) : supprime les entrées anciennes (> 2 h). */
    private void purgerCompteurs() {
        long seuil = System.currentTimeMillis() - (2 * 60 * 60 * 1000); // 2 h
        dernieresReponses.entrySet().removeIf(e -> e.getValue() < seuil);
        // indicesIAFournis reste : peu volumineux (max 3 par énigme/joueur)
    }

    /** Diffuse game_ended à la room (victoire ou échec). */
    private void diffuserFinPartie(GameSession session, String resultat) {
        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "game_ended");
        msg.put("code", session.getSessionCode());
        msg.put("sessionId", session.getId()); // pour l'avis de fin de partie
        msg.put("gameResult", resultat);
        msg.put("winnerSide", "COLLECTIF");
        SalleWebSocket.diffuser(session.getSessionCode(), msg);
        SalleWebSocket.diffuser(session.getSessionCode(),
                Map.of("type", "phase_ended", "phase", "FINISHED"));
        // Fin de partie : le chat est effacé (mémoire + BDD)
        SalleWebSocket.effacerHistoriqueChat(session.getSessionCode());
        // Notification persistante pour les joueurs déconnectés —
        // le game_ended WS seul serait perdu s'ils sont hors ligne.
        String nomJeu = "ESCAPED".equals(resultat)
                ? "Escape Room — évasion réussie" : "Escape Room";
        for (SessionPlayer p : session.getPlayers()) {
            if (p.getIsBot() || p.getPlayer() == null) continue;
            notificationService.notifyGameCompleted(p.getPlayer().getId(), nomJeu);
        }
    }

    /** Diffuse l'état de départ : énigmes (sans solution) + indices du joueur. */
    private void diffuserEtatPartie(GameSession session) {
        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "game_started");
        msg.put("code", session.getSessionCode());
        msg.put("game", "ESCAPE_ROOM");
        int duree = regles.entier("duree_escape");
        msg.put("durationSeconds", duree);
        msg.put("endsAt", session.getPhaseEndsAt().atZone(ZoneId.systemDefault()).toOffsetDateTime().toString());
        SalleWebSocket.diffuser(session.getSessionCode(), msg);

        Map<String, Object> etat = new HashMap<>();
        etat.put("type", "phase_started");
        etat.put("phase", "PLAYING");
        etat.put("round", 1);
        etat.put("endsAt", session.getPhaseEndsAt().atZone(ZoneId.systemDefault()).toOffsetDateTime().toString());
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
     * Fait réagir un bot au hasard dans le chat de la salle (célébration
     * ou commentaire d'échec) — la partie doit être encore en cours.
     */
    private void reactionBot(GameSession session, String texte) {
        if (session.getStatus() != GameSession.SessionStatus.RUNNING) return;
        List<SessionPlayer> bots = session.getPlayers().stream()
                .filter(p -> p.getIsBot() && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .toList();
        if (bots.isEmpty()) return;
        SessionPlayer bot = bots.get(new Random().nextInt(bots.size()));
        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "chat");
        msg.put("pseudo", bot.getDisplayName());
        msg.put("isBot", true);
        msg.put("text", texte);
        msg.put("time", LocalDateTime.now().toString());
        SalleWebSocket.diffuser(session.getSessionCode(), msg);
    }

    /**
     * Planifie les réponses des bots sur l'énigme : max 2 bots par énigme
     * (préserve au moins un essai pour les humains), chacun propose sa
     * réponse générée par IA après un délai aléatoire étalé — ils jouent
     * et interagissent comme de vrais coéquipiers.
     */
    private void planifierReponsesIA(GameSession session, EscapePuzzle enigme) {
        if (!serviceChatIA.disponible()) return;
        List<SessionPlayer> bots = session.getPlayers().stream()
                .filter(p -> p.getIsBot() && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        if (bots.isEmpty()) return;
        Collections.shuffle(bots, new Random());
        int nbReponses = Math.min(2, bots.size());
        Random alea = new Random();
        for (int i = 0; i < nbReponses; i++) {
            SessionPlayer bot = bots.get(i);
            int delai = 45 + alea.nextInt(90) + i * 30; // ~45-165s, étalé
            executeur.schedule(() -> self.reponseBotIA(session.getId(), enigme.getId(), bot.getId()),
                    delai, TimeUnit.SECONDS);
        }
    }

    /**
     * Un bot propose sa réponse à l'énigme : générée par IA à partir des
     * indices de l'équipe, annoncée dans le chat (« je propose : ... »),
     * puis soumise à la même validation que les joueurs.
     */
    @Transactional
    public void reponseBotIA(Long idSession, Long idEnigme, Long idBot) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null || session.getStatus() != GameSession.SessionStatus.RUNNING) return;
        EscapePuzzle enigme = escapePuzzleDAO.findById(idEnigme).orElse(null);
        if (enigme == null || enigme.getStatus() != EscapePuzzle.PuzzleStatus.IN_PROGRESS) return;
        SessionPlayer bot = session.getPlayers().stream()
                .filter(p -> p.getId() != null && p.getId().equals(idBot) && p.getIsBot()
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .findFirst().orElse(null);
        if (bot == null) return;

        List<String> indices = escapeClueDAO.findByPuzzle(idEnigme).stream()
                .map(EscapeClue::getClueText)
                .filter(t -> t != null && !t.isBlank())
                .toList();
        String proposition = serviceChatIA.reponseEnigme(
                enigme.getTitle(), enigme.getDescription(), indices);
        if (proposition == null) return;

        // Le bot « réfléchit à voix haute » dans le chat puis soumet sa réponse
        envoyerMessageIA(idSession, idEnigme, bot.getDisplayName(),
                "💭 Je propose : « " + proposition + " »");
        evaluerReponse(enigme, proposition);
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

    // Anti-spam : dernier message réactif d'un bot par session (ms) —
    // un bot interpellé par son nom répond toujours, sinon on espace
    // les réactions pour garder une vraie discussion sans flood.
    private static final Map<Long, Long> DERNIERE_REPONSE_IA = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long DELAI_REPONSE_IA_MS = 4000;

    /**
     * Génère un message de chat d'IA pour l'Escape Room en réponse à un message humain.
     * Le bot interpellé par son nom répond en priorité ; il lit les 15
     * derniers messages et réagit au message déclencheur en contexte.
     * @return Le message à diffuser, ou null si la partie n'est pas en cours
     */
    public Map<String, Object> messageIAEscape(Long idSession) {
        return messageIAEscape(idSession, null, null);
    }

    @Transactional
    public Map<String, Object> messageIAEscape(Long idSession, String triggerTexte, String triggerPseudo) {
        GameSession session = gameSessionDAO.findById(idSession).orElse(null);
        if (session == null || session.getStatus() != GameSession.SessionStatus.RUNNING) return null;

        List<SessionPlayer> bots = session.getPlayers().stream()
                .filter(p -> p.getIsBot() && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .toList();
        if (bots.isEmpty()) return null;

        SessionPlayer bot = ServiceChatIA.botInterpole(bots, triggerTexte);
        if (bot == null) {
            Long dernier = DERNIERE_REPONSE_IA.get(idSession);
            if (dernier != null && System.currentTimeMillis() - dernier < DELAI_REPONSE_IA_MS) {
                return null;
            }
            bot = bots.get((int)(Math.random() * bots.size()));
        }
        DERNIERE_REPONSE_IA.put(idSession, System.currentTimeMillis());
        // Récupère les 15 derniers messages du chat pour réponse contextuelle
        List<String> historiqueChat = chatMessageDAO.findRecentBySessionCode(
                session.getSessionCode(), 15).stream()
                .map(m -> m.getPseudo() + ": " + m.getText())
                .toList();

        // Trouve l'énigme en cours
        EscapePuzzle enigmeEnCours = escapePuzzleDAO.findBySession(session.getId()).stream()
                .filter(e -> e.getStatus() == EscapePuzzle.PuzzleStatus.IN_PROGRESS)
                .findFirst().orElse(null);
        String titreEnigme = enigmeEnCours != null ? enigmeEnCours.getTitle() : "énigme";

        String echange = triggerTexte != null && !triggerTexte.isBlank()
                ? "\n" + (triggerPseudo != null ? triggerPseudo : "Un joueur")
                  + " vient d'écrire : « " + ServiceChatIA.abbrege(triggerTexte, 140) + " » — réagis à ce message."
                : "";
        String texte;
        try {
            if (serviceChatIA.disponible()) {
                String chat = historiqueChat.isEmpty() ? "aucun message récent"
                        : String.join(" | ", historiqueChat);
                String prompt = """
                        Tu joues à un Escape Room multijoueur. Tu es %s.
                        Écris UN SEUL message de chat en français, max 20 mots,
                        pour aider tes coéquipiers sur l'énigme "%s".
                        Derniers messages du chat : %s%s
                        Réponds UNIQUEMENT avec le message, sans guillemets.
                        """.formatted(bot.getDisplayName(), titreEnigme, chat, echange);
                texte = serviceChatIA.nettoyer(clientIA.demander(prompt, 0.8));
            } else {
                // Fallback statique
                String[] gabarits = {
                        "On se rapproche de la solution !",
                        "Continuez à chercher, on va y arriver.",
                        "Quelqu'un a une idée pour cette énigme ?",
                        "Réfléchissons ensemble.",
                        "C'est dur mais on va réussir."
                };
                texte = gabarits[(int)(Math.random() * gabarits.length)];
            }
        } catch (Exception e) {
            texte = "On avance, restez concentrés !";
        }

        Map<String, Object> msg = new HashMap<>();
        msg.put("type", "chat");
        msg.put("userId", bot.getId());
        msg.put("pseudo", bot.getDisplayName());
        msg.put("text", texte);
        msg.put("isBot", true);
        msg.put("time", LocalDateTime.now().toString());
        return msg;
    }

    // ------------------------------------------------------------------
    // Vérifications
    // ------------------------------------------------------------------

    private void verifierMembre(GameSession session, Long idJoueur) {
        boolean membre = session.getPlayers().stream()
                .anyMatch(p -> p.getPlayer() != null && p.getPlayer().getId().equals(idJoueur)
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE);
        if (!membre) throw new IllegalStateException("forbidden_action");
    }

    private void verifierPartieEnCours(GameSession session) {
        if (session.getStatus() != GameSession.SessionStatus.RUNNING) {
            throw new IllegalStateException("invalid_phase");
        }
    }
}
