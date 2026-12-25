package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.LeaderboardDAO;
import com.mysterycity.dto.LeaderboardEntry;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ============================================================================
 * LeaderboardResource — Ressource REST du classement (bonus — cours Partie 6).
 * ============================================================================
 * URL complète : http://localhost:8080/mysterycity/api/leaderboard
 *
 * Annotations JAX-RS (cours Partie 6) :
 *   - @Path("/leaderboard") : chemin de la ressource (après /api).
 *   - @GET                  : répond à la méthode HTTP GET.
 *   - @Produces(JSON)       : renvoie du JSON (conversion automatique par
 *                             WildFly/RESTEasy via JSON-B).
 *   - @QueryParam("limit")  : paramètre d'URL optionnel ?limit=10.
 *
 * Différence avec une Servlet (cours Partie 6) :
 *   Pas de doGet/doPost, pas de PrintWriter, pas de JSON écrit à la main.
 *   Le runtime JAX-RS fait le pont entre HTTP et la méthode Java.
 * ============================================================================
 */
@Path("/leaderboard")
public class LeaderboardResource {

    /** DAO injecté par CDI (cours Partie 5 — @Inject) */
    @Inject
    private LeaderboardDAO leaderboardDAO;

    @Inject
    private UtilisateurSession session;

    /**
     * GET /api/leaderboard?limit=10
     * Renvoie le classement des joueurs en JSON, triés par XP décroissants.
     *
     * Exemple de réponse :
     * [
     *   {"rank":1,"userId":2,"username":"ali","totalXp":220,"level":4,"completedStages":3},
     *   {"rank":2,"userId":3,"username":"sara","totalXp":120,"level":3,"completedStages":2}
     * ]
     *
     * @param limit nombre maximum de joueurs (10 par défaut, max 100)
     */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response list(
            @QueryParam("limit")
            @jakarta.ws.rs.DefaultValue("10")
            int limit) {

        // Sécurité : on borne le paramètre pour éviter une requête trop lourde
        if (limit < 1)   limit = 10;
        if (limit > 100) limit = 100;

        List<LeaderboardEntry> entries = leaderboardDAO.findTop(limit);

        // Response.ok().entity().build() : cours Partie 6 (classe Response)
        // Code 200 OK, corps = liste sérialisée en JSON par JAX-RS/JSON-B.
        return Response.ok(entries).build();
    }

    /**
     * GET /api/leaderboard/rank — rang de l'utilisateur connecté.
     * Réponse : {"rank": 3} ou {"rank": -1} si non classé.
     */
    @GET
    @Path("/rank")
    @Produces(MediaType.APPLICATION_JSON)
    public Response rank() {
        Long userId = session.exigerUtilisateur();
        Map<String, Object> reponse = new HashMap<>();
        reponse.put("rank", leaderboardDAO.findRank(userId));
        return Response.ok(reponse).build();
    }

    /**
     * GET /api/leaderboard/around?count=5 — joueurs autour du rang courant
     * (pour afficher « vous êtes ici » dans le classement).
     */
    @GET
    @Path("/around")
    @Produces(MediaType.APPLICATION_JSON)
    public Response around(@QueryParam("count") @jakarta.ws.rs.DefaultValue("5") int count) {
        Long userId = session.exigerUtilisateur();
        if (count < 1) count = 5;
        if (count > 20) count = 20;
        return Response.ok(leaderboardDAO.findAround(userId, count)).build();
    }
}
