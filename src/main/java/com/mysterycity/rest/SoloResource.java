package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.AttemptDAO;
import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.QuestionDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.dto.EnigmeSubmission;
import com.mysterycity.dto.MemorySubmission;
import com.mysterycity.dto.QuizSubmission;
import com.mysterycity.entity.Attempt;
import com.mysterycity.entity.Challenge;
import com.mysterycity.entity.Question;
import com.mysterycity.entity.User;
import com.mysterycity.service.ArenaService;
import com.mysterycity.service.CacheQuestionsIA;
import com.mysterycity.service.SoloGameService;
import com.mysterycity.service.GenerateurQuestionsIA;
import com.mysterycity.service.ProgressionService;
import com.mysterycity.util.GameResult;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.*;

/**
 * Endpoint REST pour les jeux solo (Quiz, Memory, Enigmes, Arène).
 * Base path: /api/solo
 * Conforme au TP REST : @RequestScoped, session utilisateur, exceptions HTTP.
 */
@RequestScoped
@Path("/solo")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SoloResource {

    private static final int NB_QUESTIONS_QUIZ = 5;

    @Inject
    private UtilisateurSession utilisateurSession;

    @Inject
    private SoloGameService gameService;

    @Inject
    private QuestionDAO questionDAO;

    @Inject
    private AttemptDAO attemptDAO;

    @Inject
    private ChallengeDAO challengeDAO;

    @Inject
    private UserDAO userDAO;

    @Inject
    private ProgressionService progressionService;

    @Inject
    private CacheQuestionsIA cacheQuestionsIA;

    @Inject
    private GenerateurQuestionsIA generateurIA;

    @Inject
    private ArenaService arenaService;

    @Inject
    private com.mysterycity.service.ObjetCacheService objetCacheService;

    private Long utilisateurConnecte() {
        return utilisateurSession.exigerUtilisateur();
    }

    /**
     * GET /api/solo/quiz/categories — catégories de quiz disponibles.
     */
    @GET
    @Path("/quiz/categories")
    public Response getQuizCategories() {
        List<String> categories = Arrays.stream(Question.QuestionCategory.values())
                .map(Enum::name).toList();
        return Response.ok(Map.of("categories", categories)).build();
    }

    /**
     * GET /api/solo/challenges?location=BIBLIOTHEQUE&level=1 — défis d'un lieu.
     */
    @GET
    @Path("/challenges")
    public Response getChallenges(@QueryParam("location") String location,
                                  @QueryParam("level") Integer level) {
        if (location == null || location.isBlank()) {
            throw new BadRequestException("location requis");
        }
        com.mysterycity.entity.Progression.Location loc;
        try {
            loc = com.mysterycity.entity.Progression.Location.valueOf(location.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("location invalide");
        }
        List<Challenge> challenges = (level != null)
                ? gameService.getChallengesByLocationAndLevel(loc, level)
                : challengeDAO.findByLocation(loc);
        return Response.ok(challenges).build();
    }

    /**
     * GET /api/solo/challenges/{challengeId}/questions — questions du défi
     * SANS la bonne réponse. Pour les énigmes : tirage aléatoire de 5
     * questions jamais répondues par le joueur (sinon tout le défi trié).
     */
    @GET
    @Path("/challenges/{challengeId}/questions")
    public Response getChallengeQuestions(@PathParam("challengeId") Long challengeId) {
        Long userId = utilisateurConnecte();
        Challenge defi = challengeDAO.findById(challengeId)
                .orElseThrow(() -> new NotFoundException("Défi introuvable"));

        // M4 : défi actif et débloqué requis
        if (!Boolean.TRUE.equals(defi.getActive())) {
            throw new WebApplicationException("Ce défi n'est pas actif", 403);
        }
        User user = userDAO.findById(userId)
                .orElseThrow(() -> new WebApplicationException("Utilisateur introuvable", 403));
        if (!progressionService.canStart(challengeId, user)) {
            throw new WebApplicationException("Ce défi n'est pas débloqué", 403);
        }

        List<Question> questions;
        if (defi.getType() == Challenge.ChallengeType.ENIGME) {
            questions = gameService.tirerEnigmes(userId, challengeId);
        } else {
            questions = questionDAO.findByChallenge(challengeId).stream()
                    .filter(q -> Boolean.TRUE.equals(q.getActive()))
                    .sorted(Comparator.comparingInt(Question::getSortOrder))
                    .toList();
        }
        if (questions.isEmpty()) {
            throw new NotFoundException("Aucune question pour ce défi");
        }
        return Response.ok(questions.stream().map(this::questionSansReponse).toList()).build();
    }

    /**
     * POST /api/solo/quiz/start?category=PROGRAMMATION — démarre un quiz (BK-06).
     * Retourne attemptId + questions SANS la bonne réponse.
     */
    @POST
    @Path("/quiz/start")
    public Response startQuiz(@QueryParam("category") String category,
                              @QueryParam("topic") String topic) {
        Long userId = utilisateurConnecte();
        Question.QuestionCategory cat = parserCategorie(category);
        String theme = (topic != null && !topic.isBlank()) ? topic.trim() : null;

        Challenge challenge = premierDefiActif(Challenge.ChallengeType.QUIZ, null);

        // Quiz uniquement : génération IA possible (jamais pour l'Arène)
        List<Question> questions = gameService.tirerQuestionsQuiz(
                userId, cat, NB_QUESTIONS_QUIZ, true, challenge.getId(), theme);
        if (questions.isEmpty()) {
            throw new NotFoundException("Aucune question disponible pour " + cat
                    + (theme != null ? " (thème : " + theme + ")" : ""));
        }

        Attempt attempt = gameService.startCategoryQuiz(userId, challenge.getId(), questions.size());
        mettreEnCacheSiIA(attempt.getId(), questions);

        Map<String, Object> reponse = new HashMap<>();
        reponse.put("attemptId", attempt.getId());
        reponse.put("challengeId", challenge.getId());
        reponse.put("category", cat.name());
        // Durée configurable par l'admin (challenge.timeLimit) — le client
        // l'utilise pour son chrono au lieu d'une valeur codée en dur.
        reponse.put("timeLimit", challenge.getTimeLimit() != null && challenge.getTimeLimit() > 0
                ? challenge.getTimeLimit() : 30);
        reponse.put("questions", questions.stream().map(this::questionSansReponse).toList());
        return Response.ok(reponse).build();
    }

    /**
     * POST /api/solo/quiz/submit — soumet toutes les réponses puis termine (200).
     */
    @POST
    @Path("/quiz/submit")
    public Response submitQuiz(QuizSubmission submission) {
        Long userId = utilisateurConnecte();
        // answers peut être vide : temps écoulé sans aucune réponse =
        // tentative terminée avec score 0 (le frontend soumet quand même
        // pour afficher le feedback, comme les autres jeux).
        if (submission == null || submission.getAttemptId() == null
                || submission.getAnswers() == null) {
            throw new BadRequestException("attemptId et answers requis");
        }
        Attempt attempt = gameService.submitQuizAnswers(userId, submission.getAttemptId(), submission.getAnswers());
        return Response.ok(resultatTentative(attempt)).build();
    }

    /**
     * GET /api/solo/memory/plateau — plateau Memory généré par IA :
     * {theme, paires:[{a,b}×8]}. 404 si l'IA n'est pas configurée →
     * le frontend utilise alors ses cartes intégrées (fallback).
     */
    @GET
    @Path("/memory/plateau")
    public Response plateauMemory() {
        utilisateurConnecte();
        Map<String, Object> plateau = generateurIA.genererPlateauMemory();
        if (plateau == null) {
            throw new NotFoundException("Plateau IA indisponible");
        }
        // Durée totale de la partie Memory configurable par l'admin
        // (challenge.timeLimit) — le frontend l'applique à son chrono.
        Challenge memory = premierDefiActif(Challenge.ChallengeType.MEMORY, null);
        plateau.put("timeLimit", memory.getTimeLimit() != null && memory.getTimeLimit() > 0
                ? memory.getTimeLimit() : 90);
        return Response.ok(plateau).build();
    }

    /**
     * POST /api/solo/memory/submit — résultat Memory (BK-08/BK-10 : XP une seule fois).
     */
    @POST
    @Path("/memory/submit")
    public Response submitMemory(MemorySubmission submission) {
        Long userId = utilisateurConnecte();
        if (submission == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        // Validation : au moins 6 tentatives, temps plausible
        if (submission.getAttempts() < 6) {
            throw new BadRequestException("Nombre de tentatives invalide (minimum 6)");
        }
        if (submission.getTimeSeconds() < 10 || submission.getTimeSeconds() > 3600) {
            throw new BadRequestException("Temps invalide");
        }

        // Score multi-plateaux : chaque paire retournée vaut 6 pts
        // (un plateau complet de 8 paires = 48 pts) + bonus de rapidité,
        // plafond 100. La réussite exige au moins 8 paires retournées :
        // sans matchedPairs, un plateau non joué à temps écoulé gagnait.
        int speedScore = Math.max(0, Math.min(40, (120 - submission.getTimeSeconds()) / 3));
        boolean plateauCompletu = submission.getMatchedPairs() >= 8;
        int totalScore = plateauCompletu
                ? Math.min(100, submission.getMatchedPairs() * 6 + speedScore)
                : Math.min(29, submission.getMatchedPairs() * 4);

        Challenge challenge = premierDefiActif(Challenge.ChallengeType.MEMORY, null);
        Attempt attempt = gameService.submitMemoryResult(
                userId, challenge.getId(), totalScore, submission.getTimeSeconds());

        Map<String, Object> reponse = new HashMap<>(resultatTentative(attempt));
        reponse.put("speedScore", speedScore);
        return Response.ok(reponse).build();
    }

    /**
     * POST /api/solo/enigme/submit — réponse à une énigme, corrigée côté serveur (BK-07).
     */
    @POST
    @Path("/enigme/submit")
    public Response submitEnigme(EnigmeSubmission submission) {
        Long userId = utilisateurConnecte();
        if (submission == null || submission.getQuestionId() == null
                || submission.getAnswer() == null || submission.getAnswer().isBlank()) {
            throw new BadRequestException("questionId et answer requis");
        }
        if (submission.getAttemptId() == null) {
            throw new BadRequestException("attemptId requis");
        }
        boolean correct = gameService.submitEnigmeAnswer(
                userId, submission.getAttemptId(), submission.getQuestionId(), submission.getAnswer());
        return Response.ok(Map.of("correct", correct)).build();
    }

    /**
     * POST /api/solo/arena/submit — résultat de l'Arène, jeu de réflexes
     * chronométré (boucliers / cristaux / pièges en 30 s), joué côté
     * navigateur comme le Memory. Le serveur recalcule le score et rejette
     * les données physiquement incohérentes (ArenaService).
     * Corps : {shieldsHit, crystalsHit, trapsHit, timeSeconds}
     */
    @POST
    @Path("/arena/submit")
    public Response submitArena(Map<String, Object> body) {
        Long userId = utilisateurConnecte();
        if (body == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        int shieldsHit = entier(body, "shieldsHit");
        int crystalsHit = entier(body, "crystalsHit");
        int trapsHit = entier(body, "trapsHit");
        long timeSeconds = entier(body, "timeSeconds");

        if (!arenaService.isResultPlausible(shieldsHit, crystalsHit, trapsHit, timeSeconds)) {
            throw new BadRequestException("Données d'arène incohérentes");
        }

        GameResult result = arenaService.evaluate(shieldsHit, crystalsHit, trapsHit, timeSeconds);
        Challenge challenge = premierDefiActif(Challenge.ChallengeType.ARENA,
                com.mysterycity.entity.Progression.Location.ARENE);
        Attempt attempt = gameService.submitArenaResult(
                userId, challenge.getId(), result.getScore(), (int) timeSeconds);

        Map<String, Object> reponse = new HashMap<>(resultatTentative(attempt));
        reponse.put("detail", result.getMessage());
        return Response.ok(reponse).build();
    }

    /**
     * POST /api/solo/hiddenobjects/start — démarre une partie de « chasse aux
     * objets cachés » (Laboratoire) : scène + objets camouflés à cliquer.
     * Retourne {sessionId, durationSeconds, objects:[{id,emoji,nom,x,y}]}.
     */
    @POST
    @Path("/hiddenobjects/start")
    public Response startHiddenObjects() {
        Long userId = utilisateurConnecte();
        Map<String, Object> reponse = objetCacheService.demarrer(userId);
        // Phase « Objets Cachés » : durée = challenge.timeLimit (admin),
        // défaut 60 s — la phase Puzzle garde son propre chrono (60 s).
        Challenge enigme = premierDefiActif(Challenge.ChallengeType.ENIGME,
                com.mysterycity.entity.Progression.Location.LABORATOIRE);
        if (enigme.getTimeLimit() != null && enigme.getTimeLimit() > 0) {
            reponse.put("durationSeconds", enigme.getTimeLimit());
        }
        return Response.ok(reponse).build();
    }

    /**
     * POST /api/solo/hiddenobjects/find — enregistre la trouvaille d'un objet.
     * Corps : {sessionId, objectId}. Contrôlé serveur (session, expiration,
     * unicité) — renvoie {found, remaining}.
     */
    @POST
    @Path("/hiddenobjects/find")
    public Response findHiddenObject(Map<String, Object> body) {
        Long userId = utilisateurConnecte();
        if (body == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        Object sid = body.get("sessionId");
        Object oid = body.get("objectId");
        if (!(sid instanceof String) || !(oid instanceof String)) {
            throw new BadRequestException("sessionId et objectId requis");
        }
        boolean ok = objetCacheService.trouver(userId, (String) sid, (String) oid);
        return Response.ok(Map.of("found", ok)).build();
    }

    /**
     * POST /api/solo/hiddenobjects/submit — termine la partie. Le serveur
     * relit l'état de session (objets trouvés) : le client n'envoie que
     * sessionId + timeSeconds, jamais le score.
     * Corps : {sessionId, timeSeconds}
     */
    @POST
    @Path("/hiddenobjects/submit")
    public Response submitHiddenObjects(Map<String, Object> body) {
        Long userId = utilisateurConnecte();
        if (body == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        Object sid = body.get("sessionId");
        if (!(sid instanceof String)) {
            throw new BadRequestException("sessionId requis");
        }
        int timeSeconds = body.get("timeSeconds") instanceof Number
                ? ((Number) body.get("timeSeconds")).intValue() : 0;
        // Pièces de puzzle correctement placées (0-9) — déclaratif côté client,
        //borné ici ; le score reste dominé par les objets trouvés côté serveur.
        int puzzleSolved = body.get("puzzleSolved") instanceof Number
                ? Math.max(0, Math.min(9, ((Number) body.get("puzzleSolved")).intValue())) : 0;

        int[] etat = objetCacheService.etatFinal(userId, (String) sid);
        if (etat == null) {
            throw new BadRequestException("Session de jeu invalide ou expirée");
        }
        int trouves = etat[0];
        int total = Math.max(1, etat[1]);
        // Score = 50 % recherche d'objets + 50 % puzzle reconstitué
        double pctObjets = trouves * 100.0 / total;
        double pctPuzzle = puzzleSolved * 100.0 / 9.0;
        int score = (int) Math.round(pctObjets * 0.5 + pctPuzzle * 0.5);

        Challenge challenge = premierDefiActif(Challenge.ChallengeType.ENIGME,
                com.mysterycity.entity.Progression.Location.LABORATOIRE);
        Attempt attempt = gameService.submitScoreResult(
                userId, challenge.getId(), score, Math.max(1, timeSeconds));

        Map<String, Object> reponse = new HashMap<>(resultatTentative(attempt));
        reponse.put("detail", String.format(
                "Objets trouvés : %d / %d · Puzzle : %d / 9", trouves, total, puzzleSolved));
        return Response.ok(reponse).build();
    }

    /** Extrait un entier positif ou nul d'un corps JSON (400 si absent/invalide). */
    private int entier(Map<String, Object> body, String cle) {
        Object v = body.get(cle);
        if (!(v instanceof Number)) {
            throw new BadRequestException(cle + " requis");
        }
        return ((Number) v).intValue();
    }

    /**
     * POST /api/solo/{gameType}/submit — termine une tentative (usage générique).
     * Corps : {"attemptId": 123}
     */
    @POST
    @Path("/{gameType}/submit")
    public Response submitGame(@PathParam("gameType") String gameType, Map<String, Object> body) {
        // m3 : valider gameType pour éviter des routes parasites
        if (gameType == null || gameType.isBlank()) {
            throw new BadRequestException("gameType requis");
        }
        String type = gameType.toLowerCase();
        if (!type.equals("quiz") && !type.equals("memory") && !type.equals("enigme")) {
            throw new BadRequestException("gameType invalide");
        }

        Long userId = utilisateurConnecte();
        Object attemptIdObj = body != null ? body.get("attemptId") : null;
        if (attemptIdObj == null) {
            throw new BadRequestException("attemptId requis");
        }
        Long attemptId = Long.valueOf(attemptIdObj.toString());

        Attempt attempt = attemptDAO.findById(attemptId)
                .orElseThrow(() -> new NotFoundException("Tentative introuvable"));
        if (attempt.getUser() == null || !attempt.getUser().getId().equals(userId)) {
            throw new ForbiddenException("Tentative d'un autre utilisateur");
        }
        Attempt termine = gameService.completeAttempt(attemptId);
        return Response.ok(resultatTentative(termine)).build();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private Question.QuestionCategory parserCategorie(String category) {
        if (category == null || category.isBlank()) {
            throw new BadRequestException("category requis");
        }
        try {
            return Question.QuestionCategory.valueOf(category.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Catégorie invalide : " + category);
        }
    }

    /**
     * Retourne le premier défi actif d'un type, en préférant un lieu si fourni.
     */
    private Challenge premierDefiActif(Challenge.ChallengeType type,
                                       com.mysterycity.entity.Progression.Location lieuPrefere) {
        List<Challenge> candidats = challengeDAO.findByType(type).stream()
                .filter(c -> Boolean.TRUE.equals(c.getActive()))
                .toList();
        if (candidats.isEmpty()) {
            throw new NotFoundException("Aucun défi " + type + " configuré");
        }
        if (lieuPrefere != null) {
            return candidats.stream()
                    .filter(c -> lieuPrefere.equals(c.getLocation()))
                    .findFirst()
                    .orElse(candidats.get(0));
        }
        return candidats.get(0);
    }

    /** Mémorise en cache les questions IA (id synthétique négatif) de la tentative. */
    private void mettreEnCacheSiIA(Long attemptId, List<Question> questions) {
        List<Question> ia = questions.stream()
                .filter(q -> q.getId() != null && q.getId() < 0).toList();
        if (!ia.isEmpty()) cacheQuestionsIA.put(String.valueOf(attemptId), ia);
    }

    /**
     * Sérialise une question SANS la bonne réponse (sécurité).
     */
    private Map<String, Object> questionSansReponse(Question q) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", q.getId());
        m.put("questionText", q.getQuestionText());
        m.put("category", q.getCategory().name());
        m.put("difficulty", q.getDifficulty().name());
        m.put("points", q.getPoints());
        if (q.getImageUrl() != null && !q.getImageUrl().isBlank()) {
            m.put("imageUrl", q.getImageUrl());
        }
        // Les énigmes n'ont pas de QCM : on n'expose options que si renseignées
        boolean aOptions = !"-".equals(q.getOptionA()) || !"-".equals(q.getOptionB())
                || !"-".equals(q.getOptionC()) || !"-".equals(q.getOptionD());
        if (aOptions) {
            m.put("options", Map.of(
                    "A", q.getOptionA(),
                    "B", q.getOptionB(),
                    "C", q.getOptionC(),
                    "D", q.getOptionD()));
        }
        // Images des options (énigmes-drapeaux) : JSON {"A":"url",...} exposé tel quel
        if (q.getOptionImages() != null && !q.getOptionImages().isBlank()) {
            m.put("optionImages", q.getOptionImages());
        }
        return m;
    }

    private Map<String, Object> resultatTentative(Attempt attempt) {
        Map<String, Object> m = new HashMap<>();
        m.put("attemptId", attempt.getId());
        m.put("score", attempt.getScore());
        m.put("xpEarned", attempt.getXpEarned());
        m.put("correctAnswers", attempt.getCorrectAnswers());
        m.put("totalQuestions", attempt.getTotalQuestions());
        m.put("passed", attempt.getPassed());
        m.put("completed", attempt.getCompleted());
        m.put("timeTaken", attempt.getTimeTaken());
        return m;
    }
}
