package com.mysterycity.rest;

import com.mysterycity.dao.*;
import com.mysterycity.dto.FeedbackDTO;
import com.mysterycity.dto.UserDTO;
import com.mysterycity.entity.*;
import com.mysterycity.service.FeedbackService;
import com.mysterycity.service.GenerateurQuestionsIA;
import com.mysterycity.service.PlanificateurSalles;
import com.mysterycity.service.UserService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Path("/admin")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AdminResource {

    private static final Map<String, long[]> BORNES_REGLES = Map.ofEntries(
            Map.entry("duree_instructions", new long[]{5, 300}),
            Map.entry("duree_role_reveal", new long[]{3, 120}),
            Map.entry("duree_investigation", new long[]{10, 600}),
            Map.entry("duree_debat", new long[]{30, 600}),
            Map.entry("duree_vote", new long[]{10, 300}),
            Map.entry("duree_resultat", new long[]{3, 120}),
            Map.entry("delai_invites_secondes", new long[]{5, 300}),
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
    @Inject private DeblocageDAO deblocageDAO;
    @Inject private BlocageDAO blocageDAO;
    @Inject private com.mysterycity.service.ReglesJeuService reglesJeuService;
    @Inject private CityResource cityResource;
    @Inject private UserService userService;
    @Inject private com.mysterycity.bean.UtilisateurSession utilisateurSession;

    // Tableau de bord

    @GET
    @Path("/stats")
    public Response getStats() {
        LocalDateTime debutJour = LocalDateTime.now().toLocalDate().atStartOfDay();
        long partiesAujourdhui = gameSessionDAO.countCreatedSince(debutJour);
        long tentativesAujourdhui = attemptDAO.countCreatedSince(debutJour);
        long reussiesAujourdhui = attemptDAO.countPassedSince(debutJour);

        // Taux de réussite par famille
        double[] taux = tauxParFamille(debutJour);

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUsers", userDAO.countActifs());
        stats.put("totalQuestions", questionDAO.count());
        stats.put("questionsActives", questionDAO.countActives());
        stats.put("questionsInactives", questionDAO.countInactives());
        stats.put("questionsGenereesIA", questionDAO.countEnAttenteModeration());
        stats.put("totalEnigmes", enigmeDAO.count());
        stats.put("totalObjetsCache", objetCacheItemDAO.count());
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

    // Statistiques des jeux
    @GET
    @Path("/stats/games")
    public Response getStatsJeux() {
        Map<String, Map<String, Object>> parType = new HashMap<>();
        for (GameSession.GameType t : GameSession.GameType.values()) {
            Map<String, Object> m = new HashMap<>();
            m.put("type", t.name());
            m.put("parties", 0L);
            m.put("partiesTerminees", 0L);
            m.put("joueursUniques", 0L);
            m.put("tentatives", 0L);
            m.put("reussites", 0L);
            m.put("tauxReussite", -1.0);
            m.put("roundsTotal", 0L);
            m.put("roundsJoues", 0L);
            m.put("victoiresInnocents", 0L);
            m.put("victoiresTraitors", 0L);
            m.put("victoiresEscape", 0L);
            m.put("echecsEscape", 0L);
            parType.put(t.name(), m);
        }
        // Arène: stats via tentatives
        Map<String, Object> arene = new HashMap<>();
        arene.put("type", "ARENE");
        arene.put("parties", 0L);
        arene.put("partiesTerminees", 0L);
        arene.put("joueursUniques", 0L);
        arene.put("tentatives", 0L);
        arene.put("reussites", 0L);
        arene.put("tauxReussite", -1.0);
        arene.put("roundsTotal", 0L);
        arene.put("roundsJoues", 0L);
        arene.put("victoiresInnocents", 0L);
        arene.put("victoiresTraitors", 0L);
        arene.put("victoiresEscape", 0L);
        arene.put("echecsEscape", 0L);
        parType.put("ARENE", arene);

        for (Object[] row : gameSessionDAO.statsParType()) {
            Map<String, Object> m = parType.get(((GameSession.GameType) row[0]).name());
            if (m != null) {
                m.put("parties", ((Number) row[1]).longValue());
                m.put("partiesTerminees", ((Number) row[2]).longValue());
            }
        }
        for (Object[] row : gameSessionDAO.joueursUniquesParType()) {
            Map<String, Object> m = parType.get(((GameSession.GameType) row[0]).name());
            if (m != null) m.put("joueursUniques", ((Number) row[1]).longValue());
        }
        java.time.LocalDateTime debut = java.time.LocalDateTime.of(1970, 1, 1, 0, 0);
        for (Object[] row : attemptDAO.statsGroupByTypeDepuis(debut)) {
            String type = row[0].toString();
            Map<String, Object> m = parType.get(type);
            if (m == null) continue;
            long total = ((Number) row[1]).longValue();
            long ok = ((Number) row[2]).longValue();
            m.put("tentatives", total);
            m.put("reussites", ok);
            m.put("tauxReussite", total > 0 ? ok * 100.0 / total : -1.0);
        }
        // Stats collectives
        for (GameSession gs : gameSessionDAO.findAll()) {
            String t = gs.getGameType().name();
            Map<String, Object> m = parType.get(t);
            if (m == null) continue;
            m.put("roundsTotal", (Long) m.get("roundsTotal") + (gs.getTotalRounds() != null ? gs.getTotalRounds() : 0));
            m.put("roundsJoues", (Long) m.get("roundsJoues") + (gs.getCurrentRound() != null ? gs.getCurrentRound() : 0));
            if ("TRAITOR".equals(t)) {
                if ("INNOCENTS".equals(gs.getWinnerSide())) m.put("victoiresInnocents", (Long) m.get("victoiresInnocents") + 1);
                if ("TRAITORS".equals(gs.getWinnerSide())) m.put("victoiresTraitors", (Long) m.get("victoiresTraitors") + 1);
            } else if ("ESCAPE_ROOM".equals(t)) {
                if ("ESCAPED".equals(gs.getGameResult())) m.put("victoiresEscape", (Long) m.get("victoiresEscape") + 1);
                if ("FAILED".equals(gs.getGameResult())) m.put("echecsEscape", (Long) m.get("echecsEscape") + 1);
            }
        }
        List<Map<String, Object>> result = new java.util.ArrayList<>(parType.values());
        result.sort((a, b) -> Long.compare(
                ((Number) b.get("parties")).longValue() + ((Number) b.get("tentatives")).longValue(),
                ((Number) a.get("parties")).longValue() + ((Number) a.get("tentatives")).longValue()));
        return Response.ok(result).build();
    }

    // Taux par famille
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
        long escapeTotal = 0, escapeOk = 0;
        for (GameSession gs : gameSessionDAO.findAll()) {
            if (gs.getGameType() != GameSession.GameType.ESCAPE_ROOM) continue;
            if (gs.getCreatedAt() == null || gs.getCreatedAt().isBefore(debut)) continue;
            escapeTotal++;
            if ("ESCAPED".equals(gs.getGameResult())) escapeOk++;
        }
        totCol += escapeTotal;
        okCol += escapeOk;
        if (totSolo > 0) solo = okSolo * 100.0 / totSolo;
        if (totCol > 0) collectif = okCol * 100.0 / totCol;
        return new double[]{solo, collectif};
    }

    // Utilisateurs

    @GET
    @Path("/users")
    public Response getUsers() {
        return Response.ok(userDAO.findAllActifs().stream().map(UserDTO::from).toList()).build();
    }

    // Définit l'XP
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

    // Définit le niveau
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

    // Définit le rôle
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
            // Garde dernier admin
            if (u.getRole() == User.UserRole.ADMIN && role != User.UserRole.ADMIN
                    && compterAdmins() <= 1) {
                return erreur(Response.Status.CONFLICT, "dernier_admin");
            }
            u.setRole(role);
            userDAO.update(u);
            return Response.ok(Map.of("id", u.getId(), "role", role.name())).build();
        }).orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    // Supprime utilisateur
    @DELETE
    @Path("/users/{id}")
    @Transactional
    public Response deleteUser(@PathParam("id") Long id) {
        return userDAO.findById(id).map(u -> {
            if (u.getRole() == User.UserRole.ADMIN && compterAdmins() <= 1) {
                return erreur(Response.Status.CONFLICT, "dernier_admin");
            }
            userService.supprimerDefinitivement(id);
            return Response.noContent().build();
        }).orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    // Compte les admins
    private long compterAdmins() {
        // COUNT SQL direct
        return userDAO.countAdminsActifs();
    }

    // Suppression en masse
    @POST
    @Path("/users/bulk-delete")
    @Transactional
    public Response bulkDeleteUsers(Map<String, Object> body) {
        Object brut = body != null ? body.get("ids") : null;
        if (!(brut instanceof List<?> liste) || liste.isEmpty()) {
            return erreur(Response.Status.BAD_REQUEST, "ids_requis");
        }
        int supprimes = 0;
        int ignores = 0;
        for (Object o : liste) {
            long id;
            try {
                id = Long.parseLong(o.toString());
            } catch (NumberFormatException e) {
                ignores++;
                continue;
            }
            Optional<User> opt = userDAO.findById(id);
            if (opt.isEmpty()) { ignores++; continue; }
            User u = opt.get();
            if (u.getRole() == User.UserRole.ADMIN && compterAdmins() <= 1) {
                ignores++;
                continue;
            }
            userService.supprimerDefinitivement(id);
            supprimes++;
        }
        return Response.ok(Map.of("supprimes", supprimes, "ignores", ignores)).build();
    }

    // Déblocage manuel des jeux (tests / démonstrations)

    @GET
    @Path("/users/{id}/games")
    public Response getUserGames(@PathParam("id") Long id) {
        return userDAO.findById(id)
                .map(u -> Response.ok(Map.of("games", cityResource.etatParJeu(id))).build())
                .orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    private static final List<String> JEUX_DEBLOQUABLES = List.of(
            "BIBLIOTHEQUE", "FORET", "LABORATOIRE", "ARENE", "TRAITOR", "ESCAPE_ROOM");

    // Déblocages utilisateur
    @GET
    @Path("/users/{id}/unlocks")
    public Response getUnlocks(@PathParam("id") Long id) {
        return userDAO.findById(id)
                .map(u -> Response.ok(Map.of("games", deblocageDAO.jeuxDebloques(id))).build())
                .orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    // Débloque un jeu
    @POST
    @Path("/users/{id}/unlock")
    @Transactional
    public Response unlockGame(@PathParam("id") Long id, Map<String, Object> body) {
        return userDAO.findById(id).map(u -> {
            String game = body != null && body.get("game") != null
                    ? body.get("game").toString().trim().toUpperCase() : "";
            List<String> cibles = "ALL".equals(game) ? JEUX_DEBLOQUABLES
                    : JEUX_DEBLOQUABLES.contains(game) ? List.of(game) : null;
            if (cibles == null) {
                return erreur(Response.Status.BAD_REQUEST, "game_invalide");
            }
            // Débloquer et bloquer sont mutuellement exclusifs.
            cibles.forEach(g -> {
                deblocageDAO.debloquer(id, u, g);
                blocageDAO.debloquer(id, g);
            });
            return Response.ok(Map.of("games", deblocageDAO.jeuxDebloques(id))).build();
        }).orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    // Blocages utilisateur
    @GET
    @Path("/users/{id}/blocks")
    public Response getBlocks(@PathParam("id") Long id) {
        return userDAO.findById(id)
                .map(u -> Response.ok(Map.of("games", blocageDAO.jeuxBloques(id))).build())
                .orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    // Bloque un jeu
    @POST
    @Path("/users/{id}/block")
    @Transactional
    public Response blockGame(@PathParam("id") Long id, Map<String, Object> body) {
        return userDAO.findById(id).map(u -> {
            String game = body != null && body.get("game") != null
                    ? body.get("game").toString().trim().toUpperCase() : "";
            List<String> cibles = "ALL".equals(game) ? JEUX_DEBLOQUABLES
                    : JEUX_DEBLOQUABLES.contains(game) ? List.of(game) : null;
            if (cibles == null) {
                return erreur(Response.Status.BAD_REQUEST, "game_invalide");
            }
            cibles.forEach(g -> {
                blocageDAO.bloquer(id, u, g);
                deblocageDAO.reverrouiller(id, g);
            });
            return Response.ok(Map.of("games", blocageDAO.jeuxBloques(id))).build();
        }).orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    // Débloque un jeu
    @DELETE
    @Path("/users/{id}/block/{game}")
    @Transactional
    public Response unblockGame(@PathParam("id") Long id, @PathParam("game") String game) {
        return userDAO.findById(id).map(u -> {
            String g = game.trim().toUpperCase();
            if ("ALL".equals(g)) {
                JEUX_DEBLOQUABLES.forEach(x -> blocageDAO.debloquer(id, x));
            } else if (JEUX_DEBLOQUABLES.contains(g)) {
                blocageDAO.debloquer(id, g);
            } else {
                return erreur(Response.Status.BAD_REQUEST, "game_invalide");
            }
            return Response.ok(Map.of("games", blocageDAO.jeuxBloques(id))).build();
        }).orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    // Verrouille un jeu
    @DELETE
    @Path("/users/{id}/unlock/{game}")
    @Transactional
    public Response lockGame(@PathParam("id") Long id, @PathParam("game") String game) {
        return userDAO.findById(id).map(u -> {
            String g = game.trim().toUpperCase();
            if ("ALL".equals(g)) {
                JEUX_DEBLOQUABLES.forEach(x -> deblocageDAO.reverrouiller(id, x));
            } else if (JEUX_DEBLOQUABLES.contains(g)) {
                deblocageDAO.reverrouiller(id, g);
            } else {
                return erreur(Response.Status.BAD_REQUEST, "game_invalide");
            }
            return Response.ok(Map.of("games", deblocageDAO.jeuxDebloques(id))).build();
        }).orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    // Questions — catalogue et génération IA

    @GET
    @Path("/questions")
    public Response getQuestions(@QueryParam("category") String category,
                                 @QueryParam("active") String active,
                                 @QueryParam("attente") String attente) {
        Question.QuestionCategory cat = null;
        if (category != null && !category.isBlank()) {
            try { cat = Question.QuestionCategory.valueOf(category); }
            catch (IllegalArgumentException e) { return erreur(Response.Status.BAD_REQUEST, "category_invalide"); }
        }
        Boolean act = null;
        if (active != null && !active.isBlank()) {
            act = Boolean.parseBoolean(active);
        }
        return Response.ok(questionDAO.findByFilters(cat, act,
                "true".equalsIgnoreCase(attente) ? Boolean.TRUE : null)).build();
    }

    // Questions de réserve
    @GET
    @Path("/questions/reserve")
    public Response getReserveQuestions(@QueryParam("challengeId") Long challengeId,
                                        @QueryParam("category") String category) {
        if (challengeId == null) {
            return erreur(Response.Status.BAD_REQUEST, "challengeId requis");
        }
        Question.QuestionCategory cat = null;
        if (category != null && !category.isBlank()) {
            try { cat = Question.QuestionCategory.valueOf(category); }
            catch (IllegalArgumentException e) { return erreur(Response.Status.BAD_REQUEST, "category_invalide"); }
        }
        return Response.ok(Map.of(
                "stock", questionDAO.compterReserve(challengeId, cat))).build();
    }

    // Génère des questions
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
        if (challenge.getType() != Challenge.ChallengeType.QUIZ) {
            return erreur(Response.Status.BAD_REQUEST, "type_defi_non_supporte");
        }
        int count = body.get("count") instanceof Number n ? n.intValue() : 5;
        count = Math.max(1, Math.min(5, count));
        int cible = body.get("cible") instanceof Number n ? n.intValue() : 10;
        cible = Math.max(1, Math.min(30, cible));

        Question.QuestionCategory cat = null;
        if (body.get("category") instanceof String s && !s.isBlank()) {
            try { cat = Question.QuestionCategory.valueOf(s); }
            catch (IllegalArgumentException e) { return erreur(Response.Status.BAD_REQUEST, "category_invalide"); }
        }

        // Complète la réserve
        long stock = questionDAO.compterReserve(challengeId, cat);
        int manque = (int) Math.max(0, cible - stock);
        if (manque == 0) {
            return Response.ok(Map.of(
                    "created", 0, "stock", stock, "cible", cible,
                    "message", "reserve_suffisante")).build();
        }
        count = Math.min(count, manque);

        List<Question> generees = cat != null
                ? generateurIA.generer(cat, count, List.of())
                : generateurIA.generer(Question.QuestionCategory.SCIENCES, count, List.of());
        if (generees.isEmpty()) {
            return erreur(Response.Status.SERVICE_UNAVAILABLE, "ia_aucun_resultat");
        }
        for (Question q : generees) {
            q.setId(null);
            q.setChallenge(challenge);
            q.setActive(false);
            q.setOrigine(Question.Origine.GENEREE_IA);
            questionDAO.create(q);
        }
        int purgees = questionDAO.purgerAnciennesInactives(challengeId,
                cat != null ? cat : Question.QuestionCategory.SCIENCES, 5);
        return Response.status(Response.Status.CREATED)
                .entity(Map.of("created", generees.size(), "purgees", purgees,
                        "stock", stock + generees.size(), "cible", cible))
                .build();
    }

    // Supprime question
    @DELETE
    @Path("/questions/{id}")
    @Transactional
    public Response deleteQuestion(@PathParam("id") Long id) {
        Optional<Question> opt = questionDAO.findById(id);
        if (opt.isEmpty()) return Response.status(Response.Status.NOT_FOUND).build();
        if (!questionDAO.estReferencee(id)) {
            questionDAO.delete(id);
        } else {
            questionDAO.setActive(id, false);
        }
        return Response.noContent().build();
    }

    // Purge questions inactives
    @POST
    @Path("/questions/purge-inactive")
    @Transactional
    public Response purgeInactiveQuestions() {
        return Response.ok(Map.of("supprimees", questionDAO.purgerInactivesNonReferencees())).build();
    }

    // Active/désactive question
    @PUT
    @Path("/questions/{id}/active")
    @Transactional
    public Response setQuestionActive(@PathParam("id") Long id, Map<String, Object> body) {
        if (!(body.get("active") instanceof Boolean active)) {
            return erreur(Response.Status.BAD_REQUEST, "active_requis");
        }
        questionDAO.setActive(id, active);
        if (active) annoncerNouveauContenu("Nouveau défi disponible",
                "Du nouveau contenu a été ajouté aux jeux. Va le découvrir !");
        return Response.ok(Map.of("id", id, "active", active)).build();
    }

    // Énigmes Escape Room — catalogue et génération IA

    @GET
    @Path("/enigmes")
    public Response getEnigmes(@QueryParam("active") String active) {
        // Pending = modération IA
        if ("pending".equals(active)) {
            List<Enigme> enigmes = enigmeDAO.findByActive(false);
            // Limiter aux 5 dernières (comme pour les questions)
            if (enigmes.size() > 5) {
                enigmes = enigmes.subList(0, 5);
            }
            return Response.ok(enigmes).build();
        }
        Boolean act = active != null && !active.isBlank() ? Boolean.parseBoolean(active) : null;
        List<Enigme> enigmes = act != null
                ? enigmeDAO.findByActive(act)
                : enigmeDAO.findAll();
        return Response.ok(enigmes).build();
    }

    // Génère des énigmes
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
            // Inactif jusqu'à validation
            e.setActive(false);
            enigmeDAO.create(e);
        }
        return Response.status(Response.Status.CREATED).entity(Map.of("created", generees.size())).build();
    }

    // Supprime énigme
    @DELETE
    @Path("/enigmes/{id}")
    @Transactional
    public Response deleteEnigme(@PathParam("id") Long id) {
        Enigme e = enigmeDAO.findById(id).orElse(null);
        if (e == null) {
            return erreur(Response.Status.NOT_FOUND, "enigme_inconnue");
        }
        enigmeDAO.delete(e);
        return Response.noContent().build();
    }

    // Active/désactive énigme
    @PUT
    @Path("/enigmes/{id}/active")
    @Transactional
    public Response setEnigmeActive(@PathParam("id") Long id, Map<String, Object> body) {
        if (!(body.get("active") instanceof Boolean active)) {
            return erreur(Response.Status.BAD_REQUEST, "active_requis");
        }
        enigmeDAO.setActive(id, active);
        if (active) annoncerNouveauContenu("Nouveau défi disponible",
                "Une énigme a été ajoutée. Va la relever dans le jeu !");
        return Response.ok(Map.of("id", id, "active", active)).build();
    }

    // Objets cachés (catalogue)

    @Inject
    private ObjetCacheItemDAO objetCacheItemDAO;

    // Objets de la cache
    @GET
    @Path("/objets-cache")
    public Response getObjetsCache() {
        return Response.ok(objetCacheItemDAO.findAll()).build();
    }

    // Crée objet cache
    @POST
    @Path("/objets-cache")
    @Transactional
    public Response createObjetCache(Map<String, Object> body) {
        String emoji = body.get("emoji") instanceof String s ? s.trim() : "";
        String nom = body.get("nom") instanceof String s ? s.trim() : "";
        if (emoji.isEmpty() || nom.isEmpty()) {
            return erreur(Response.Status.BAD_REQUEST, "emoji_et_nom_requis");
        }
        ObjetCacheItem item = objetCacheItemDAO.create(new ObjetCacheItem(emoji, nom));
        return Response.status(Response.Status.CREATED).entity(item).build();
    }

    // Modifie objet cache
    @PUT
    @Path("/objets-cache/{id}")
    @Transactional
    public Response updateObjetCache(@PathParam("id") Long id, Map<String, Object> body) {
        ObjetCacheItem item = objetCacheItemDAO.findById(id).orElse(null);
        if (item == null) return Response.status(Response.Status.NOT_FOUND).build();
        if (body.get("emoji") instanceof String s && !s.isBlank()) item.setEmoji(s.trim());
        if (body.get("nom") instanceof String s && !s.isBlank()) item.setNom(s.trim());
        objetCacheItemDAO.update(item);
        return Response.ok(item).build();
    }

    // Supprime objet cache
    @DELETE
    @Path("/objets-cache/{id}")
    @Transactional
    public Response deleteObjetCache(@PathParam("id") Long id) {
        objetCacheItemDAO.delete(id);
        return Response.noContent().build();
    }

    // Annonce nouveau contenu
    private void annoncerNouveauContenu(String titre, String message) {
        for (User u : userDAO.findAll()) {
            if (u.getRole() == User.UserRole.USER) {
                notificationService.notifySystem(u, titre, message, "/home");
            }
        }
    }

    // Règles de jeu

    @GET
    @Path("/regles")
    public Response getRegles() {
        Map<String, Object> regles = new HashMap<>(
                reglesJeuService.toutesLesRegles());
        for (ParametreJeu p : parametreDAO.findAll()) {
            regles.putIfAbsent(p.getCle(), p.getValeur());
        }
        return Response.ok(regles).build();
    }

    // Règles des défis
    @GET
    @Path("/challenges")
    public Response getChallengesRegles() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Challenge c : challengeDAO.findAll()) {
            Map<String, Object> m = new HashMap<>();
            m.put("id", c.getId());
            m.put("title", c.getTitle());
            m.put("type", c.getType() != null ? c.getType().name() : null);
            m.put("location", c.getLocation() != null ? c.getLocation().name() : null);
            m.put("timeLimit", c.getTimeLimit());
            m.put("passingScore", c.getPassingScore());
            m.put("xpReward", c.getXpReward());
            m.put("active", c.getActive());
            m.put("sortOrder", c.getSortOrder());
            out.add(m);
        }
        return Response.ok(out).build();
    }

    // Modifie règles défi
    @PUT
    @Path("/challenges/{id}")
    @Transactional
    public Response putChallengeRegles(@PathParam("id") Long id, Map<String, Object> body) {
        return challengeDAO.findById(id).map(c -> {
            if (body.get("timeLimit") instanceof Number n) {
                c.setTimeLimit(n.intValue());
            }
            if (body.get("passingScore") instanceof Number n) {
                c.setPassingScore(n.intValue());
            }
            if (body.get("xpReward") instanceof Number n) {
                c.setXpReward(n.intValue());
            }
            if (body.get("active") instanceof Boolean b) {
                c.setActive(b);
            }
            return Response.ok(Map.of(
                    "id", c.getId(),
                    "timeLimit", c.getTimeLimit() != null ? c.getTimeLimit() : 0,
                    "passingScore", c.getPassingScore() != null ? c.getPassingScore() : 0,
                    "xpReward", c.getXpReward() != null ? c.getXpReward() : 0,
                    "active", Boolean.TRUE.equals(c.getActive()))).build();
        }).orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    // Modifie les règles
    @PUT
    @Path("/regles")
    @Transactional
    public Response putRegles(Map<String, Object> body) {
        boolean regleJeuModifiee = false;
        for (Map.Entry<String, Object> e : body.entrySet()) {
            if (!(e.getValue() instanceof Number n)) continue;
            // Règles modifiables
            long valeur = n.longValue();
            long[] bornes = BORNES_REGLES.get(e.getKey());
            if (bornes != null) {
                regleJeuModifiee = true;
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
        // Met à jour les règles
        reglesJeuService.modifierRegles(body);
        // Avertit les joueurs
        if (regleJeuModifiee) {
            for (User u : userDAO.findAll()) {
                if (Boolean.TRUE.equals(u.getActive())) {
                    notificationService.notifySystem(u,
                            "🎮 Mise à jour des jeux",
                            "Les jeux ont été améliorés — à vous de jouer !",
                            "/home");
                }
            }
        }
        return Response.ok(Map.of("message", "Regles mises a jour")).build();
    }

    // Supprime une règle
    @DELETE
    @Path("/regles/{cle}")
    @Transactional
    public Response deleteRegle(@PathParam("cle") String cle) {
        // Ne pas supprimer les règles critiques du système
        if ("xp_par_niveau".equals(cle)) {
            return erreur(Response.Status.BAD_REQUEST, "regle_critique");
        }
        parametreDAO.supprimer(cle);
        return Response.ok(Map.of("supprimee", cle)).build();
    }

    // Statut IA

    @GET
    @Path("/ia/statut")
    public Response iaStatut() {
        return Response.ok(Map.of("disponible", generateurIA.disponible())).build();
    }

    // Mode maintenance
    @POST
    @Path("/maintenance")
    public Response maintenance() {
        planificateur.maintenanceAutomatique();
        return Response.ok(Map.of("message", "Maintenance lancee")).build();
    }

    // Notifications admin (annonces)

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
        String cible = body.get("cible") != null ? body.get("cible").toString().trim().toUpperCase() : "TOUS";

        Object userIdObj = body.get("userId");
        List<User> cibles;
        if (userIdObj != null) {
            // Ciblage joueur précis — prioritaire sur `cible`
            Long userId = Long.valueOf(userIdObj.toString());
            cibles = userDAO.findById(userId).map(List::of).orElse(List.of());
            if (cibles.isEmpty()) {
                return erreur(Response.Status.NOT_FOUND, "utilisateur introuvable");
            }
        } else {
            Long expediteurId = utilisateurSession.getUtilisateur() != null
                    ? utilisateurSession.getUtilisateur().getId() : null;
            cibles = userDAO.findAll().stream()
                    .filter(u -> Boolean.TRUE.equals(u.getActive())
                            && u.getRole() == User.UserRole.USER
                            && (expediteurId == null || !u.getId().equals(expediteurId)))
                    .toList();
        }

        for (User u : cibles) {
            notificationService.notifyAdminMessage(u, titre, message, actionUrl);
        }
        return Response.ok(Map.of("envoyees", cibles.size())).build();
    }

    // Supprime notification
    @DELETE
    @Path("/notifications/{id}")
    @Transactional
    public Response supprimerNotification(@PathParam("id") Long id) {
        notificationService.deleteNotification(id);
        return Response.ok(Map.of("supprimee", true)).build();
    }

    // Feedbacks (existant)

    @GET
    @Path("/feedbacks")
    public Response getAllFeedbacks() {
        List<Feedback> feedbacks = feedbackService.findAll();
        return Response.ok(feedbacks.stream().map(FeedbackDTO::from).toList()).build();
    }

    // Feedback par ID
    @GET
    @Path("/feedbacks/{id}")
    public Response getFeedback(@PathParam("id") Long id) {
        Feedback feedback = feedbackService.findById(id);
        if (feedback == null) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }
        return Response.ok(FeedbackDTO.from(feedback)).build();
    }

    // Supprime feedback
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

    // Réponse d'erreur
    private Response erreur(Response.Status statut, String message) {
        return Response.status(statut).entity(Map.of("error", message)).build();
    }
}

