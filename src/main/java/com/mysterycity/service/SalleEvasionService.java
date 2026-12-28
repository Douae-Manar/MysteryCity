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

@ApplicationScoped
public class SalleEvasionService {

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

    // Plafond indices IA
    private static final int MAX_INDICES_IA = 3;
    private final Map<String, Integer> indicesIAFournis = new java.util.concurrent.ConcurrentHashMap<>();

    // Anti-spam réponses
    private static final long DELAI_MIN_REPONSE_MS = 1500;
    private final Map<String, Long> dernieresReponses = new java.util.concurrent.ConcurrentHashMap<>();
    // Compteur pour purge périodique
    private final java.util.concurrent.atomic.AtomicLong compteurReponses = new java.util.concurrent.atomic.AtomicLong(0);
    private static final long PURGE_EVERY = 256;

    @Resource
    private ManagedScheduledExecutorService executeur;

    // Démarre la partie

    @Transactional
    public GameSession demarrerPartie(Long idSession) {
        GameSession session = gameSessionDAO.findByIdForUpdate(idSession)
                .orElseThrow(() -> new IllegalArgumentException("Session introuvable"));
        if (session.getGameType() != GameSession.GameType.ESCAPE_ROOM) {
            throw new IllegalArgumentException("Ce n'est pas une partie Escape Room");
        }

        // Complète avec des IA
        if (Boolean.TRUE.equals(session.getFillWithBots())) {
            completerAvecIA(session);
        }

        session.setStatus(GameSession.SessionStatus.RUNNING);
        session.setStartedAt(LocalDateTime.now());
        session.setCurrentPhase("PLAYING");
        int duree = regles.entier("duree_escape"); // 7 minutes par défaut —
        session.setPhaseEndsAt(LocalDateTime.now().plusSeconds(duree));
        gameSessionDAO.update(session);

        genererEnigmes(session);
        planifierTimeout(idSession, duree);
        diffuserEtatPartie(session);
        return session;
    }

    // Génère les énigmes
    private void genererEnigmes(GameSession session) {
        int nbEnigmes = regles.entier("nb_enigmes_escape");
        List<Enigme> catalogue = new ArrayList<>();

        // 1) IA d'abord: énigmes fraîches à chaque partie
        if (generateurIA.disponible()) {
            catalogue.addAll(generateurIA.genererEnigmesEscape(nbEnigmes + 2, List.of()));
        }

        // 2) Secours BDD si l'IA est indisponible/insuffisante
        if (catalogue.size() < nbEnigmes) {
            Set<String> deja = new HashSet<>();
            catalogue.forEach(e -> deja.add(e.getTitle()));
            List<Enigme> bd = new ArrayList<>(enigmeDAO.findActives());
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

        // Indices aux humains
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

        // Garde-fou quota énigmes
        if (puzzles.size() < enigmesRequises()) {
            throw new IllegalStateException("Énigmes insuffisantes (" + puzzles.size()
                    + ") pour le quota requis (" + enigmesRequises() + ")");
        }

        puzzles.stream().filter(p -> p.getPuzzleOrder() == 1).findFirst()
                .ifPresent(p -> {
                    planifierPartageIA(session, p);
                    planifierReponsesIA(session, p);
                });

        if (receveurs.isEmpty()) return;

        // Énigmes avec indice
        List<EscapePuzzle> puzzlesAvecIndice = puzzles.stream()
                .filter(p -> !indicesParEnigme.get(p).isEmpty())
                .toList();
        if (puzzlesAvecIndice.isEmpty()) return; // aucun indice → indices IA en jeu

        // Au moins 1 indice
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

    // Complète avec des IA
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

    // Total indices
    private int totalIndices(Map<EscapePuzzle, List<String>> indices) {
        return indices.values().stream().mapToInt(List::size).sum();
    }

    // Minuteur serveur — /

    private void planifierTimeout(Long idSession, int delaiSecondes) {
        executeur.schedule(() -> self.verifierEtAvancer(idSession), delaiSecondes, TimeUnit.SECONDS);
    }

    // Vérifie progression et avance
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

    // Expire la partie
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

    // Énigmes et indices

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

        // Anti-spam réponses
        String cleReponse = idEnigme + ":" + idJoueur;
        long maintenant = System.currentTimeMillis();
        Long precedent = dernieresReponses.get(cleReponse);
        if (precedent != null && maintenant - precedent < DELAI_MIN_REPONSE_MS) {
            throw new IllegalStateException("Attendez avant de répondre à nouveau");
        }
        dernieresReponses.put(cleReponse, maintenant);

        // Purge les compteurs
        if (compteurReponses.incrementAndGet() % PURGE_EVERY == 0) {
            purgerCompteurs();
        }

        return evaluerReponse(enigme, solution);
    }

    // Évalue la réponse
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
            // Bot réagit dans le chat
            reactionBot(session, "🎉 On avance ! " + nbEnigmesResolues(session)
                    + "/" + enigmesRequises() + " énigmes résolues.");

            if (nbEnigmesResolues(session) >= enigmesRequises()) {
                terminerAvecSucces(session); // assez d'énigmes → sortie de la room
            } else {
                debloquerEnigmeSuivante(enigme);
                evaluerFinPartie(session); // dernière énigme résolue mais pas assez → échec
            }
        } else {
            // 3 fautes = énigme suivante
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

    // Révèle un indice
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

        // Indice IA si quota épuisé
        if (indice == null) {
            return indiceIA(session, enigme, indices, idJoueur);
        }

        indice.reveal();
        EscapeClue revele = escapeClueDAO.update(indice);

        // Indice en privé
        SalleWebSocket.envoyerPriveRoom(session.getSessionCode(), idJoueur, Map.of(
                "type", "clue_revealed",
                "puzzleId", enigme.getId(),
                "clueId", revele.getId(),
                "clueText", revele.getClueText()));
        // Bot remercie dans le chat
        if (new Random().nextInt(10) < 3) {
            reactionBot(session, "💡 Merci pour l'indice, ça aide !");
        }
        return revele;
    }

