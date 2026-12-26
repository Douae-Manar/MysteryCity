package com.mysterycity.rest;

import com.mysterycity.bean.SessionUser;
import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.config.EnvConfig;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.User;
import com.mysterycity.security.LoginThrottle;
import com.mysterycity.security.WsAuth;
import com.mysterycity.service.AuthService;
import com.mysterycity.util.PasswordUtil;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.transaction.Transactional;
import jakarta.servlet.http.HttpSession;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

@Path("/auth")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class AuthResource {

    @Context
    private HttpServletRequest httpRequest;

    @Inject
    private AuthService authService;

    @Inject
    private UserDAO userDAO;

    @Inject
    private PasswordUtil passwordUtil;

    @Inject
    private UtilisateurSession session;

    @Inject
    private LoginThrottle loginThrottle;

    // POST /api/auth/register — inscription compte local
    @POST
    @Path("/register")
    public Response register(Map<String, Object> body) {
        String username = Reponses.texte(body, "username");
        String email = Reponses.texte(body, "email");
        String password = Reponses.texte(body, "password");

        if (username == null || username.length() < 3 || username.length() > 50
                || !username.matches("[A-Za-z0-9_-]+")) {
            return erreur(Response.Status.BAD_REQUEST, "username invalide (3-50, [A-Za-z0-9_-])");
        }
        if (email == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            return erreur(Response.Status.BAD_REQUEST, "email invalide");
        }
        if (password == null || password.length() < 6) {
            return erreur(Response.Status.BAD_REQUEST, "password trop court (min 6)");
        }
        if (userDAO.existsByUsername(username)) {
            return erreur(Response.Status.CONFLICT, "username_pris");
        }
        if (userDAO.existsByEmail(email)) {
            return erreur(Response.Status.CONFLICT, "email_deja_utilise");
        }

        User user = new User(username, email.toLowerCase(), passwordUtil.hash(password),
                User.UserRole.USER);
        user.setProvider("LOCAL");
        User saved;
        try {
            saved = authService.register(user);
        } catch (jakarta.persistence.PersistenceException e) {
            if (userDAO.existsByUsername(username) || userDAO.existsByEmail(email)) {
                return erreur(Response.Status.CONFLICT, "username_ou_email_pris");
            }
            throw e;
        }
        session.connecter(saved);
        // Session partagée JSP
        HttpSession http = httpRequest.getSession();
        httpRequest.changeSessionId(); // anti session-fixation
        http.setAttribute(SessionUser.SESSION_ATTRIBUTE, SessionUser.from(saved));
        // Enregistre pour WebSocket
        WsAuth.connecter(http, saved);
        return Response.status(Response.Status.CREATED).entity(resumeUser(saved)).build();
    }

    // Connexion locale
    @POST
    @Path("/login")
    @Transactional
    public Response login(Map<String, Object> body) {
        String parPseudo = Reponses.texte(body, "username");
        String identifiant = parPseudo != null ? parPseudo : Reponses.texte(body, "email");
        String password = Reponses.texte(body, "password");

        // Anti brute-force
        String ip = httpRequest.getRemoteAddr();
        if (loginThrottle.estBloque(ip, identifiant)) {
            return Response.status(429)
                    .entity(Map.of("error", "too_many_attempts",
                            "retryAfterSeconds", loginThrottle.secondesRestantes(ip, identifiant)))
                    .build();
        }

        Optional<User> user = authService.authentifier(identifiant, password);
        if (user.isEmpty()) {
            loginThrottle.enregistrerEchec(ip, identifiant);
            return erreur(Response.Status.UNAUTHORIZED, "identifiants_invalides");
        }
        loginThrottle.reinitialiser(ip, identifiant);
        // Renouvelle la session
        HttpSession ancienne = httpRequest.getSession(false);
        if (ancienne != null) httpRequest.changeSessionId();
        userDAO.updateLastLogin(user.get());
        session.connecter(user.get());
        HttpSession http = httpRequest.getSession();
        http.setAttribute(SessionUser.SESSION_ATTRIBUTE, SessionUser.from(user.get()));
        // Enregistre pour WebSocket
        WsAuth.connecter(http, user.get());
        return Response.ok(resumeUser(user.get())).build();
    }

    // POST /api/auth/logout — déconnexion
    @POST
    @Path("/logout")
    public Response logout() {
        session.deconnecter();
        HttpSession s = httpRequest.getSession(false);
        if (s != null) s.invalidate();
        return Response.noContent().build();
    }

    // Demande de reset
    @POST
    @Path("/forgot-password")
    public Response forgotPassword(Map<String, Object> body) {
        String email = Reponses.texte(body, "email");
        String jeton = authService.creerJetonReset(email);

        Map<String, Object> reponse = new HashMap<>();
        reponse.put("message", "Si un compte existe avec cet email, un lien de réinitialisation a été envoyé.");
        String env = EnvConfig.get(null, "app.env", "prod");
        boolean envDev = "dev".equalsIgnoreCase(env) || "test".equalsIgnoreCase(env)
                || "local".equalsIgnoreCase(env) || "development".equalsIgnoreCase(env);
        if (jeton != null && envDev) {
            reponse.put("devResetUrl", httpRequest.getContextPath()
                    + "/reset-password?token=" + jeton);
        }
        return Response.ok(reponse).build();
    }

    // Applique le nouveau mot de passe
    @POST
    @Path("/reset-password")
    public Response resetPassword(Map<String, Object> body) {
        String jeton = Reponses.texte(body, "token");
        String password = Reponses.texte(body, "password");
        if (!authService.reinitialiserMotDePasse(jeton, password)) {
            return erreur(Response.Status.BAD_REQUEST, "jeton_invalide_ou_expire");
        }
        return Response.ok(Map.of("message", "Mot de passe réinitialisé. Vous pouvez vous connecter.")).build();
    }

    // Interne

    private Map<String, Object> resumeUser(User u) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("email", u.getEmail());
        m.put("role", u.getRole() != null ? u.getRole().name() : null);
        m.put("totalXp", u.getTotalXp());
        return m;
    }

    // Réponse d'erreur
    private Response erreur(Response.Status statut, String message) {
        return Response.status(statut).entity(Map.of("error", message)).build();
    }
}

