package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dto.UserDTO;
import com.mysterycity.entity.User;
import com.mysterycity.service.UserService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;

@RequestScoped
@Path("/users")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class UserResource {

    @Inject
    private UserService userService;

    @Inject
    private UtilisateurSession session;

    // Recherche joueurs
    @GET
    @Path("/search")
    public Response rechercherJoueurs(@QueryParam("q") String q) {
        if (q == null || q.trim().length() < 3) {
            return Response.ok(List.of()).build();
        }
        List<java.util.Map<String, Object>> resultats = userService.rechercherJoueurs(q.trim()).stream()
                .map(u -> {
                    java.util.Map<String, Object> m = new java.util.HashMap<>();
                    m.put("id", u.getId());
                    m.put("pseudo", u.getUsername());
                    m.put("level", u.getLevel());
                    return m;
                }).toList();
        return Response.ok(resultats).build();
    }

    // Utilisateur public
    @GET
    @Path("/{id}")
    public Response getUser(@PathParam("id") Long id) {
        User u = userService.getUserById(id)
                .orElseThrow(() -> new NotFoundException("Utilisateur " + id + " introuvable"));
        if (session.getIdUtilisateur() != null && session.getIdUtilisateur().equals(id)) {
            return Response.ok(UserDTO.from(u)).build();
        }
        // Vue publique: pas d'email ni de données sensibles
        java.util.Map<String, Object> public_ = new java.util.HashMap<>();
        public_.put("id", u.getId());
        public_.put("pseudo", u.getUsername());
        public_.put("xp", u.getTotalXp());
        public_.put("niveau", u.getLevel());
        return Response.ok(public_).build();
    }

    // Modifie utilisateur
    @PUT
    @Path("/{id}")
    public Response updateUser(@PathParam("id") Long id, User user) {
        if (user == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        // Profil du propriétaire seul
        if (session.getIdUtilisateur() == null || !session.getIdUtilisateur().equals(id)) {
            throw new ForbiddenException("Modification réservée au propriétaire du compte");
        }
        User actuel = userService.getUserById(id)
                .orElseThrow(() -> new NotFoundException("Utilisateur " + id + " introuvable"));
        if (user.getUsername() != null) actuel.setUsername(user.getUsername());
        if (user.getEmail() != null) actuel.setEmail(user.getEmail());
        if (user.getLightMode() != null) {
            actuel.setLightMode(user.getLightMode());
        }
        return Response.ok(UserDTO.from(userService.updateUser(actuel))).build();
    }

    // Supprime utilisateur
    @DELETE
    @Path("/{id}")
    public Response deleteUser(@PathParam("id") Long id) {
        boolean soiMeme = session.getIdUtilisateur() != null && session.getIdUtilisateur().equals(id);
        if (!soiMeme && !session.estAdmin()) {
            throw new ForbiddenException("Suppression réservée au propriétaire ou à un admin");
        }
        if (userService.getUserById(id).isEmpty()) {
            throw new NotFoundException("Utilisateur " + id + " introuvable");
        }
        userService.deleteUser(id);
        return Response.noContent().build();
    }

}