    // Indice donné par l'IA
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

        // Indice IA non persisté
        EscapeClue transient_ = new EscapeClue();
        transient_.setClueText(texte);
        transient_.setIsRevealed(true);
        return transient_;
    }

    // Indices du joueur
    public List<EscapeClue> indicesDuJoueur(Long idEnigme, Long idJoueur) {
        return escapeClueDAO.findByPuzzleAndPlayer(idEnigme, idJoueur);
    }

    // Énigmes de la session
    public List<EscapePuzzle> enigmesDeLaSession(Long idSession) {
        return escapePuzzleDAO.findBySession(idSession);
    }

    // Énigmes au format JSON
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

    // Fin de partie

    private void debloquerEnigmeSuivante(EscapePuzzle enigmeCourante) {
        int ordreSuivant = enigmeCourante.getPuzzleOrder() + 1;
        escapePuzzleDAO.findBySessionAndOrder(
                enigmeCourante.getGameSession().getId(), ordreSuivant)
                .forEach(suivante -> {
                    suivante.start();
                    escapePuzzleDAO.update(suivante);
            // IA partage un indice
                    planifierPartageIA(suivante.getGameSession(), suivante);
            // Bots proposent des réponses
                    planifierReponsesIA(suivante.getGameSession(), suivante);
                });
    }

    // Nombre de énigmes résolues
    private long nbEnigmesResolues(GameSession session) {
        return escapePuzzleDAO.findBySession(session.getId()).stream()
                .filter(p -> p.getStatus() == EscapePuzzle.PuzzleStatus.SOLVED)
                .count();
    }

    // Énigmes requises
    private int enigmesRequises() {
        return regles.entier("enigmes_requises_escape");
    }

    // Évalue fin de partie
    private void evaluerFinPartie(GameSession session) {
        List<EscapePuzzle> puzzles = escapePuzzleDAO.findBySession(session.getId());
        boolean toutesTerminees = puzzles.stream().allMatch(p ->
                p.getStatus() == EscapePuzzle.PuzzleStatus.SOLVED
                        || p.getStatus() == EscapePuzzle.PuzzleStatus.SKIPPED);
        if (toutesTerminees && nbEnigmesResolues(session) < enigmesRequises()) {
            terminerAvecEchec(session);
        }
    }

    // Termine en échec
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

    // Termine en succès
    private void terminerAvecSucces(GameSession session) {
        session.setStatus(GameSession.SessionStatus.FINISHED);
        session.setEndedAt(LocalDateTime.now());
        session.setGameResult("ESCAPED");
        session.setCurrentPhase("FINISHED");
        session.setPhaseEndsAt(null);
        gameSessionDAO.update(session);
        nettoyerCompteurs(session);

        // XP évasion
        for (SessionPlayer joueur : session.getPlayers()) {
            if (joueur.getIsBot() || joueur.getPlayer() == null) continue;
            Long userId = joueur.getPlayer().getId();
            boolean premiere = gameSessionDAO.findFinishedByPlayer(userId).stream()
                    .noneMatch(s -> !s.getId().equals(session.getId())
                            && s.getGameType() == GameSession.GameType.ESCAPE_ROOM);
            int xp = premiere ? regles.entier("xp_escape_pre") : regles.entier("xp_escape_suivante");

            userService.addXp(userId, xp);
            // Notifications désactivées
            SalleWebSocket.envoyerXpAwarded(userId, xp);
        }
        diffuserFinPartie(session, "ESCAPED");
    }

    // Rejoue la partie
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

    // Réinitialise les compteurs
    private void nettoyerCompteurs(GameSession session) {
        escapePuzzleDAO.findBySession(session.getId()).forEach(p -> {
            String prefixe = p.getId() + ":";
            indicesIAFournis.keySet().removeIf(k -> k.startsWith(prefixe));
            dernieresReponses.keySet().removeIf(k -> k.startsWith(prefixe));
        });
    }

    // Purge compteurs expirés
    private void purgerCompteurs() {
        long seuil = System.currentTimeMillis() - (2 * 60 * 60 * 1000); // 2 h
        dernieresReponses.entrySet().removeIf(e -> e.getValue() < seuil);
        // Indices IA bornés
    }

    // Diffuse fin de partie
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
        // Fin de partie: le chat est effacé (mémoire + BDD)
        SalleWebSocket.effacerHistoriqueChat(session.getSessionCode());
        String nomJeu = "ESCAPED".equals(resultat)
                ? "Escape Room — évasion réussie" : "Escape Room";
        for (SessionPlayer p : session.getPlayers()) {
            if (p.getIsBot() || p.getPlayer() == null) continue;
            notificationService.notifyGameCompleted(p.getPlayer().getId(), nomJeu);
        }
    }

    // Diffuse état de la salle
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

    // IA — partage d'indices dans le chat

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
            executeur.schedule(() -> self.partagerIndiceIA(
                    session.getId(), enigme.getId(), bot.getDisplayName(),
                    texte, enigme.getTitle()),
                    delai, TimeUnit.SECONDS);
        }
    }

    // Réaction du bot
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

    // Planifie réponses IA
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

    // Réponse du bot IA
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

        // Bot réfléchit puis répond
        envoyerMessageIA(idSession, idEnigme, bot.getDisplayName(),
                "💭 Je propose : « " + proposition + " »");
        evaluerReponse(enigme, proposition);
    }

    // Partage un indice IA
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

    // Envoie message IA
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

    private static final Map<Long, Long> DERNIERE_REPONSE_IA = new java.util.concurrent.ConcurrentHashMap<>();
    private static final long DELAI_REPONSE_IA_MS = 4000;

    // Message IA de débat
    public Map<String, Object> messageIAEscape(Long idSession) {
        return messageIAEscape(idSession, null, null);
    }

    // Réagit à un message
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
        // 15 derniers messages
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

    // Vérifications

    private void verifierMembre(GameSession session, Long idJoueur) {
        boolean membre = session.getPlayers().stream()
                .anyMatch(p -> p.getPlayer() != null && p.getPlayer().getId().equals(idJoueur)
                        && p.getStatus() == SessionPlayer.PlayerStatus.ALIVE);
        if (!membre) throw new IllegalStateException("forbidden_action");
    }

    // Vérifie partie en cours
    private void verifierPartieEnCours(GameSession session) {
        if (session.getStatus() != GameSession.SessionStatus.RUNNING) {
            throw new IllegalStateException("invalid_phase");
        }
    }
}

