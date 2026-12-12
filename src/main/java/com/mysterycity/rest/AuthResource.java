package com.mysterycity.rest;

import com.mysterycity.bean.SessionUser;
import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.config.EnvConfig;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.User;
import com.mysterycity.filter.AuthFilter;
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

/**
 * AuthResource — API REST d'authentification.
 * Routes publiques (whitelist du filtre) : register, login, logout,
 * forgot-password, reset-password, oauth.
 * Le profil connecté est exposé par ProfilResource (GET /api/me).
 * La session est le cookie JSESSIONID géré par le bean UtilisateurSession.
 */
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

    // ==================================================================
    // POST /api/auth/register — inscription compte local
    // ==================================================================
    @POST
    @Path("/register")
    public Response register(Map<String, Object> body) {
        String username = texte(body, "username");
        String email = texte(body, "email");
        String password = texte(body, "password");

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
            // Race existsBy → create : une inscription concurrente a pris
            // le username/email entre le check et l'INSERT (contrainte
            // unique). On re-vérifie pour distinguer d'une vraie erreur BDD.
            if (userDAO.existsByUsername(username) || userDAO.existsByEmail(email)) {
                return erreur(Response.Status.CONFLICT, "username_ou_email_pris");
            }
            throw e;
        }
        session.connecter(saved);
        // Attribut lu par le filtre des pages JSP (session unique partagée)
        HttpSession http = httpRequest.getSession();
        httpRequest.changeSessionId(); // anti session-fixation
        http.setAttribute(AuthFilter.SESSION_USER, SessionUser.from(saved));
        // Enregistrement pour l'authentification des WebSockets (/ws/*)
        WsAuth.connecter(http, saved);
        return Response.status(Response.Status.CREATED).entity(resumeUser(saved)).build();
    }

    // ==================================================================
    // POST /api/auth/login — connexion compte local (email ou pseudo)
    // ==================================================================
    @POST
    @Path("/login")
    @Transactional
    public Response login(Map<String, Object> body) {
        String identifiant = texte(body, "username") != null ? texte(body, "username")
                : texte(body, "email");
        String password = texte(body, "password");

        // Anti brute-force : trop d'échecs depuis cette IP ou sur ce compte → 429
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
        // Anti session-fixation : nouvel id de session après login
        HttpSession ancienne = httpRequest.getSession(false);
        if (ancienne != null) httpRequest.changeSessionId();
        userDAO.updateLastLogin(user.get());
        session.connecter(user.get());
        HttpSession http = httpRequest.getSession();
        http.setAttribute(AuthFilter.SESSION_USER, SessionUser.from(user.get()));
        // Enregistrement pour l'authentification des WebSockets (/ws/*)
        WsAuth.connecter(http, user.get());
        return Response.ok(resumeUser(user.get())).build();
    }

    // ==================================================================
    // POST /api/auth/logout — déconnexion
    // ==================================================================
    @POST
    @Path("/logout")
    public Response logout() {
        session.deconnecter();
        HttpSession s = httpRequest.getSession(false);
        if (s != null) s.invalidate();
        return Response.noContent().build();
    }

    // ==================================================================
    // POST /api/auth/forgot-password — demande de reset (anti-énumération)
    // ==================================================================
    @POST
    @Path("/forgot-password")
    public Response forgotPassword(Map<String, Object> body) {
        String email = texte(body, "email");
        String jeton = authService.creerJetonReset(email);

        Map<String, Object> reponse = new HashMap<>();
        reponse.put("message", "Si un compte existe avec cet email, un lien de réinitialisation a été envoyé.");
        // Pas de service email en dev : on expose le lien pour les tests.
        // FAIL-SAFE : le jeton n'est exposé QUE si l'environnement est
        // explicitement dev/test/local — toute autre valeur (prod, absent,
        // inconnu) masque le lien. Un APP_ENV oublié ne doit jamais
        // divulguer un jeton de réinitialisation valide.
        String env = EnvConfig.get(null, "app.env", "prod");
        boolean envDev = "dev".equalsIgnoreCase(env) || "test".equalsIgnoreCase(env)
                || "local".equalsIgnoreCase(env) || "development".equalsIgnoreCase(env);
        if (jeton != null && envDev) {
            reponse.put("devResetUrl", httpRequest.getContextPath()
                    + "/reset-password?token=" + jeton);
        }
        return Response.ok(reponse).build();
    }

    // ==================================================================
    // POST /api/auth/reset-password — applique le nouveau mot de passe
    // ==================================================================
    @POST
    @Path("/reset-password")
    public Response resetPassword(Map<String, Object> body) {
        String jeton = texte(body, "token");
        String password = texte(body, "password");
        if (!authService.reinitialiserMotDePasse(jeton, password)) {
            return erreur(Response.Status.BAD_REQUEST, "jeton_invalide_ou_expire");
        }
        return Response.ok(Map.of("message", "Mot de passe réinitialisé. Vous pouvez vous connecter.")).build();
    }

    // ==================================================================
    // Interne
    // ==================================================================

    /** Résumé public d'un utilisateur (jamais le hash du mot de passe). */
    private Map<String, Object> resumeUser(User u) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", u.getId());
        m.put("username", u.getUsername());
        m.put("email", u.getEmail());
        m.put("role", u.getRole() != null ? u.getRole().name() : null);
        m.put("totalXp", u.getTotalXp());
        return m;
    }

    private String texte(Map<String, Object> body, String cle) {
        Object v = body != null ? body.get(cle) : null;
        return v instanceof String s && !s.isBlank() ? s.trim() : null;
    }

    private Response erreur(Response.Status statut, String message) {
        return Response.status(statut).entity(Map.of("error", message)).build();
    }
}
