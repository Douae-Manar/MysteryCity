package com.mysterycity.servlet;

import com.mysterycity.bean.SessionUser;
import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.filter.AuthFilter;
import com.mysterycity.security.WsAuth;
import com.mysterycity.entity.User;
import com.mysterycity.service.AuthService;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HexFormat;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * ============================================================================
 * FacebookAuthServlet — Connexion via Facebook Login (OAuth 2.0).
 * ============================================================================
 * URLs :
 *   GET /login/facebook           — redirige vers la page de consentement Facebook
 *   GET /login/facebook/callback  — echange le code, recupere le profil,
 *                                   ouvre la session
 *
 * Configuration (system properties dans standalone.xml) :
 *   facebook.app.id       — App ID (developers.facebook.com)
 *   facebook.app.secret   — App Secret
 *   facebook.redirect.uri — ex http://localhost:8080/mysterycity/login/facebook/callback
 * ============================================================================
 */
@WebServlet(name = "FacebookAuthServlet", urlPatterns = {"/login/facebook", "/login/facebook/callback"})
public class FacebookAuthServlet extends HttpServlet {

    private static final String DIALOG_ENDPOINT = "https://www.facebook.com/v19.0/dialog/oauth";
    private static final String TOKEN_ENDPOINT = "https://graph.facebook.com/v19.0/oauth/access_token";
    private static final String PROFILE_ENDPOINT = "https://graph.facebook.com/v19.0/me";
    private static final String SCOPE = "email,public_profile";
    private static final Logger LOG = Logger.getLogger(FacebookAuthServlet.class.getName());

    @Inject private AuthService authService;
@Inject private UtilisateurSession utilisateurSession;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private final SecureRandom random = new SecureRandom();

    // ------------------------------------------------------------------
    // GET — /login/facebook ou /login/facebook/callback
    // ------------------------------------------------------------------
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String path = request.getRequestURI()
                .substring(request.getContextPath().length());

