package com.mysterycity.servlet;

import com.mysterycity.bean.SessionUser;
import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.filter.AuthFilter;
import com.mysterycity.security.WsAuth;
import com.mysterycity.entity.User;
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

/**
 * ============================================================================
 * GoogleAuthServlet — Connexion via Google OAuth 2.0 (Authorization Code).
 * ============================================================================
 * URLs :
 *   GET /login/google           — redirige vers la page de consentement Google
 *   GET /login/google/callback  — reçoit le code, échange contre un token,
 *                                 identifie/crée l'utilisateur, ouvre la session
 *
 * Configuration (system properties dans standalone.xml) :
 *   google.client.id      — Client ID OAuth (console.cloud.google.com)
 *   google.client.secret  — Client Secret
 *   google.redirect.uri   — ex http://localhost:8080/mysterycity/login/google/callback
 * ============================================================================
 */
@WebServlet(name = "GoogleAuthServlet", urlPatterns = {"/login/google", "/login/google/callback"})
public class GoogleAuthServlet extends HttpServlet {

    private static final String AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token";
    private static final String USERINFO_ENDPOINT = "https://openidconnect.googleapis.com/v1/userinfo";
    private static final String SCOPE = "openid email profile";
    private static final java.util.logging.Logger LOG =
            java.util.logging.Logger.getLogger(GoogleAuthServlet.class.getName());

    @Inject private com.mysterycity.service.AuthService authService;
@Inject private UtilisateurSession utilisateurSession;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();
    private final SecureRandom random = new SecureRandom();

    // ------------------------------------------------------------------
    // GET /login/google — démarre le flux OAuth
    // ------------------------------------------------------------------
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String path = request.getRequestURI()
                .substring(request.getContextPath().length());

        if ("/login/google/callback".equals(path)) {
            handleCallback(request, response);
        } else {
            startFlow(request, response);
        }
    }

    // ------------------------------------------------------------------
    // Étape 1 : redirection vers Google avec state anti-CSRF
    // ------------------------------------------------------------------
    private void startFlow(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        String clientId = System.getProperty("google.client.id", "");
        String redirectUri = getRedirectUri(request);

        if (clientId.isBlank()) {
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE,
                    "Connexion Google non configurée (google.client.id manquant)");
            return;
        }

        // State aléatoire stocké en session (protection CSRF)
        byte[] bytes = new byte[24];
        random.nextBytes(bytes);
        String state = HexFormat.of().formatHex(bytes);
        request.getSession(true).setAttribute("googleOAuthState", state);

        String url = AUTH_ENDPOINT
                + "?client_id=" + urlEnc(clientId)
                + "&redirect_uri=" + urlEnc(redirectUri)
                + "&response_type=code"
                + "&scope=" + urlEnc(SCOPE)
                + "&state=" + state
                + "&access_type=online";

        response.sendRedirect(url);
    }

    // ------------------------------------------------------------------
    // Étape 2 : callback — code -> token -> userinfo -> session
    // ------------------------------------------------------------------
    private void handleCallback(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String code = request.getParameter("code");
        String state = request.getParameter("state");
        String error = request.getParameter("error");
        HttpSession session = request.getSession(false);

        if (error != null) {
            redirectLogin(request, response, "Connexion Google annulée");
            return;
        }
        if (code == null || state == null || session == null) {
            redirectLogin(request, response, "Réponse Google invalide");
            return;
        }

        // Vérification anti-CSRF du state
        Object expected = session.getAttribute("googleOAuthState");
        session.removeAttribute("googleOAuthState");
        if (expected == null || !expected.toString().equals(state)) {
            redirectLogin(request, response, "Session expirée, réessayez");
            return;
        }

        String clientId = System.getProperty("google.client.id", "");
        String clientSecret = System.getProperty("google.client.secret", "");
        String redirectUri = getRedirectUri(request);

        try {
            // 1) Échange code -> access_token
            String tokenBody = "grant_type=authorization_code"
                    + "&code=" + urlEnc(code)
                    + "&client_id=" + urlEnc(clientId)
                    + "&client_secret=" + urlEnc(clientSecret)
                    + "&redirect_uri=" + urlEnc(redirectUri);

            HttpRequest tokenReq = HttpRequest.newBuilder(URI.create(TOKEN_ENDPOINT))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(tokenBody))
                    .build();

            HttpResponse<String> tokenRes = http.send(tokenReq, HttpResponse.BodyHandlers.ofString());
            if (tokenRes.statusCode() != 200) {
                redirectLogin(request, response, "Échec de l'échange de token Google");
                return;
            }

            JsonObject tokenJson = Json.createReader(
                    new java.io.StringReader(tokenRes.body())).readObject();
            String accessToken = tokenJson.getString("access_token");

            // 2) Profil utilisateur
            HttpRequest infoReq = HttpRequest.newBuilder(URI.create(USERINFO_ENDPOINT))
                    .timeout(Duration.ofSeconds(15))
                    .header("Authorization", "Bearer " + accessToken)
                    .GET().build();

            HttpResponse<String> infoRes = http.send(infoReq, HttpResponse.BodyHandlers.ofString());
            if (infoRes.statusCode() != 200) {
                redirectLogin(request, response, "Impossible de récupérer le profil Google");
                return;
            }

            JsonObject profile = Json.createReader(
                    new java.io.StringReader(infoRes.body())).readObject();

            String googleId = profile.getString("sub", null);
            String email = profile.getString("email", null);
            String name = profile.getString("name", email != null ? email : "Joueur");

            if (googleId == null || email == null) {
                redirectLogin(request, response, "Profil Google incomplet");
                return;
            }

            // Claim email_verified : sans lui, l'email ne sert pas à lier
            // un compte existant (audit m28).
            boolean emailVerifie = profile.containsKey("email_verified")
                    && profile.get("email_verified").getValueType()
                            == jakarta.json.JsonValue.ValueType.TRUE;

            // 3) Login ou création du compte (transactionnel dans AuthService)
            User user = authService.loginOrRegisterWithGoogle(googleId, email, name, emailVerifie);

            // Anti session-fixation : nouvel ID de session après login OAuth
            request.changeSessionId();
            session.setAttribute(AuthFilter.SESSION_USER, SessionUser.from(user));
            utilisateurSession.connecter(user);
            // Enregistrement pour l'authentification des WebSockets (/ws/*)
            WsAuth.connecter(session, user);
            session.setAttribute("userLanguage",
                    session.getAttribute("userLanguage") != null
                            ? session.getAttribute("userLanguage") : "fr");

            response.sendRedirect(request.getContextPath() + "/home");

        } catch (Exception e) {
            LOG.log(Level.WARNING, "Erreur connexion Google", e);
            redirectLogin(request, response, "Erreur lors de la connexion Google");
        }
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------
    private String getRedirectUri(HttpServletRequest request) {
        String configured = System.getProperty("google.redirect.uri", "");
        if (!configured.isBlank()) {
            return configured;
        }
        // Fallback : construit depuis la requête
        String scheme = request.getScheme();
        String host = request.getServerName();
        int port = request.getServerPort();
        String ctx = request.getContextPath();
        String portPart = (port == 80 || port == 443) ? "" : ":" + port;
        return scheme + "://" + host + portPart + ctx + "/login/google/callback";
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
