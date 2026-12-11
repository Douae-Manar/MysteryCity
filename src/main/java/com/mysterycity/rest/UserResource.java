package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.entity.User;
import com.mysterycity.service.UserService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;

/**
 * Endpoint REST pour la gestion des utilisateurs.
 * Expose les API pour l'authentification, l'inscription et la gestion du profil.
 * Base path: /api/users
 * Conforme au TP REST : @RequestScoped, codes HTTP 200/201/204/400/401/404.
 */
@RequestScoped
@Path("/users")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class UserResource {

    @Inject
    private UserService userService;

    @Inject
    private UtilisateurSession session;

    /**
     * Recherche de joueurs par pseudo pour l'invitation en room — D.10.
     * GET /api/users/search?q=abc → 200 (id, pseudo, niveau uniquement)
     */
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

    /**
     * Récupérer un utilisateur par son ID.
     * GET /api/users/{id} → 200 ou 404.
     * Profil complet pour soi-même, vue publique (pseudo/niveau/XP) sinon.
     */
    @GET
    @Path("/{id}")
    public Response getUser(@PathParam("id") Long id) {
        User u = userService.getUserById(id)
                .orElseThrow(() -> new NotFoundException("Utilisateur " + id + " introuvable"));
        if (session.getIdUtilisateur() != null && session.getIdUtilisateur().equals(id)) {
            return Response.ok(u).build();
        }
        // Vue publique : pas d'email ni de données sensibles (RG07)
        java.util.Map<String, Object> public_ = new java.util.HashMap<>();
        public_.put("id", u.getId());
        public_.put("pseudo", u.getUsername());
        public_.put("xp", u.getTotalXp());
        public_.put("niveau", u.getLevel());
        return Response.ok(public_).build();
    }

    /**
     * Récupérer le classement des joueurs — pseudo, XP, niveau uniquement (RG07).
     * GET /api/users/leaderboard?limit=10 → 200
     */
    @GET
    @Path("/leaderboard")
    public Response getLeaderboard(@QueryParam("limit") @DefaultValue("10") int limit) {
        List<java.util.Map<String, Object>> classement = userService.getLeaderboard(limit).stream()
                .map(u -> {
                    java.util.Map<String, Object> m = new java.util.HashMap<>();
                    m.put("id", u.getId());
                    m.put("pseudo", u.getUsername());
                    m.put("xp", u.getTotalXp());
                    m.put("niveau", u.getLevel());
                    return m;
                }).toList();
        return Response.ok(classement).build();
    }

    /**
     * Mettre à jour SON profil (username, email, lightMode uniquement).
     * PUT /api/users/{id} → 200, 400, 401 ou 403.
     * Le rôle, l'XP et le niveau ne sont jamais modifiables ici.
     */
    @PUT
    @Path("/{id}")
    public Response updateUser(@PathParam("id") Long id, User user) {
        if (user == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        // Seul le propriétaire du compte peut modifier son profil
        if (session.getIdUtilisateur() == null || !session.getIdUtilisateur().equals(id)) {
            throw new ForbiddenException("Modification réservée au propriétaire du compte");
        }
        User actuel = userService.getUserById(id)
                .orElseThrow(() -> new NotFoundException("Utilisateur " + id + " introuvable"));
        // Champs modifiables uniquement : le reste (rôle, XP, niveau, mot de passe) est conservé
        if (user.getUsername() != null) actuel.setUsername(user.getUsername());
        if (user.getEmail() != null) actuel.setEmail(user.getEmail());
        if (user.getLightMode() != null) {
            actuel.setLightMode(user.getLightMode());
        }
        return Response.ok(userService.updateUser(actuel)).build();
    }

    /**
     * Supprimer un compte — soi-même ou ADMIN.
     * DELETE /api/users/{id} → 204, 401 ou 403.
     */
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

    /**
     * Ajouter de l'XP — ADMIN uniquement (l'XP vient des jeux, pas de l'API).
     * POST /api/users/{id}/xp → 200 ou 403.
     */
    @POST
    @Path("/{id}/xp")
    public Response addXp(@PathParam("id") Long id, int xp) {
        if (!session.estAdmin()) {
            throw new ForbiddenException("Réservé aux administrateurs");
        }
        boolean leveledUp = userService.addXp(id, xp);
        return Response.ok(java.util.Map.of("leveledUp", leveledUp)).build();
    }

    /**
     * Débloquer un nouveau lieu — ADMIN uniquement.
     * POST /api/users/{id}/unlock-location → 200 ou 403.
     */
    @POST
    @Path("/{id}/unlock-location")
    public Response unlockLocation(@PathParam("id") Long id) {
        if (!session.estAdmin()) {
            throw new ForbiddenException("Réservé aux administrateurs");
        }
        userService.unlockLocation(id);
        return Response.ok().build();
    }

}
