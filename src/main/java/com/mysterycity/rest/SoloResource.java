package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.AttemptDAO;
import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.QuestionDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.dto.ChallengeDTO;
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

    // Utilisateur connecté
    private Long utilisateurConnecte() {
        return utilisateurSession.exigerUtilisateur();
    }

    // Catégories de quiz
    @GET
    @Path("/quiz/categories")
    public Response getQuizCategories() {
        List<String> categories = Arrays.stream(Question.QuestionCategory.values())
                .map(Enum::name).toList();
        return Response.ok(Map.of("categories", categories)).build();
    }

    // Liste des défis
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
        return Response.ok(challenges.stream().map(ChallengeDTO::from).toList()).build();
    }

    // Questions du défi
    @GET
    @Path("/challenges/{challengeId}/questions")
    public Response getChallengeQuestions(@PathParam("challengeId") Long challengeId) {
        Long userId = utilisateurConnecte();
        Challenge defi = challengeDAO.findById(challengeId)
                .orElseThrow(() -> new NotFoundException("Défi introuvable"));

        // Défi actif et débloqué requis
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

    // Démarre le quiz
    @POST
    @Path("/quiz-attempts")
    public Response startQuiz(@QueryParam("category") String category,
                              @QueryParam("topic") String topic) {
        Long userId = utilisateurConnecte();
        Question.QuestionCategory cat = parserCategorie(category);
        String theme = (topic != null && !topic.isBlank()) ? topic.trim() : null;

        Challenge challenge = premierDefiActif(Challenge.ChallengeType.QUIZ, null);

        // Génération IA (quiz seul)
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
        reponse.put("timeLimit", challenge.getTimeLimit() != null && challenge.getTimeLimit() > 0
                ? challenge.getTimeLimit() : 30);
        reponse.put("questions", questions.stream().map(this::questionSansReponse).toList());
        return Response.ok(reponse).build();
    }

    // Soumet le quiz
    @POST
    @Path("/quiz-attempts/{attemptId}/answers")
    public Response submitQuiz(@PathParam("attemptId") Long attemptId, QuizSubmission submission) {
        Long userId = utilisateurConnecte();
        if (attemptId == null || submission == null || submission.getAnswers() == null) {
            throw new BadRequestException("attemptId et answers requis");
        }
        Attempt attempt = gameService.submitQuizAnswers(userId, attemptId, submission.getAnswers());
        return Response.ok(resultatTentative(attempt)).build();
    }

    // Plateau mémoire
    @POST
    @Path("/memory-boards")
    public Response plateauMemory() {
        utilisateurConnecte();
        Map<String, Object> plateau = generateurIA.genererPlateauMemory();
        if (plateau == null) {
            throw new NotFoundException("Plateau IA indisponible");
        }
        Challenge memory = premierDefiActif(Challenge.ChallengeType.MEMORY, null);
        // Copie mutable du plateau
        Map<String, Object> reponse = new HashMap<>(plateau);
        reponse.put("timeLimit", memory.getTimeLimit() != null && memory.getTimeLimit() > 0
                ? memory.getTimeLimit() : 90);
        return Response.ok(reponse).build();
    }

    // Soumet résultat mémoire
    @POST
    @Path("/memory-results")
    public Response submitMemory(MemorySubmission submission) {
        Long userId = utilisateurConnecte();
        if (submission == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        // Validation: au moins 6 tentatives, temps plausible
        if (submission.getAttempts() < 6) {
            throw new BadRequestException("Nombre de tentatives invalide (minimum 6)");
        }
        if (submission.getTimeSeconds() < 10 || submission.getTimeSeconds() > 3600) {
            throw new BadRequestException("Temps invalide");
        }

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

    // Soumet énigme
    @POST
    @Path("/enigme-answers")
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

    // Soumet résultat arène
    @POST
    @Path("/arena-results")
    public Response submitArena(Map<String, Object> body) {
        Long userId = utilisateurConnecte();
        if (body == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        int shieldsHit = Reponses.entierObligatoire(body, "shieldsHit");
        int crystalsHit = Reponses.entierObligatoire(body, "crystalsHit");
        int trapsHit = Reponses.entierObligatoire(body, "trapsHit");
        long timeSeconds = Reponses.entierObligatoire(body, "timeSeconds");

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

    // Démarre objets cachés
    @POST
    @Path("/hiddenobjects-sessions")
    public Response startHiddenObjects() {
        Long userId = utilisateurConnecte();
        Map<String, Object> reponse = objetCacheService.demarrer(userId);
        Challenge enigme = premierDefiActif(Challenge.ChallengeType.ENIGME,
                com.mysterycity.entity.Progression.Location.LABORATOIRE);
        if (enigme.getTimeLimit() != null && enigme.getTimeLimit() > 0) {
            reponse.put("durationSeconds", enigme.getTimeLimit());
        }
        return Response.ok(reponse).build();
    }

    // Enregistre trouvaille
    @POST
    @Path("/hiddenobjects-findings")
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

    // Soumet objets cachés
    @POST
    @Path("/hiddenobjects-results")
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
        int puzzleSolved = body.get("puzzleSolved") instanceof Number
                ? Math.max(0, Math.min(9, ((Number) body.get("puzzleSolved")).intValue())) : 0;

        int[] etat = objetCacheService.etatFinal(userId, (String) sid);
        if (etat == null) {
            throw new BadRequestException("Session de jeu invalide ou expirée");
        }
        int trouves = etat[0];
        int total = Math.max(1, etat[1]);
        // Score mixte objets+puzzle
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

    // Soumet résultat de jeu
    @POST
    @Path("/{gameType}/results")
    public Response submitGame(@PathParam("gameType") String gameType, Map<String, Object> body) {
        // Valide le type de jeu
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

    // Helpers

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

    // Premier défi actif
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

    // Met en cache si IA
    private void mettreEnCacheSiIA(Long attemptId, List<Question> questions) {
        List<Question> ia = questions.stream()
                .filter(q -> q.getId() != null && q.getId() < 0).toList();
        if (!ia.isEmpty()) cacheQuestionsIA.put(String.valueOf(attemptId), ia);
    }

    // Question sans réponse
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

        boolean aOptions = !"-".equals(q.getOptionA()) || !"-".equals(q.getOptionB())
                || !"-".equals(q.getOptionC()) || !"-".equals(q.getOptionD());
        if (aOptions) {
            m.put("options", Map.of(
                    "A", q.getOptionA(),
                    "B", q.getOptionB(),
                    "C", q.getOptionC(),
                    "D", q.getOptionD()));
        }

        if (q.getOptionImages() != null && !q.getOptionImages().isBlank()) {
            m.put("optionImages", q.getOptionImages());
        }
        return m;
    }

    // Résultat de la tentative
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

