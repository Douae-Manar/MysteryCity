package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.User;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Endpoint REST pour le classement — BK-16.
 * Retourne uniquement pseudo, XP et niveau (RG07).
 * Base path: /api/leaderboard
 */
@RequestScoped
@Path("/leaderboard")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class LeaderboardResource {

    @Inject
    private UserDAO userDAO;

    @Inject
    private UtilisateurSession session;

    /**
     * GET /api/leaderboard?limit=10 — Top joueurs par XP.
     */
    @GET
    public Response getLeaderboard(@QueryParam("limit") @DefaultValue("10") int limit) {
        List<Map<String, Object>> classement = userDAO.findTopByTotalXp(limit).stream()
                .map(this::entreeClassement)
                .collect(Collectors.toList());
        return Response.ok(classement).build();
    }

    /**
     * GET /api/leaderboard/rank — Rang de l'utilisateur connecté.
     */
    @GET
    @Path("/rank")
    public Response getUserRank() {
        Long userId = session.getIdUtilisateur();
        if (userId == null) return Reponses.nonAutorise();

        List<User> allUsers = userDAO.findTopByTotalXp(1000);
        int rang = -1;
        for (int i = 0; i < allUsers.size(); i++) {
            if (allUsers.get(i).getId().equals(userId)) {
                rang = i + 1;
                break;
            }
        }
        return Response.ok(Map.of("userId", userId, "rank", rang)).build();
    }

    /**
     * GET /api/leaderboard/around?count=5 — Joueurs autour de l'utilisateur connecté.
     */
    @GET
    @Path("/around")
    public Response getAroundUser(@QueryParam("count") @DefaultValue("5") int count) {
        Long userId = session.getIdUtilisateur();
        if (userId == null) return Reponses.nonAutorise();

        List<User> allUsers = userDAO.findTopByTotalXp(1000);
        int index = -1;
        for (int i = 0; i < allUsers.size(); i++) {
            if (allUsers.get(i).getId().equals(userId)) {
                index = i;
                break;
            }
        }
        if (index == -1) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        int debut = Math.max(0, index - count);
        int fin = Math.min(allUsers.size(), index + count + 1);
        List<Map<String, Object>> autour = allUsers.subList(debut, fin).stream()
                .map(this::entreeClassement)
                .collect(Collectors.toList());
        return Response.ok(autour).build();
    }

    // ------------------------------------------------------------------

    /** Entrée de classement publique : pseudo, XP, niveau uniquement (RG07). */
    private Map<String, Object> entreeClassement(User u) {
        Map<String, Object> e = new HashMap<>();
        e.put("pseudo", u.getUsername());
        e.put("xp", u.getTotalXp());
        e.put("niveau", u.getLevel());
        return e;
    }
}
