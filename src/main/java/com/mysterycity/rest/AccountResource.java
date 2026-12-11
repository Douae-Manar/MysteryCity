package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.service.UserService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Map;

/**
 * Suppression de compte — BK-19.
 * DELETE /api/account : anonymise les données personnelles et ferme la session.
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
    public Response deleteAccount() {
        Long userId = session.getIdUtilisateur();
        if (userId == null) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(Map.of("erreur", "non_authentifie")).build();
        }
        userService.anonymiserCompte(userId);
        session.deconnecter();
        return Response.noContent().build();
    }
}
