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

@Path("/leaderboard")
public class LeaderboardResource {

    @Inject
    private LeaderboardDAO leaderboardDAO;

    @Inject
    private UtilisateurSession session;

    // Classement
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response list(
            @QueryParam("limit")
            @jakarta.ws.rs.DefaultValue("10")
            int limit) {

        // Borne la limite
        if (limit < 1)   limit = 10;
        if (limit > 100) limit = 100;

        List<LeaderboardEntry> entries = leaderboardDAO.findTop(limit);

        return Response.ok(entries).build();
    }

    // Rang du joueur
    @GET
    @Path("/rank")
    @Produces(MediaType.APPLICATION_JSON)
    public Response rank() {
        Long userId = session.exigerUtilisateur();
        Map<String, Object> reponse = new HashMap<>();
        reponse.put("rank", leaderboardDAO.findRank(userId));
        return Response.ok(reponse).build();
    }

    // Joueurs autour du rang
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

