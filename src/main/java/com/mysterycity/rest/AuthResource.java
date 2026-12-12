package com.mysterycity.rest;

import com.mysterycity.entity.User;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.HashMap;
import java.util.Map;

@Path("/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    @jakarta.ws.rs.core.Context
    private jakarta.servlet.http.HttpServletRequest httpRequest;

    @GET
    @Path("/me")
    public Response getCurrentUser() {
        HttpSession session = httpRequest.getSession(false);
        if (session == null) {
            Map<String, Object> vide = new HashMap<>();
            vide.put("user", null);
            return Response.ok(vide).build();
        }

        User user = (User) session.getAttribute("loggedUser");
        if (user == null) {
            Map<String, Object> vide = new HashMap<>();
            vide.put("user", null);
            return Response.ok(vide).build();
        }

        Map<String, Object> userMap = new HashMap<>();
        userMap.put("id", user.getId());
        userMap.put("username", user.getUsername());
        userMap.put("email", user.getEmail());
        userMap.put("role", user.getRole());
        userMap.put("totalXp", user.getTotalXp());

        return Response.ok(Map.of("user", userMap)).build();
    }
}
