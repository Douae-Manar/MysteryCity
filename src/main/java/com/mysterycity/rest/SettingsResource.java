package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.User;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@RequestScoped
@Path("/settings")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class SettingsResource {

    @Inject
    private UserDAO userDAO;

    @Inject
    private UtilisateurSession session;

    // Retourne les paramètres du joueur
    @GET
    public Response getSettings() {
        Long userId = session.getIdUtilisateur();
        if (userId == null) return Reponses.nonAutorise();

        return userDAO.findById(userId)
                .map(u -> Response.ok(parametresJson(u)).build())
                .orElseGet(() -> Response.status(Response.Status.NOT_FOUND).build());
    }

    // Modifie paramètres
    @PUT
    @Transactional
    public Response updateSettings(Map<String, Object> donnees) {
        Long userId = session.getIdUtilisateur();
        if (userId == null) return Reponses.nonAutorise();

        Optional<User> opt = userDAO.findById(userId);
        if (opt.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND).build();
        }

        User user = opt.get();
        if (donnees.containsKey("lightMode") && donnees.get("lightMode") instanceof Boolean light) {
            user.setLightMode(light);
        }
        userDAO.update(user);
        return Response.ok(parametresJson(user)).build();
    }

    // Sérialise les paramètres en JSON
    private Map<String, Object> parametresJson(User u) {
        Map<String, Object> p = new HashMap<>();
        p.put("lightMode", Boolean.TRUE.equals(u.getLightMode()));
        return p;
    }
}
