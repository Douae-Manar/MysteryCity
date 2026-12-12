package com.mysterycity.rest;

import com.mysterycity.dao.*;
import com.mysterycity.entity.*;
import com.mysterycity.service.FeedbackService;
import com.mysterycity.service.GenerateurQuestionsIA;
import com.mysterycity.service.PlanificateurSalles;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AdminResource — API REST de l'espace administrateur (/api/admin/*).
 * Chaque route est protégée par AdminSecurityFilter (rôle ADMIN requis → 403).
 * Données : statistiques, utilisateurs, questions/énigmes (génération IA),
 * règles de jeu et statut IA.
 */
@Path("/admin")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AdminResource {

    /** Bornes [min, max] par clé de règle — évite qu'une valeur aberrante
     *  (durée 0, quota négatif) casse le jeu pour tous les joueurs. */
    private static final Map<String, long[]> BORNES_REGLES = Map.ofEntries(
            Map.entry("duree_instructions", new long[]{5, 300}),
            Map.entry("duree_role_reveal", new long[]{3, 120}),
            Map.entry("duree_investigation", new long[]{10, 600}),
            Map.entry("duree_debat", new long[]{30, 600}),
            Map.entry("duree_vote", new long[]{10, 300}),
            Map.entry("duree_resultat", new long[]{3, 120}),
            Map.entry("duree_escape", new long[]{60, 7200}),
            Map.entry("nb_enigmes_escape", new long[]{3, 20}),
            Map.entry("enigmes_requises_escape", new long[]{1, 20}),
            Map.entry("essais_par_enigme", new long[]{1, 10}),
            Map.entry("xp_par_niveau", new long[]{10, 10000}),
            Map.entry("xp_pre_victoire", new long[]{0, 10000}),
            Map.entry("xp_victoire_suivante", new long[]{0, 10000}),
            Map.entry("xp_defaite", new long[]{0, 10000}),
            Map.entry("xp_escape_pre", new long[]{0, 10000}),
            Map.entry("xp_escape_suivante", new long[]{0, 10000})
    );

    @Inject private UserDAO userDAO;
    @Inject private QuestionDAO questionDAO;
    @Inject private ChallengeDAO challengeDAO;
    @Inject private EnigmeDAO enigmeDAO;
    @Inject private ParametreJeuDAO parametreDAO;
    @Inject private GameSessionDAO gameSessionDAO;
    @Inject private AttemptDAO attemptDAO;
    @Inject private FeedbackDAO feedbackDAO;
    @Inject private FeedbackService feedbackService;
    @Inject private GenerateurQuestionsIA generateurIA;
    @Inject private PlanificateurSalles planificateur;
    @Inject private com.mysterycity.service.NotificationService notificationService;

    // ==================================================================
    // Tableau de bord
    // ==================================================================

    /** GET /api/admin/stats — compteurs globaux et activité du jour. */
    @GET
    @Path("/stats")
    public Response getStats() {
        LocalDateTime debutJour = LocalDateTime.now().toLocalDate().atStartOfDay();
        long partiesAujourdhui = gameSessionDAO.countCreatedSince(debutJour);
        long tentativesAujourdhui = attemptDAO.countCreatedSince(debutJour);
        long reussiesAujourdhui = attemptDAO.countPassedSince(debutJour);

        // Taux de réussite par famille de jeu (solo vs collectif)
        double[] taux = tauxParFamille(debutJour);

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUsers", userDAO.count());
        stats.put("totalQuestions", questionDAO.count());
        stats.put("totalEnigmes", enigmeDAO.count());
        stats.put("totalSessions", gameSessionDAO.count());
        stats.put("totalAttempts", attemptDAO.count());
        stats.put("totalFeedbacks", feedbackService.count());
        stats.put("averageRating", feedbackService.getAverageRating());
        stats.put("averageRatingSolo", feedbackDAO.getAverageRatingByGameMode(Feedback.GameMode.SOLO));
        stats.put("averageRatingCollective", feedbackDAO.getAverageRatingByGameMode(Feedback.GameMode.COLLECTIVE));
        stats.put("partiesAujourdhui", partiesAujourdhui);
        stats.put("tentativesAujourdhui", tentativesAujourdhui);
        stats.put("tentativesReussiesAujourdhui", reussiesAujourdhui);
        stats.put("tauxReussiteSolo", taux[0]);
        stats.put("tauxReussiteEscape", taux[1]);
        stats.put("iaDisponible", generateurIA.disponible());
        return Response.ok(stats).build();
    }

    /** Taux de réussite [solo, collectif] depuis une date (0-100, -1 si pas de données). */
    private double[] tauxParFamille(LocalDateTime debut) {
        double solo = -1, collectif = -1;
        long totSolo = 0, okSolo = 0, totCol = 0, okCol = 0;
        for (Object[] row : attemptDAO.statsGroupByTypeDepuis(debut)) {
            Challenge.ChallengeType type = (Challenge.ChallengeType) row[0];
            long total = ((Number) row[1]).longValue();
            long ok = ((Number) row[2]).longValue();
            if (type == Challenge.ChallengeType.TRAITOR || type == Challenge.ChallengeType.ESCAPE_ROOM) {
                totCol += total; okCol += ok;
            } else {
                totSolo += total; okSolo += ok;
            }
        }
        if (totSolo > 0) solo = okSolo * 100.0 / totSolo;
        if (totCol > 0) collectif = okCol * 100.0 / totCol;
        return new double[]{solo, collectif};
    }

    // ==================================================================
    // Utilisateurs
    // ==================================================================

    /** GET /api/admin/users — tous les comptes. */
    @GET
    @Path("/users")
    public Response getUsers() {
        return Response.ok(userDAO.findAll()).build();
    }

    /** PUT /api/admin/users/{id}/xp — fixe l'XP totale. */
    @PUT
    @Path("/users/{id}/xp")
    @Transactional
    public Response setXp(@PathParam("id") Long id, Map<String, Object> body) {
        if (!(body.get("xp") instanceof Number)) {
            return erreur(Response.Status.BAD_REQUEST, "xp_requis");
        }
        int xp = ((Number) body.get("xp")).intValue();
        if (xp < 0) {
            return erreur(Response.Status.BAD_REQUEST, "xp_invalide");
        }
        return userDAO.findById(id).map(u -> {
            u.setTotalXp(xp);
            userDAO.update(u);
            return Response.ok(Map.of("id", u.getId(), "totalXp", u.getTotalXp())).build();
        }).orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    /** PUT /api/admin/users/{id}/level — fixe le niveau. */
    @PUT
    @Path("/users/{id}/level")
    @Transactional
    public Response setLevel(@PathParam("id") Long id, Map<String, Object> body) {
        if (!(body.get("level") instanceof Number)) {
            return erreur(Response.Status.BAD_REQUEST, "level_requis");
        }
        int level = ((Number) body.get("level")).intValue();
        if (level < 1) {
            return erreur(Response.Status.BAD_REQUEST, "level_invalide");
        }
        return userDAO.findById(id).map(u -> {
            u.setLevel(level);
            userDAO.update(u);
            return Response.ok(Map.of("id", u.getId(), "level", u.getLevel())).build();
        }).orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    /** PUT /api/admin/users/{id}/role — promeut/rétrograde (dernier admin protégé). */
    @PUT
    @Path("/users/{id}/role")
    @Transactional
    public Response setRole(@PathParam("id") Long id, Map<String, Object> body) {
        String roleStr = String.valueOf(body.get("role"));
        User.UserRole role;
        try {
            role = User.UserRole.valueOf(roleStr);
        } catch (IllegalArgumentException e) {
            return erreur(Response.Status.BAD_REQUEST, "role_invalide");
        }
        return userDAO.findById(id).map(u -> {
            // Sécurité : on ne peut pas rétrograder le dernier compte ADMIN
            if (u.getRole() == User.UserRole.ADMIN && role != User.UserRole.ADMIN
                    && compterAdmins() <= 1) {
                return erreur(Response.Status.CONFLICT, "dernier_admin");
            }
            u.setRole(role);
            userDAO.update(u);
            return Response.ok(Map.of("id", u.getId(), "role", role.name())).build();
        }).orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    /**
     * DELETE /api/admin/users/{id} — désactivation du compte (soft delete).
     * L'historique de jeu (8 tables liées) est préservé ; l'utilisateur
     * ne peut plus se connecter (filtre actif dans AuthService).
     */
    @DELETE
    @Path("/users/{id}")
    @Transactional
    public Response deleteUser(@PathParam("id") Long id) {
        return userDAO.findById(id).map(u -> {
            if (u.getRole() == User.UserRole.ADMIN && compterAdmins() <= 1) {
                return erreur(Response.Status.CONFLICT, "dernier_admin");
            }
            u.setActive(false);
            userDAO.update(u);
            return Response.noContent().build();
        }).orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    private long compterAdmins() {
        // COUNT SQL : pas de chargement de toutes les entités User en mémoire
        return userDAO.countAdminsActifs();
    }

    // ==================================================================
    // Questions — catalogue et génération IA
    // ==================================================================

    /** GET /api/admin/questions?category=&active= — liste filtrée. */
    @GET
    @Path("/questions")
    public Response getQuestions(@QueryParam("category") String category,
                                 @QueryParam("active") String active) {
        Question.QuestionCategory cat = null;
        if (category != null && !category.isBlank()) {
            try { cat = Question.QuestionCategory.valueOf(category); }
            catch (IllegalArgumentException e) { return erreur(Response.Status.BAD_REQUEST, "category_invalide"); }
        }
        Boolean act = null;
        if (active != null && !active.isBlank()) {
            act = Boolean.parseBoolean(active);
        }
        return Response.ok(questionDAO.findByFilters(cat, act)).build();
    }

    /**
     * POST /api/admin/questions/generate-ia — génération IA persistée.
     * Corps : {challengeId*, count? (défaut 5, max 20), category?}
     */
    @POST
    @Path("/questions/generate-ia")
    @Transactional
    public Response generateQuestions(Map<String, Object> body) {
        if (!generateurIA.disponible()) {
            return erreur(Response.Status.SERVICE_UNAVAILABLE, "ia_indisponible");
        }
        Long challengeId = body.get("challengeId") instanceof Number n ? n.longValue() : null;
        if (challengeId == null) {
            return erreur(Response.Status.BAD_REQUEST, "challengeId requis");
        }
        Challenge challenge = challengeDAO.findById(challengeId).orElse(null);
        if (challenge == null) {
            return erreur(Response.Status.BAD_REQUEST, "challenge introuvable");
        }
        int count = body.get("count") instanceof Number n ? n.intValue() : 5;
        count = Math.max(1, Math.min(20, count));

        Question.QuestionCategory cat = null;
        if (body.get("category") instanceof String s && !s.isBlank()) {
            try { cat = Question.QuestionCategory.valueOf(s); }
            catch (IllegalArgumentException e) { return erreur(Response.Status.BAD_REQUEST, "category_invalide"); }
        }

        // L'IA retourne des questions transientes (id synthétique négatif)
        // → on les rattache au défi et on les persiste avec id null.
        List<Question> generees = cat != null
                ? generateurIA.generer(cat, count, List.of())
                : generateurIA.generer(Question.QuestionCategory.SCIENCES, count, List.of());
        if (generees.isEmpty()) {
            return erreur(Response.Status.SERVICE_UNAVAILABLE, "ia_aucun_resultat");
        }
        for (Question q : generees) {
            q.setId(null);
            q.setChallenge(challenge);
            // Contenu IA non relu : inactif jusqu'à validation admin
            // (cohérent avec la génération à la volée — audit M6).
            q.setActive(false);
            questionDAO.create(q);
        }
        return Response.status(Response.Status.CREATED).entity(Map.of("created", generees.size())).build();
    }

    /** DELETE /api/admin/questions/{id} — soft delete (active=false). */
    @DELETE
    @Path("/questions/{id}")
    @Transactional
    public Response deleteQuestion(@PathParam("id") Long id) {
        questionDAO.setActive(id, false);
        return Response.noContent().build();
    }

    /** PUT /api/admin/questions/{id}/active — active/désactive une question. */
    @PUT
    @Path("/questions/{id}/active")
    @Transactional
    public Response setQuestionActive(@PathParam("id") Long id, Map<String, Object> body) {
        if (!(body.get("active") instanceof Boolean active)) {
            return erreur(Response.Status.BAD_REQUEST, "active_requis");
        }
        questionDAO.setActive(id, active);
        return Response.ok(Map.of("id", id, "active", active)).build();
    }

    // ==================================================================
    // Énigmes Escape Room — catalogue et génération IA
    // ==================================================================

    /** GET /api/admin/enigmes?active= — catalogue des énigmes (filtré en base). */
    @GET
    @Path("/enigmes")
    public Response getEnigmes(@QueryParam("active") String active) {
        Boolean act = active != null && !active.isBlank() ? Boolean.parseBoolean(active) : null;
        List<Enigme> enigmes = act != null
                ? enigmeDAO.findByActive(act)
                : enigmeDAO.findAll();
        return Response.ok(enigmes).build();
    }

    /**
     * POST /api/admin/enigmes/generate-ia — génération IA persistée.
     * Corps : {count?} (défaut 3, max 10)
     */
    @POST
    @Path("/enigmes/generate-ia")
    @Transactional
    public Response generateEnigmes(Map<String, Object> body) {
        if (!generateurIA.disponible()) {
            return erreur(Response.Status.SERVICE_UNAVAILABLE, "ia_indisponible");
        }
        int count = body.get("count") instanceof Number n ? n.intValue() : 3;
        count = Math.max(1, Math.min(10, count));
        List<Enigme> generees = generateurIA.genererEnigmesEscape(count, List.of());
        if (generees.isEmpty()) {
            return erreur(Response.Status.SERVICE_UNAVAILABLE, "ia_aucun_resultat");
        }
        for (Enigme e : generees) {
            // Contenu IA non relu : inactif jusqu'à validation admin.
            e.setActive(false);
            enigmeDAO.create(e);
        }
        return Response.status(Response.Status.CREATED).entity(Map.of("created", generees.size())).build();
    }

    /** DELETE /api/admin/enigmes/{id} — soft delete (active=false). */
    @DELETE
    @Path("/enigmes/{id}")
    @Transactional
    public Response deleteEnigme(@PathParam("id") Long id) {
        enigmeDAO.setActive(id, false);
        return Response.noContent().build();
    }

    /** PUT /api/admin/enigmes/{id}/active — active/désactive une énigme. */
    @PUT
    @Path("/enigmes/{id}/active")
    @Transactional
    public Response setEnigmeActive(@PathParam("id") Long id, Map<String, Object> body) {
        if (!(body.get("active") instanceof Boolean active)) {
            return erreur(Response.Status.BAD_REQUEST, "active_requis");
        }
        enigmeDAO.setActive(id, active);
        return Response.ok(Map.of("id", id, "active", active)).build();
    }

    // ==================================================================
    // Règles de jeu — paramètres modifiables par l'admin
    // ==================================================================

    /** GET /api/admin/regles — toutes les clés {cle: valeur}. */
    @GET
    @Path("/regles")
    public Response getRegles() {
        Map<String, Object> regles = new HashMap<>();
        for (ParametreJeu p : parametreDAO.findAll()) {
            regles.put(p.getCle(), p.getValeur());
        }
        return Response.ok(regles).build();
    }

    /** PUT /api/admin/regles — corps {cle: nombre} ; seules les clés existantes. */
    @PUT
    @Path("/regles")
    @Transactional
    public Response putRegles(Map<String, Object> body) {
        for (Map.Entry<String, Object> e : body.entrySet()) {
            if (!(e.getValue() instanceof Number n)) continue;
            // Pas de création de clés arbitraires : seules les règles connues
            // (lignes parametres_jeu existantes) peuvent être modifiées.
            if (!parametreDAO.existe(e.getKey())) {
                return erreur(Response.Status.BAD_REQUEST, "cle_inconnue:" + e.getKey());
            }
            long valeur = n.longValue();
            // Bornes par clé (règles de jeu) ; les autres clés existantes
            // (ex. marqueurs alerte_*) acceptent toute valeur non négative.
            long[] bornes = BORNES_REGLES.get(e.getKey());
            if (bornes != null) {
                if (valeur < bornes[0] || valeur > bornes[1]) {
                    return erreur(Response.Status.BAD_REQUEST,
                            "valeur_hors_limites:" + e.getKey());
                }
            } else if (valeur < 0) {
                return erreur(Response.Status.BAD_REQUEST,
                        "valeur_invalide:" + e.getKey());
            }
            parametreDAO.definir(e.getKey(), valeur);
        }
        return Response.ok(Map.of("message", "Regles mises a jour")).build();
    }

    // ==================================================================
    // Statut IA
    // ==================================================================

    /** GET /api/admin/ia/statut — {disponible: true/false}. */
    @GET
    @Path("/ia/statut")
    public Response iaStatut() {
        return Response.ok(Map.of("disponible", generateurIA.disponible())).build();
    }

    /**
     * POST /api/admin/maintenance — déclenche manuellement le cycle de
     * maintenance (nettoyage rooms + alimentation IA du catalogue).
     * Normalement planifié toutes les 6 h ; utile pour la démo.
     */
    @POST
    @Path("/maintenance")
    public Response maintenance() {
        planificateur.maintenanceAutomatique();
        return Response.ok(Map.of("message", "Maintenance lancee")).build();
    }

    // ==================================================================
    // Notifications admin (annonces)
    // ==================================================================

    /**
     * POST /api/admin/notifications — envoie une notification ADMIN_MESSAGE.
     * Corps : {title (requis), message, actionUrl?, userId?}
     * Sans userId → broadcast à tous les utilisateurs actifs.
     * Persistée en base + poussée en temps réel via /ws/notifications/{userId}.
     */
    @POST
    @Path("/notifications")
    @Transactional
    public Response envoyerNotification(Map<String, Object> body) {
        String titre = body != null && body.get("title") != null
                ? body.get("title").toString().trim() : "";
        if (titre.isEmpty() || titre.length() > 200) {
            return erreur(Response.Status.BAD_REQUEST, "title requis (max 200)");
        }
        String message = body.get("message") != null ? body.get("message").toString() : null;
        String actionUrl = body.get("actionUrl") != null ? body.get("actionUrl").toString() : null;

        Object userIdObj = body.get("userId");
        List<User> cibles;
        if (userIdObj != null) {
            Long userId = Long.valueOf(userIdObj.toString());
            cibles = userDAO.findById(userId).map(List::of).orElse(List.of());
            if (cibles.isEmpty()) {
                return erreur(Response.Status.NOT_FOUND, "utilisateur introuvable");
            }
        } else {
            // Broadcast : uniquement les comptes actifs
            cibles = userDAO.findAll().stream()
                    .filter(u -> Boolean.TRUE.equals(u.getActive()))
                    .toList();
        }

        for (User u : cibles) {
            notificationService.notifyAdminMessage(u, titre, message, actionUrl);
        }
        return Response.ok(Map.of("envoyees", cibles.size())).build();
    }

    // ==================================================================
    // Feedbacks (existant)
    // ==================================================================

    @GET
    @Path("/feedbacks")
    public Response getAllFeedbacks() {
        List<Feedback> feedbacks = feedbackService.findAll();
        return Response.ok(feedbacks).build();
    }

    @GET
    @Path("/feedbacks/{id}")
    public Response getFeedback(@PathParam("id") Long id) {
        Feedback feedback = feedbackService.findById(id);
        if (feedback == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        return Response.ok(feedback).build();
    }

    @DELETE
    @Path("/feedbacks/{id}")
    @Transactional
    public Response deleteFeedback(@PathParam("id") Long id) {
        if (feedbackService.findById(id) == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        feedbackService.delete(id);
        return Response.ok().build();
    }

    private Response erreur(Response.Status statut, String message) {
        return Response.status(statut).entity(Map.of("error", message)).build();
    }
}
