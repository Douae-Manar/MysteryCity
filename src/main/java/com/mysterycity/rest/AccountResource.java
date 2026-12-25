package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.entity.User;
import com.mysterycity.service.UserService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;
import java.util.Optional;

/**
 * Suppression de compte — BK-19.
 * DELETE /api/account : anonymise les données personnelles et ferme la session.
 * Comptes locaux : mot de passe exigé dans le corps {password}.
 * Comptes Google (OAuth) : pas de mot de passe — la session Google suffit.
 */
@RequestScoped
@Path("/account")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AccountResource {

    @Inject
    private UserService userService;

    @Inject
    private UtilisateurSession session;

    @DELETE
    public Response deleteAccount(Map<String, Object> body) {
        Long userId = session.getIdUtilisateur();
        if (userId == null) {
            return erreur(Response.Status.UNAUTHORIZED, "non_authentifie");
        }
        Optional<User> opt = userService.getUserById(userId);
        if (opt.isEmpty()) {
            return erreur(Response.Status.UNAUTHORIZED, "non_authentifie");
        }
        User user = opt.get();
        // Les comptes Google n'ont pas de mot de passe : OAuth = déjà vérifié
        boolean compteGoogle = "GOOGLE".equals(user.getProvider());
        if (!compteGoogle) {
            Object mdp = body != null ? body.get("password") : null;
            if (mdp == null || mdp.toString().isBlank()) {
                return erreur(Response.Status.BAD_REQUEST, "password requis");
            }
            if (!userService.verifierMotDePasse(userId, mdp.toString())) {
                return erreur(Response.Status.FORBIDDEN, "mot_de_passe_incorrect");
            }
        }
        userService.anonymiserCompte(userId);
        session.deconnecter();
        return Response.noContent().build();
    }

    private Response erreur(Response.Status statut, String message) {
        return Response.status(statut).entity(Map.of("erreur", message)).build();
    }
}
