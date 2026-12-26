package com.mysterycity.rest;

import com.mysterycity.dao.*;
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

    /**
     * GET /api/admin/stats/games — statistiques par jeu :
     * parties jouées, joueurs uniques, tentatives, taux de réussite.
     * Chaque entrée : {type, label, parties, partiesTerminees, joueursUniques,
     * tentatives, reussites, tauxReussite}.
     */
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
        // ARENE : pas de GameSession (jeu solo sans salon) mais des tentatives.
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
        // Stats collectifs : rounds joués + victoires par camp / évasions.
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
        // Escape Room utilise GameSession.gameResult, pas Attempt —
        // on calcule son taux séparément et on l'ajoute au collectif.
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

    // ==================================================================
    // Utilisateurs
    // ==================================================================

    /** GET /api/admin/users — comptes actifs uniquement (les supprimés n'apparaissent plus). */
    @GET
    @Path("/users")
    public Response getUsers() {
        return Response.ok(userDAO.findAllActifs()).build();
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
     * DELETE /api/admin/users/{id} — suppression DÉFINITIVE du compte.
     * L'utilisateur et toutes ses données (parties, sessions multijoueur
     * créées, notifications, etc.) sont effacés de la base — plus de
     * soft delete. Le dernier admin reste protégé.
     */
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

    private long compterAdmins() {
        // COUNT SQL : pas de chargement de toutes les entités User en mémoire
        return userDAO.countAdminsActifs();
    }

    /**
     * POST /api/admin/users/bulk-delete — suppression DÉFINITIVE de
     * plusieurs comptes. Corps : { ids: [1, 2, ...] }. Les admins sont
     * toujours protégés (au moins un admin actif doit rester) ; les bots
     * IA ne sont pas des Users et ne sont donc pas affectés.
     */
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

    // ==================================================================
    // Déblocage manuel des jeux (tests / démonstrations)
    // ==================================================================

    /**
     * GET /api/admin/users/{id}/games — état réel de chaque jeu du joueur
     * (LOCKED / AVAILABLE / COMPLETED), calculé comme pour le joueur
     * lui-même (progression + déblocages + blocages admin).
     */
    @GET
    @Path("/users/{id}/games")
    public Response getUserGames(@PathParam("id") Long id) {
        return userDAO.findById(id)
                .map(u -> Response.ok(Map.of("games", cityResource.etatParJeu(id))).build())
                .orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    /** Zones débloquables manuellement par l'admin. */
    private static final List<String> JEUX_DEBLOQUABLES = List.of(
            "BIBLIOTHEQUE", "FORET", "LABORATOIRE", "ARENE", "TRAITOR", "ESCAPE_ROOM");

    /** GET /api/admin/users/{id}/unlocks — liste des jeux débloqués par l'admin. */
    @GET
    @Path("/users/{id}/unlocks")
    public Response getUnlocks(@PathParam("id") Long id) {
        return userDAO.findById(id)
                .map(u -> Response.ok(Map.of("games", deblocageDAO.jeuxDebloques(id))).build())
                .orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    /**
     * POST /api/admin/users/{id}/unlock — débloque un jeu pour le joueur.
     * Corps : {game} avec game ∈ JEUX_DEBLOQUABLES ou "ALL" (toutes les zones).
     * Le joueur peut alors jouer la zone sans avoir terminé les niveaux
     * précédents (la progression réelle n'est pas modifiée).
     */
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

    /**
     * GET /api/admin/users/{id}/blocks — liste des jeux bloqués par l'admin.
     */
    @GET
    @Path("/users/{id}/blocks")
    public Response getBlocks(@PathParam("id") Long id) {
        return userDAO.findById(id)
                .map(u -> Response.ok(Map.of("games", blocageDAO.jeuxBloques(id))).build())
                .orElse(Response.status(Response.Status.NOT_FOUND).build());
    }

    /**
     * POST /api/admin/users/{id}/block — bloque un jeu pour le joueur.
     * Corps : {game} avec game ∈ JEUX_DEBLOQUABLES ou "ALL".
     * Le blocage prime sur la progression : la zone reste LOCKED
     * même si les niveaux précédents sont terminés.
     */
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

    /**
     * DELETE /api/admin/users/{id}/block/{game} — retire un blocage admin.
     * game = clé de zone ou "ALL" pour tout retirer.
     */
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

    /**
     * DELETE /api/admin/users/{id}/unlock/{game} — retire un déblocage admin.
     * game = clé de zone ou "ALL" pour tout retirer.
     */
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

    // ==================================================================
    // Questions — catalogue et génération IA
    // ==================================================================

    /** GET /api/admin/questions?category=&active=&attente= — liste filtrée. */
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

    /**
     * GET /api/admin/questions/reserve?challengeId=&category= — stock de
     * secours actuel (actives + en attente non jouées) pour le défi et
     * la catégorie donnés. Affiché avant génération : l'admin voit ce
     * qu'il a déjà avant de demander du contenu.
     */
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

    /**
     * POST /api/admin/questions/generate-ia — génération IA persistée.
     * Corps : {challengeId*, count? (max 5/appel), category?, cible? (défaut 10)}
     * Top-up : ne génère que le MANQUE pour atteindre `cible` questions
     * de réserve — le stock existant n'est jamais dupliqué.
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
        // Seul le QUIZ consomme la table questions en jeu — le Laboratoire
        // est un jeu d'objets cachés (catalogue objets_cache), pas de QCM.
        if (challenge.getType() != Challenge.ChallengeType.QUIZ) {
            return erreur(Response.Status.BAD_REQUEST, "type_defi_non_supporte");
        }
        int count = body.get("count") instanceof Number n ? n.intValue() : 5;
        // Règle métier : 5 questions max par génération (évite les
        // accumulations de questions IA en attente de modération).
        count = Math.max(1, Math.min(5, count));
        int cible = body.get("cible") instanceof Number n ? n.intValue() : 10;
        cible = Math.max(1, Math.min(30, cible));

        Question.QuestionCategory cat = null;
        if (body.get("category") instanceof String s && !s.isBlank()) {
            try { cat = Question.QuestionCategory.valueOf(s); }
            catch (IllegalArgumentException e) { return erreur(Response.Status.BAD_REQUEST, "category_invalide"); }
        }

        // Top-up : on ne génère que le manque vers la cible de réserve.
        long stock = questionDAO.compterReserve(challengeId, cat);
        int manque = (int) Math.max(0, cible - stock);
        if (manque == 0) {
            return Response.ok(Map.of(
                    "created", 0, "stock", stock, "cible", cible,
                    "message", "reserve_suffisante")).build();
        }
        count = Math.min(count, manque);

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
            q.setOrigine(Question.Origine.GENEREE_IA);
            questionDAO.create(q);
        }
        // Auto-nettoyage : ne garder que les 5 inactives non jouées les
        // plus récentes du défi (une seule fournée en attente de
        // modération) — les anciennes sont supprimées. Les questions
        // déjà jouées sont toujours conservées.
        int purgees = questionDAO.purgerAnciennesInactives(challengeId,
                cat != null ? cat : Question.QuestionCategory.SCIENCES, 5);
        return Response.status(Response.Status.CREATED)
                .entity(Map.of("created", generees.size(), "purgees", purgees,
                        "stock", stock + generees.size(), "cible", cible))
                .build();
    }

    /**
     * DELETE /api/admin/questions/{id} — suppression réelle quand la
     * question n'a jamais été jouée (pas de réponse en base) ; sinon
     * soft delete pour préserver l'historique des tentatives.
     */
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

    /**
     * POST /api/admin/questions/purge-inactive — efface PHYSIQUEMENT les
     * questions inactives jamais utilisées (questions IA écartées).
     * @return {supprimees: n}
     */
    @POST
    @Path("/questions/purge-inactive")
    @Transactional
    public Response purgeInactiveQuestions() {
        return Response.ok(Map.of("supprimees", questionDAO.purgerInactivesNonReferencees())).build();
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
        if (active) annoncerNouveauContenu("Nouveau défi disponible",
                "Du nouveau contenu a été ajouté aux jeux. Va le découvrir !");
        return Response.ok(Map.of("id", id, "active", active)).build();
    }

    // ==================================================================
    // Énigmes Escape Room — catalogue et génération IA
    // ==================================================================

    /** GET /api/admin/enigmes?active= — catalogue des énigmes (filtré en base). */
    @GET
    @Path("/enigmes")
    public Response getEnigmes(@QueryParam("active") String active) {
        // "pending" = inactives générées par IA (en attente de modération)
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

    /** DELETE /api/admin/enigmes/{id} — suppression réelle de l'énigme. */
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

    /** PUT /api/admin/enigmes/{id}/active — active/désactive une énigme. */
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

    // ==================================================================
    // Objets Cachés (Laboratoire) — catalogue géré en BD
    // ==================================================================

    @Inject
    private ObjetCacheItemDAO objetCacheItemDAO;

    /** GET /api/admin/objets-cache — tout le catalogue objets cachés. */
    @GET
    @Path("/objets-cache")
    public Response getObjetsCache() {
        return Response.ok(objetCacheItemDAO.findAll()).build();
    }

    /** POST /api/admin/objets-cache — ajoute un objet {emoji*, nom*}. */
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

    /** PUT /api/admin/objets-cache/{id} — modifie emoji et/ou nom. */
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

    /** DELETE /api/admin/objets-cache/{id} — retire l'objet du catalogue. */
    @DELETE
    @Path("/objets-cache/{id}")
    @Transactional
    public Response deleteObjetCache(@PathParam("id") Long id) {
        objetCacheItemDAO.delete(id);
        return Response.noContent().build();
    }

    /**
     * Notification automatique à tous les joueurs quand l'admin publie
     * du nouveau contenu (question/énigme activée).
     */
    private void annoncerNouveauContenu(String titre, String message) {
        for (User u : userDAO.findAll()) {
            if (u.getRole() == User.UserRole.USER) {
                notificationService.notifySystem(u, titre, message, "/home");
            }
        }
    }

    // ==================================================================
    // Règles de jeu — paramètres modifiables par l'admin
    // ==================================================================

    /**
     * GET /api/admin/regles — toutes les règles connues avec leur valeur
     * effective (défaut + surcharge admin), plus les clés personnalisées.
     */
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

    /**
     * GET /api/admin/challenges — liste des défis avec leurs règles
     * (durée, score requis, XP) pour l'onglet Règles de l'admin.
     */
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

    /**
     * PUT /api/admin/challenges/{id} — met à jour les règles d'un défi
     * (timeLimit, passingScore, xpReward). Corps partiel accepté.
     */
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

    /** PUT /api/admin/regles — corps {cle: nombre} ; l'admin peut créer/modifier des règles. */
    @PUT
    @Path("/regles")
    @Transactional
    public Response putRegles(Map<String, Object> body) {
        boolean regleJeuModifiee = false;
        for (Map.Entry<String, Object> e : body.entrySet()) {
            if (!(e.getValue() instanceof Number n)) continue;
            // L'admin peut créer de nouvelles règles ou modifier existantes
            long valeur = n.longValue();
            // Bornes par clé (règles de jeu) ; les autres clés acceptent toute valeur non négative.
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
        // Mettre à jour les règles connues (User.XP_PAR_NIVEAU, etc.)
        reglesJeuService.modifierRegles(body);
        // Information automatique aux joueurs : une règle de jeu a évolué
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

    /** DELETE /api/admin/regles/{cle} — supprime une règle. */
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
     * Corps : {title (requis), message, actionUrl?, cible?, userId?}
     * Ciblage : userId → ce joueur uniquement ; sinon → tous les
     * joueurs (rôle USER, expéditeur exclu).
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
            // Broadcast « Tous les joueurs » : rôle USER uniquement et
            // SANS l'expéditeur — un admin qui a aussi un compte joueur
            // ne doit pas recevoir sa propre annonce.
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

    /**
     * DELETE /api/admin/notifications/{id} — supprime une notification.
     */
    @DELETE
    @Path("/notifications/{id}")
    @Transactional
    public Response supprimerNotification(@PathParam("id") Long id) {
        notificationService.deleteNotification(id);
        return Response.ok(Map.of("supprimee", true)).build();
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
