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
import com.mysterycity.entity.Progression;
import com.mysterycity.entity.Question;
import com.mysterycity.entity.User;
import com.mysterycity.service.ArenaService;
import com.mysterycity.service.CacheQuestionsIA;
import com.mysterycity.service.GenerateurQuestionsIA;
import com.mysterycity.service.ProgressionService;
import com.mysterycity.service.SoloGameService;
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
    private static final int NB_QUESTIONS_ARENE = 8;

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

    private Long utilisateurConnecte() {
        return utilisateurSession.exigerUtilisateur();
    }

    @GET
    @Path("/quiz/categories")
    public Response getQuizCategories() {
        List<String> categories = Arrays.stream(Question.QuestionCategory.values())
                .map(Enum::name).toList();
        return Response.ok(Map.of("categories", categories)).build();
    }

    @GET
    @Path("/challenges")
    public Response getChallenges(@QueryParam("location") String location,
                                  @QueryParam("level") Integer level) {
        if (location == null || location.isBlank()) {
            throw new BadRequestException("location requis");
        }
        Progression.Location loc;
        try {
            loc = Progression.Location.valueOf(location.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("location invalide");
        }
        List<Challenge> challenges = (level != null)
                ? gameService.getChallengesByLocationAndLevel(loc, level)
                : challengeDAO.findByLocation(loc);
        return Response.ok(challenges).build();
    }

    @GET
    @Path("/challenges/{challengeId}/questions")
    public Response getChallengeQuestions(@PathParam("challengeId") Long challengeId) {
        Long userId = utilisateurConnecte();
        Challenge defi = challengeDAO.findById(challengeId)
                .orElseThrow(() -> new NotFoundException("Défi introuvable"));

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

    @POST
    @Path("/quiz/start")
    public Response startQuiz(@QueryParam("category") String category,
                              @QueryParam("topic") String topic) {
        Long userId = utilisateurConnecte();
        User user = userDAO.findById(userId).orElse(null);
        Integer niveauJoueur = user != null ? user.getLevel() : null;

        Challenge challenge = premierDefiActif(Challenge.ChallengeType.QUIZ, null);
        List<Question> questions;
        String labelTopic;

        if (topic != null && !topic.isBlank()) {
            labelTopic = topic.trim();
            questions = generateurIA.genererLibre(labelTopic, NB_QUESTIONS_QUIZ, List.of(), niveauJoueur);
            if (questions.isEmpty()) {
                Question.QuestionCategory fallbackCat = parserCategorieOuDefaut(category);
                questions = gameService.tirerQuestionsQuiz(userId, fallbackCat, NB_QUESTIONS_QUIZ, true);
            }
        } else {
            Question.QuestionCategory cat = parserCategorie(category);
            labelTopic = cat.name();
            questions = gameService.tirerQuestionsQuiz(userId, cat, NB_QUESTIONS_QUIZ, true);
        }

        if (questions.isEmpty()) {
            throw new NotFoundException("Aucune question disponible pour " + labelTopic);
        }

        Attempt attempt = gameService.startCategoryQuiz(userId, challenge.getId(), questions.size());
        mettreEnCacheSiIA(attempt.getId(), questions);

        Map<String, Object> reponse = new HashMap<>();
        reponse.put("attemptId", attempt.getId());
        reponse.put("challengeId", challenge.getId());
        reponse.put("category", labelTopic);
        reponse.put("questions", questions.stream().map(this::questionSansReponse).toList());
        return Response.ok(reponse).build();
    }

    @POST
    @Path("/quiz/submit")
    public Response submitQuiz(QuizSubmission submission) {
        Long userId = utilisateurConnecte();
        if (submission == null || submission.getAttemptId() == null
                || submission.getAnswers() == null || submission.getAnswers().isEmpty()) {
            throw new BadRequestException("attemptId et answers requis");
        }
        Attempt attempt = gameService.submitQuizAnswers(userId, submission.getAttemptId(), submission.getAnswers());
        return Response.ok(resultatTentative(attempt)).build();
    }

    @GET
    @Path("/memory/plateau")
    public Response plateauMemory() {
        utilisateurConnecte();
        Map<String, Object> plateau = generateurIA.genererPlateauMemory();
        if (plateau == null) {
            throw new NotFoundException("Plateau IA indisponible");
        }
        return Response.ok(plateau).build();
    }

    @POST
    @Path("/memory/submit")
    public Response submitMemory(MemorySubmission submission) {
        Long userId = utilisateurConnecte();
        if (submission == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        if (submission.getAttempts() < 6) {
            throw new BadRequestException("Nombre de tentatives invalide (minimum 6)");
        }
        if (submission.getTimeSeconds() < 10 || submission.getTimeSeconds() > 3600) {
            throw new BadRequestException("Temps invalide");
        }

        int efficiencyScore = Math.max(0, Math.min(60, (12 - submission.getAttempts()) * 10));
        int speedScore = Math.max(0, Math.min(40, (120 - submission.getTimeSeconds()) / 3));
        int totalScore = efficiencyScore + speedScore;

        Challenge challenge = premierDefiActif(Challenge.ChallengeType.MEMORY, null);
        Attempt attempt = gameService.submitMemoryResult(
                userId, challenge.getId(), totalScore, submission.getTimeSeconds());

        Map<String, Object> reponse = new HashMap<>(resultatTentative(attempt));
        reponse.put("efficiencyScore", efficiencyScore);
        reponse.put("speedScore", speedScore);
        return Response.ok(reponse).build();
    }

    @POST
    @Path("/enigmes/start")
    public Response startEnigmes() {
        Long userId = utilisateurConnecte();
        Challenge challenge = premierDefiActif(
                Challenge.ChallengeType.ENIGME,
                Progression.Location.LABORATOIRE);

        Attempt attempt = gameService.startAttempt(userId, challenge.getId());
        List<Question> questions = gameService.tirerEnigmes(userId, challenge.getId());
        if (questions.isEmpty()) {
            throw new NotFoundException("Aucune énigme disponible");
        }
        mettreEnCacheSiIA(attempt.getId(), questions);

        Map<String, Object> reponse = new HashMap<>();
        reponse.put("attemptId", attempt.getId());
        reponse.put("challengeId", challenge.getId());
        reponse.put("questions", questions.stream().map(this::questionSansReponse).toList());
        return Response.ok(reponse).build();
    }

    @POST
    @Path("/enigmes/submit")
    public Response submitEnigmes(Map<String, Object> body) {
        Long userId = utilisateurConnecte();
        if (body == null || body.get("attemptId") == null) {
            throw new BadRequestException("attemptId requis");
        }
        Long attemptId = Long.valueOf(body.get("attemptId").toString());

        Object rawAnswers = body.get("answers");
        if (rawAnswers instanceof Map<?, ?> answersMap) {
            for (Map.Entry<?, ?> entry : answersMap.entrySet()) {
                if (entry.getKey() == null || entry.getValue() == null) continue;
                Long questionId = Long.valueOf(entry.getKey().toString());
                String answer = entry.getValue().toString();
                gameService.submitEnigmeAnswer(userId, attemptId, questionId, answer);
            }
        }

        Attempt termine = gameService.completeAttempt(attemptId);
        return Response.ok(resultatTentative(termine)).build();
    }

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

    @POST
    @Path("/arena/start")
    public Response startArena() {
        Long userId = utilisateurConnecte();
        Challenge challenge = premierDefiActif(
                Challenge.ChallengeType.ARENA,
                Progression.Location.ARENE);

        List<Question> questions = gameService.tirerQuestionsArena(userId, challenge.getId(), NB_QUESTIONS_ARENE, true);
        if (questions.isEmpty()) {
            throw new NotFoundException("Aucune question disponible pour l'Arène");
        }

        Attempt attempt = gameService.startCategoryQuiz(userId, challenge.getId(), questions.size());
        mettreEnCacheSiIA(attempt.getId(), questions);

        Map<String, Object> reponse = new HashMap<>();
        reponse.put("attemptId", attempt.getId());
        reponse.put("challengeId", challenge.getId());
        reponse.put("timeLimit", challenge.getTimeLimit());
        reponse.put("questions", questions.stream().map(this::questionSansReponse).toList());
        return Response.ok(reponse).build();
    }

    @POST
    @Path("/arena/submit")
    public Response submitArena(Map<String, Object> body) {
        Long userId = utilisateurConnecte();
        if (body == null) {
            throw new BadRequestException("Corps de requête manquant");
        }

        if (body.get("attemptId") != null) {
            Long attemptId = Long.valueOf(body.get("attemptId").toString());
            Map<Long, String> parsedAnswers = new HashMap<>();
            Object rawAnswers = body.get("answers");
            if (rawAnswers instanceof Map<?, ?> answersMap) {
                for (Map.Entry<?, ?> entry : answersMap.entrySet()) {
                    if (entry.getKey() == null || entry.getValue() == null) continue;
                    parsedAnswers.put(Long.valueOf(entry.getKey().toString()), entry.getValue().toString());
                }
            }
            Attempt attempt = gameService.submitArenaAnswers(userId, attemptId, parsedAnswers);
            return Response.ok(resultatTentative(attempt)).build();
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
                Progression.Location.ARENE);
        Attempt attempt = gameService.submitArenaResult(
                userId, challenge.getId(), result.getScore(), (int) timeSeconds);

        Map<String, Object> reponse = new HashMap<>(resultatTentative(attempt));
        reponse.put("detail", result.getMessage());
        return Response.ok(reponse).build();
    }

    private int entier(Map<String, Object> body, String cle) {
        Object v = body.get(cle);
        if (!(v instanceof Number)) {
            throw new BadRequestException(cle + " requis");
        }
        return ((Number) v).intValue();
    }

    @POST
    @Path("/{gameType}/submit")
    public Response submitGame(@PathParam("gameType") String gameType, Map<String, Object> body) {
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

    private Question.QuestionCategory parserCategorieOuDefaut(String category) {
        if (category == null || category.isBlank()) {
            return Question.QuestionCategory.CULTURE;
        }
        try {
            return Question.QuestionCategory.valueOf(category.toUpperCase());
        } catch (IllegalArgumentException e) {
            return Question.QuestionCategory.CULTURE;
        }
    }

    private Challenge premierDefiActif(Challenge.ChallengeType type,
                                       Progression.Location lieuPrefere) {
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

    private void mettreEnCacheSiIA(Long attemptId, List<Question> questions) {
        List<Question> ia = questions.stream()
                .filter(q -> q.getId() != null && q.getId() < 0).toList();
        if (!ia.isEmpty()) cacheQuestionsIA.put(String.valueOf(attemptId), ia);
    }

    private Map<String, Object> questionSansReponse(Question q) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", q.getId());
        m.put("questionText", q.getQuestionText());
        m.put("category", q.getCategory().name());
        m.put("difficulty", q.getDifficulty().name());
        m.put("points", q.getPoints());
        boolean aOptions = !"-".equals(q.getOptionA()) || !"-".equals(q.getOptionB())
                || !"-".equals(q.getOptionC()) || !"-".equals(q.getOptionD());
        if (aOptions) {
            m.put("options", Map.of(
                    "A", q.getOptionA(),
                    "B", q.getOptionB(),
                    "C", q.getOptionC(),
                    "D", q.getOptionD()));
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