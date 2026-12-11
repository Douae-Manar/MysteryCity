package com.mysterycity.rest;

import com.mysterycity.dao.UserDAO;
import com.mysterycity.dao.FeedbackDAO;
import com.mysterycity.dao.QuestionDAO;
import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.GameSessionDAO;
import com.mysterycity.dao.AttemptDAO;
import com.mysterycity.dao.EnigmeDAO;
import com.mysterycity.entity.User;
import com.mysterycity.entity.Feedback;
import com.mysterycity.entity.Question;
import com.mysterycity.service.ReglesJeuService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Endpoint REST pour l'espace admin sécurisé.
 * Accessible uniquement par les utilisateurs avec le rôle ADMIN.
 * Permet de gérer les scores, les règles, les feedbacks et les statistiques.
 * Base path: /api/admin
 */
@RequestScoped
@Path("/admin")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RolesAllowed("ADMIN")
public class AdminResource {

    @Inject
    private UserDAO userDAO;

    @Inject
    private FeedbackDAO feedbackDAO;

    @Inject
    private QuestionDAO questionDAO;

    @Inject
    private ChallengeDAO challengeDAO;

    @Inject
    private GameSessionDAO gameSessionDAO;

    @Inject
    private AttemptDAO attemptDAO;

    @Inject
    private EnigmeDAO enigmeDAO;

    @Inject
    private ReglesJeuService regles;

    /**
     * Récupérer tous les utilisateurs (Admin uniquement).
     * GET /api/admin/users
     */
    @GET
    @Path("/users")
    public Response getAllUsers() {
        List<User> users = userDAO.findAll();
        return Response.ok(users).build();
    }