        if ("/login/facebook/callback".equals(path)) {
            handleCallback(request, response);
        } else {
            startFlow(request, response);
        }
    }

    // ------------------------------------------------------------------
    // Étape 1 : redirection vers Facebook avec state anti-CSRF
    // ------------------------------------------------------------------
    private void startFlow(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        String appId = System.getProperty("facebook.app.id", "");
        String redirectUri = getRedirectUri(request);

        if (appId.isBlank()) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Connexion Facebook non configurée (facebook.app.id manquant)");
            return;
        }

        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String state = HexFormat.of().formatHex(bytes);
        request.getSession(true).setAttribute("facebookOAuthState", state);

        String url = DIALOG_ENDPOINT
                + "?client_id=" + urlEnc(appId)
                + "&redirect_uri=" + urlEnc(redirectUri)
                + "&scope=" + urlEnc(SCOPE)
                + "&state=" + state
                + "&response_type=code";

        response.sendRedirect(url);
    }

    // ------------------------------------------------------------------
    // Étape 2 : callback — code -> token -> profil -> session
    // ------------------------------------------------------------------
    private void handleCallback(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String code = request.getParameter("code");
        String state = request.getParameter("state");
        String error = request.getParameter("error");
        HttpSession session = request.getSession(false);

        if (error != null) {
            redirectLogin(request, response, "Connexion Facebook annulée");
            return;
        }
        if (code == null || state == null || session == null) {
            redirectLogin(request, response, "Réponse Facebook invalide");
            return;
        }

        Object expected = session.getAttribute("facebookOAuthState");
        session.removeAttribute("facebookOAuthState");
        if (expected == null || !expected.toString().equals(state)) {
            redirectLogin(request, response, "Session expirée, réessayez");
            return;
        }

        String appId = System.getProperty("facebook.app.id", "");
        String appSecret = System.getProperty("facebook.app.secret", "");
        String redirectUri = getRedirectUri(request);

        try {
            // 1) Échange code -> access_token (GET avec query params)
            String tokenUrl = TOKEN_ENDPOINT
                    + "?client_id=" + urlEnc(appId)
                    + "&client_secret=" + urlEnc(appSecret)
                    + "&redirect_uri=" + urlEnc(redirectUri)
                    + "&code=" + urlEnc(code);

            HttpRequest tokenReq = HttpRequest.newBuilder(URI.create(tokenUrl))
                    .timeout(Duration.ofSeconds(15)).GET().build();

            HttpResponse<String> tokenRes = http.send(tokenReq, HttpResponse.BodyHandlers.ofString());
            if (tokenRes.statusCode() != 200) {
                redirectLogin(request, response, "Échec de l'échange de token Facebook");
                return;
            }

            JsonObject tokenJson = Json.createReader(
                    new java.io.StringReader(tokenRes.body())).readObject();
            String accessToken = tokenJson.getString("access_token", null);
            if (accessToken == null) {
                redirectLogin(request, response, "Token Facebook manquant");
                return;
            }

            // 2) Profil utilisateur
            String profileUrl = PROFILE_ENDPOINT
                    + "?fields=id,name,email"
                    + "&access_token=" + urlEnc(accessToken);

            HttpRequest profileReq = HttpRequest.newBuilder(URI.create(profileUrl))
                    .timeout(Duration.ofSeconds(15)).GET().build();

            HttpResponse<String> profileRes = http.send(profileReq, HttpResponse.BodyHandlers.ofString());
            if (profileRes.statusCode() != 200) {
                redirectLogin(request, response, "Impossible de récupérer le profil Facebook");
                return;
            }

            JsonObject profile = Json.createReader(
                    new java.io.StringReader(profileRes.body())).readObject();

            String facebookId = profile.getString("id", null);
            String name = profile.getString("name", "Joueur Facebook");
            // L'email peut être absent si l'utilisateur le refuse
            String email = profile.getString("email", null);

            if (facebookId == null) {
                redirectLogin(request, response, "Profil Facebook incomplet");
                return;
            }

            // 3) Login ou création du compte.
            //    emailVerifie=false : Facebook ne fournit pas de statut de
            //    vérification d'email — l'email ne sert JAMAIS à lier un
            //    compte existant (audit m28, choix sécurité maximale).
            User user = authService.loginOrRegisterWithFacebook(facebookId, email, name, false);

            // Anti session-fixation : nouvel ID de session après login OAuth
            request.changeSessionId();
            session.setAttribute(AuthFilter.SESSION_USER, SessionUser.from(user));
            utilisateurSession.connecter(user);
            // Enregistrement pour l'authentification des WebSockets (/ws/*)
            WsAuth.connecter(session, user);

            response.sendRedirect(request.getContextPath() + "/home");

        } catch (Exception e) {
            LOG.log(Level.WARNING, "Erreur connexion Facebook", e);
            redirectLogin(request, response, "Erreur lors de la connexion Facebook");
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------
    private String getRedirectUri(HttpServletRequest request) {
        String configured = System.getProperty("facebook.redirect.uri", "");
        if (!configured.isBlank()) {
            return configured;
        }
        String scheme = request.getScheme();
        String host = request.getServerName();
        int port = request.getServerPort();
        String ctx = request.getContextPath();
        String portPart = (port == 80 || port == 443) ? "" : ":" + port;
        return scheme + "://" + host + portPart + ctx + "/login/facebook/callback";
    }

    private void redirectLogin(HttpServletRequest request, HttpServletResponse response, String msg)
            throws ServletException, IOException {
        request.setAttribute("errorMessage", msg);
        request.setAttribute("ctx", request.getContextPath());
        request.setAttribute("pageTitle", "Connexion");
        request.getRequestDispatcher("/WEB-INF/views/auth/login.jsp").forward(request, response);
    }

    private static String urlEnc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }
}
