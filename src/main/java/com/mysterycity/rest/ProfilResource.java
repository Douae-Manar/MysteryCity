package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.entity.User;
import com.mysterycity.service.UserService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

/**
 * Profil du joueur connecté — GET /api/me → 200 ou 401.
 * Contrat du cahier des charges (remplace GET /api/users/me).
 */
@RequestScoped
@Path("/me")
@Produces(MediaType.APPLICATION_JSON)
public class ProfilResource {

    @Inject
    private UserService userService;

    @Inject
    private UtilisateurSession session;

    @GET
    public Response getCurrentUser() {
        if (!session.estConnecte()) {
            throw new NotAuthorizedException("Non authentifié");
        }
        User user = userService.getUserById(session.getIdUtilisateur())
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
        return Response.ok(user).build();
    }

    /**
     * PUT /api/me — met à jour le profil (username, email, lightMode).
     * Rôle, XP, niveau et mot de passe ne sont jamais modifiables ici.
     */
    @PUT
    @jakarta.transaction.Transactional
    public Response updateCurrentUser(User donnees) {
        if (!session.estConnecte()) {
            throw new NotAuthorizedException("Non authentifié");
        }
        if (donnees == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        User actuel = userService.getUserById(session.getIdUtilisateur())
                .orElseThrow(() -> new NotFoundException("Utilisateur introuvable"));
        if (donnees.getUsername() != null) actuel.setUsername(donnees.getUsername());
        if (donnees.getEmail() != null) actuel.setEmail(donnees.getEmail());
        if (donnees.getLightMode() != null) actuel.setLightMode(donnees.getLightMode());
        return Response.ok(userService.updateUser(actuel)).build();
    }
}