    /**
     * Modifier le score/XP d'un utilisateur.
     * PUT /api/admin/users/{id}/xp
     */
    @PUT
    @Path("/users/{id}/xp")
    @Transactional
    public Response updateUserXp(@PathParam("id") Long id, XpUpdateRequest request) {
        try {
            User user = userDAO.findById(id).orElse(null);
            if (user == null) {
                return Response.status(Response.Status.NOT_FOUND).build();
            }
            user.setTotalXp(request.getXp());
            userDAO.update(user);
            return Response.ok(user).build();
        } catch (Exception e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\": \"" + e.getMessage() + "\"}")
                    .build();
        }
    }

    /**
     * Modifier le niveau d'un utilisateur.
     * PUT /api/admin/users/{id}/level
     */
    @PUT
    @Path("/users/{id}/level")
    @Transactional
    public Response updateUserLevel(@PathParam("id") Long id, LevelUpdateRequest request) {
        try {
            User user = userDAO.findById(id).orElse(null);
            if (user == null) {
                return Response.status(Response.Status.NOT_FOUND).build();
            }
            user.setLevel(request.getLevel());
            userDAO.update(user);
            return Response.ok(user).build();
        } catch (Exception e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\": \"" + e.getMessage() + "\"}")
                    .build();
        }
    }

    /**
     * Modifier le rôle d'un utilisateur.
     * PUT /api/admin/users/{id}/role
     */
    @PUT
    @Path("/users/{id}/role")
    @Transactional
    public Response updateUserRole(@PathParam("id") Long id, RoleUpdateRequest request) {
        try {
            User user = userDAO.findById(id).orElse(null);
            if (user == null) {
                return Response.status(Response.Status.NOT_FOUND).build();
            }
            user.setRole(request.getRole());
            userDAO.update(user);
            return Response.ok(user).build();
        } catch (Exception e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity("{\"error\": \"" + e.getMessage() + "\"}")
                    .build();
        }
    }

    /**
     * Supprimer un utilisateur.
     * DELETE /api/admin/users/{id}
     */
    @DELETE
    @Path("/users/{id}")
    @Transactional
    public Response deleteUser(@PathParam("id") Long id) {
        userDAO.deleteById(id);
        return Response.noContent().build();
    }

    /**
     * Récupérer tous les feedbacks (Admin uniquement).
     * GET /api/admin/feedbacks
     */
    @GET
    @Path("/feedbacks")
    public Response getAllFeedbacks() {
        List<Feedback> feedbacks = feedbackDAO.findAll();
        return Response.ok(feedbacks).build();
    }

    /**
     * Récupérer les statistiques d'usage.
     * GET /api/admin/stats
     */
    @GET
    @Path("/stats")
    public Response getStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUsers", userDAO.count());
        stats.put("totalFeedbacks", feedbackDAO.count());
        stats.put("totalQuestions", questionDAO.count());
        stats.put("totalSessions", gameSessionDAO.count());
        stats.put("totalAttempts", attemptDAO.count());
        stats.put("averageRatingSolo", feedbackDAO.getAverageRating(Feedback.GameMode.SOLO));
        stats.put("averageRatingCollective", feedbackDAO.getAverageRating(Feedback.GameMode.COLLECTIVE));

        // Activité du jour et taux de réussite (BK-20)
        java.time.LocalDateTime debutJour = java.time.LocalDate.now().atStartOfDay();
        long partiesAujourdhui = gameSessionDAO.countCreatedSince(debutJour);
        long escapeReussies = gameSessionDAO.countResultSince("ESCAPED", debutJour);
        long escapeTerminees = gameSessionDAO.countResultSince("TIME_OUT", debutJour) + escapeReussies;
        long tentativesJour = attemptDAO.countCompletedSince(debutJour, false);
        long tentativesReussies = attemptDAO.countCompletedSince(debutJour, true);
        stats.put("partiesAujourdhui", partiesAujourdhui);
        stats.put("tauxReussiteEscape", escapeTerminees > 0
                ? Math.round(escapeReussies * 1000.0 / escapeTerminees) / 10.0 : 0.0);
        stats.put("tentativesAujourdhui", tentativesJour);
        stats.put("tentativesReussiesAujourdhui", tentativesReussies);
        stats.put("tauxReussiteSolo", tentativesJour > 0
                ? Math.round(tentativesReussies * 1000.0 / tentativesJour) / 10.0 : 0.0);
        return Response.ok(stats).build();
    }

    // ------------------------------------------------------------------
    // Gestion des questions — BK-20
    // ------------------------------------------------------------------

    /**
     * GET /api/admin/questions?category=&active= — Liste des questions.
     */
    @GET
    @Path("/questions")
    public Response getQuestions(@QueryParam("category") String category,
                                 @QueryParam("active") Boolean active) {
        List<Question> questions;
        if (category != null && !category.isBlank()) {
            try {
                Question.QuestionCategory cat = Question.QuestionCategory.valueOf(category.toUpperCase());
                questions = questionDAO.findByCategory(cat);
            } catch (IllegalArgumentException e) {
                return badRequest("catégorie invalide");
            }
        } else {
            questions = questionDAO.findAll();
        }
        if (active != null) {
            questions = questions.stream()
                    .filter(q -> active.equals(q.getActive()))
                    .toList();
        }
        return Response.ok(questions).build();
    }

    /**
     * POST /api/admin/questions — Crée une question.
     * Corps : questionText, category, difficulty, points, optionA-D, correctAnswer (A-D), challengeId?
     */
    @POST
    @Path("/questions")
    @Transactional
    public Response createQuestion(Map<String, Object> donnees) {
        String texte = (String) donnees.get("questionText");
        if (texte == null || texte.isBlank()) {
            return badRequest("questionText requis");
        }
        String bonneReponse = (String) donnees.get("correctAnswer");
        if (bonneReponse == null || !bonneReponse.matches("(?i)[A-D]")) {
            return badRequest("correctAnswer doit être A, B, C ou D");
        }

        Question q = new Question();
        q.setQuestionText(texte);
        q.setCategory(enumOuDefaut(donnees.get("category"), Question.QuestionCategory.CULTURE,
                Question.QuestionCategory.class));
        q.setDifficulty(enumOuDefaut(donnees.get("difficulty"), Question.Difficulty.MEDIUM,
                Question.Difficulty.class));
        if (donnees.get("points") != null) q.setPoints(((Number) donnees.get("points")).intValue());
        if (donnees.get("sortOrder") != null) q.setSortOrder(((Number) donnees.get("sortOrder")).intValue());
        q.setOptionA((String) donnees.get("optionA"));
        q.setOptionB((String) donnees.get("optionB"));
        q.setOptionC((String) donnees.get("optionC"));
        q.setOptionD((String) donnees.get("optionD"));
        q.setCorrectAnswer(bonneReponse.toUpperCase());

        if (donnees.get("challengeId") != null) {
            Long challengeId = ((Number) donnees.get("challengeId")).longValue();
            challengeDAO.findById(challengeId).ifPresent(q::setChallenge);
        }

        Question cree = questionDAO.create(q);
        return Response.status(Response.Status.CREATED).entity(cree).build();
    }

    /**
     * PUT /api/admin/questions/{id} — Met à jour une question (champs fournis).
     */
    @PUT
    @Path("/questions/{id}")
    @Transactional
    public Response updateQuestion(@PathParam("id") Long id, Map<String, Object> donnees) {
        Optional<Question> opt = questionDAO.findById(id);
        if (opt.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        Question q = opt.get();

        if (donnees.get("questionText") != null) q.setQuestionText((String) donnees.get("questionText"));
        if (donnees.get("category") != null) {
            q.setCategory(Question.QuestionCategory.valueOf(
                    donnees.get("category").toString().toUpperCase()));
        }
        if (donnees.get("difficulty") != null) {
            q.setDifficulty(Question.Difficulty.valueOf(
                    donnees.get("difficulty").toString().toUpperCase()));
        }
        if (donnees.get("points") != null) q.setPoints(((Number) donnees.get("points")).intValue());
        if (donnees.get("sortOrder") != null) q.setSortOrder(((Number) donnees.get("sortOrder")).intValue());
        if (donnees.get("optionA") != null) q.setOptionA((String) donnees.get("optionA"));
        if (donnees.get("optionB") != null) q.setOptionB((String) donnees.get("optionB"));
        if (donnees.get("optionC") != null) q.setOptionC((String) donnees.get("optionC"));
        if (donnees.get("optionD") != null) q.setOptionD((String) donnees.get("optionD"));
        if (donnees.get("correctAnswer") != null) {
            String reponse = donnees.get("correctAnswer").toString();
            if (!reponse.matches("(?i)[A-D]")) {
                return badRequest("correctAnswer doit être A, B, C ou D");
            }
            q.setCorrectAnswer(reponse.toUpperCase());
        }
        if (donnees.get("active") != null) q.setActive((Boolean) donnees.get("active"));
        if (donnees.get("challengeId") != null) {
            challengeDAO.findById(((Number) donnees.get("challengeId")).longValue())
                    .ifPresent(q::setChallenge);
        }
        return Response.ok(questionDAO.update(q)).build();
    }

    /**
     * DELETE /api/admin/questions/{id} — Désactive la question (soft delete :
     * les AttemptAnswer existants restent cohérents).
     */
    @DELETE
    @Path("/questions/{id}")
    @Transactional
    public Response deleteQuestion(@PathParam("id") Long id) {
        Optional<Question> opt = questionDAO.findById(id);
        if (opt.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        questionDAO.setActive(id, false);
        return Response.noContent().build();
    }

    // ------------------------------------------------------------------
    // Énigmes de l'Escape Room — BK-20
    // ------------------------------------------------------------------

    /**
     * GET /api/admin/enigmes?active= — Liste le catalogue d'énigmes.
     */
    @GET
    @Path("/enigmes")
    public Response getEnigmes(@QueryParam("active") Boolean active) {
        List<com.mysterycity.entity.Enigme> enigmes = active != null
                ? enigmeDAO.findAll().stream().filter(e -> active.equals(e.getActive())).toList()
                : enigmeDAO.findAll();
        return Response.ok(enigmes).build();
    }

    /**
     * POST /api/admin/enigmes — Ajoute une énigme au catalogue.
     * Corps : title, description, solution, clueText, active?
     */
    @POST
    @Path("/enigmes")
    @Transactional
    public Response createEnigme(Map<String, Object> donnees) {
        String titre = (String) donnees.get("title");
        String solution = (String) donnees.get("solution");
        if (titre == null || titre.isBlank() || solution == null || solution.isBlank()) {
            return badRequest("title et solution requis");
        }
        com.mysterycity.entity.Enigme e = new com.mysterycity.entity.Enigme();
        e.setTitle(titre);
        e.setDescription((String) donnees.get("description"));
        e.setSolution(solution);
        e.setClueText((String) donnees.get("clueText"));
        if (donnees.get("active") != null) e.setActive((Boolean) donnees.get("active"));
        return Response.status(Response.Status.CREATED).entity(enigmeDAO.create(e)).build();
    }

    /**
     * PUT /api/admin/enigmes/{id} — Met à jour une énigme (champs fournis).
     */
    @PUT
    @Path("/enigmes/{id}")
    @Transactional
    public Response updateEnigme(@PathParam("id") Long id, Map<String, Object> donnees) {
        Optional<com.mysterycity.entity.Enigme> opt = enigmeDAO.findById(id);
        if (opt.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        com.mysterycity.entity.Enigme e = opt.get();
        if (donnees.get("title") != null) e.setTitle((String) donnees.get("title"));
        if (donnees.get("description") != null) e.setDescription((String) donnees.get("description"));
        if (donnees.get("solution") != null) e.setSolution((String) donnees.get("solution"));
        if (donnees.get("clueText") != null) e.setClueText((String) donnees.get("clueText"));
        if (donnees.get("active") != null) e.setActive((Boolean) donnees.get("active"));
        return Response.ok(enigmeDAO.update(e)).build();
    }

    /**
     * DELETE /api/admin/enigmes/{id} — Retire l'énigme du tirage (active=false).
     */
    @DELETE
    @Path("/enigmes/{id}")
    @Transactional
    public Response deleteEnigme(@PathParam("id") Long id) {
        if (enigmeDAO.findById(id).isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        enigmeDAO.setActive(id, false);
        return Response.noContent().build();
    }

    // ------------------------------------------------------------------
    // Règles de jeu (durées, XP, seuils) — BK-20
    // ------------------------------------------------------------------

    /**
     * GET /api/admin/regles — Liste les clés connues et leurs valeurs.
     */
    @GET
    @Path("/regles")
    public Response getRegles() {
        return Response.ok(regles.toutesLesRegles()).build();
    }

    /**
     * PUT /api/admin/regles — Met à jour les clés fournies.
     * Corps : {"duree_vote": 45, "xp_pre_victoire": 150, ...}
     */
    @PUT
    @Path("/regles")
    @Transactional
    public Response updateRegles(Map<String, Object> donnees) {
        regles.modifierRegles(donnees);
        return Response.ok(regles.toutesLesRegles()).build();
    }

    private Response badRequest(String message) {
        return Response.status(Response.Status.BAD_REQUEST)
                .entity(Map.of("erreur", message)).build();
    }

    @SuppressWarnings("unchecked")
    private <E extends Enum<E>> E enumOuDefaut(Object valeur, E defaut, Class<E> type) {
        if (valeur == null) return defaut;
        try {
            return Enum.valueOf(type, valeur.toString().toUpperCase());
        } catch (IllegalArgumentException e) {
            return defaut;
        }
    }

    // DTOs pour les requêtes admin
    public static class XpUpdateRequest {
        private Integer xp;
        public Integer getXp() { return xp; }
        public void setXp(Integer xp) { this.xp = xp; }
    }

    public static class LevelUpdateRequest {
        private Integer level;
        public Integer getLevel() { return level; }
        public void setLevel(Integer level) { this.level = level; }
    }

    public static class RoleUpdateRequest {
        private User.UserRole role;
        public User.UserRole getRole() { return role; }
        public void setRole(User.UserRole role) { this.role = role; }
    }
}
