package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dto.LoginRequest;
import com.mysterycity.dto.RegisterRequest;
import com.mysterycity.entity.User;
import com.mysterycity.security.WsAuth;
import com.mysterycity.service.UserService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.Optional;

/**
 * Endpoint REST d'authentification — contrat du cahier des charges.
 * Base path: /api/auth — session par cookie JSESSIONID (TP3).
 * Le changement d'id de session après login évite la fixation de session.
 */
@RequestScoped
@Path("/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Inject
    private UserService userService;

    @Inject
    private UtilisateurSession utilisateurSession;

    @Context
    private HttpServletRequest httpRequest;

    /**
     * Inscription — POST /api/auth/register → 201 ou 409.
     */
    @POST
    @Path("/register")
    public Response register(RegisterRequest request) {
        if (request == null || request.getUsername() == null || request.getUsername().isBlank()
                || request.getEmail() == null || request.getEmail().isBlank()
                || request.getPassword() == null || request.getPassword().isBlank()) {
            throw new BadRequestException("username, email et password sont obligatoires");
        }
        try {
            User user = userService.registerUser(
                    request.getUsername(), request.getEmail(), request.getPassword());
            return Response.status(Response.Status.CREATED).entity(user).build();
        } catch (IllegalArgumentException e) {
            throw new WebApplicationException(e.getMessage(), Response.Status.CONFLICT);
        }
    }

    /**
     * Connexion — POST /api/auth/login → 200 ou 401.
     * Remplit la session puis change son id (protection fixation, TP3).
     */
    @POST
    @Path("/login")
    public Response login(LoginRequest request) {
        if (request == null) {
            throw new BadRequestException("Corps de requête manquant");
        }
        Optional<User> user = userService.authenticate(request.getUsername(), request.getPassword());
        if (user.isEmpty()) {
            throw new NotAuthorizedException("Identifiants incorrects");
        }
        // getSession() AVANT changeSessionId() : la session doit exister (diapo 102)
        jakarta.servlet.http.HttpSession session = httpRequest.getSession();
        utilisateurSession.connecter(user.get());
        httpRequest.changeSessionId();
        session.setAttribute("userId", user.get().getId());
        session.setAttribute("role", user.get().getRole());
        WsAuth.enregistrer(session); // permet l'auth WS par cookie de session
        return Response.ok(user.get()).build();
    }

    /**
     * Déconnexion — POST /api/auth/logout → 204.
     */
    @POST
    @Path("/logout")
    public Response logout() {
        utilisateurSession.deconnecter();
        jakarta.servlet.http.HttpSession session = httpRequest.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        return Response.noContent().build();
    }
}
