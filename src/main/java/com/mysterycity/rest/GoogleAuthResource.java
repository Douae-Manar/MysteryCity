package com.mysterycity.rest;

import com.mysterycity.bean.SessionUser;
import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.config.EnvConfig;
import com.mysterycity.entity.User;
import com.mysterycity.security.WsAuth;
import com.mysterycity.service.UserService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.json.Json;
import jakarta.json.JsonObject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Properties;

@RequestScoped
@Path("/auth/oauth")
@Produces(MediaType.APPLICATION_JSON)
public class GoogleAuthResource {

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10)).build();

    @Inject
    private UserService userService;

    @Inject
    private UtilisateurSession utilisateurSession;

    @Context
    private HttpServletRequest httpRequest;

    // Redirige vers fournisseur
    @GET
    @Path("/{provider}")
    public Response versFournisseur(@PathParam("provider") String provider) {
        if (!"google".equalsIgnoreCase(provider)) {
            throw new NotFoundException("Fournisseur OAuth inconnu : " + provider);
        }
        // État anti-CSRF
        String stateGenere = java.util.UUID.randomUUID().toString().replace("-", "");
        httpRequest.getSession().setAttribute("oauth_state", stateGenere);

        String url = "https://accounts.google.com/o/oauth2/v2/auth"
                + "?client_id=" + encoder(cfg("google.client.id", null))
                + "&redirect_uri=" + encoder(cfg("google.redirect.uri", null))
                + "&response_type=code"
                + "&scope=" + encoder(cfg("google.scope", "openid email profile"))
                + "&state=" + stateGenere;
        return Response.status(Response.Status.FOUND).header("Location", url).build();
    }

    // Callback OAuth
    @GET
    @Path("/{provider}/callback")
    public Response callback(@PathParam("provider") String provider,
                             @QueryParam("code") String code,
                             @QueryParam("state") String state,
                             @QueryParam("error") String error) {
        if (!"google".equalsIgnoreCase(provider)) {
            throw new NotFoundException("Fournisseur OAuth inconnu : " + provider);
        }
        String frontend = cfg("app.frontend.url", "http://localhost:3000");
        if (error != null || code == null) {
            return rediriger(frontend + "/login?error=oauth_refuse");
        }
        // Vérification anti-CSRF du state
        Object stateSession = httpRequest.getSession().getAttribute("oauth_state");
        if (stateSession == null || !stateSession.equals(state)) {
            return rediriger(frontend + "/login?error=oauth_state");
        }
        httpRequest.getSession().removeAttribute("oauth_state");

        try {
            String accessToken = echangerCode(code);
            JsonObject infos = infosUtilisateur(accessToken);
            String email = infos.getString("email", null);
            String sub = infos.getString("sub", null);
            if (email == null || sub == null) {
                return rediriger(frontend + "/login?error=oauth_infos");
            }
            boolean emailVerifie = infos.containsKey("email_verified")
                    && infos.get("email_verified").getValueType()
                            == jakarta.json.JsonValue.ValueType.TRUE;

            String nom = infos.getString("name", null);
            User user = userService.authentifierOuCreerOAuth(email, sub, nom, "GOOGLE", emailVerifie);

            // Même sécurisation que login
            jakarta.servlet.http.HttpSession session = httpRequest.getSession();
            utilisateurSession.connecter(user);
            // Session partagée JSP
            session.setAttribute(SessionUser.SESSION_ATTRIBUTE,
                                 SessionUser.from(user));
            httpRequest.changeSessionId();
            session.setAttribute("role", user.getRole());
            // Enregistre pour WebSocket
            WsAuth.connecter(session, user);
            return rediriger(frontend + "/");
        } catch (Exception e) {
            return rediriger(frontend + "/login?error=oauth_echec");
        }
    }

    // Échange le code OAuth
    private String echangerCode(String code) throws Exception {
        String corps = "grant_type=authorization_code"
                + "&code=" + encoder(code)
                + "&client_id=" + encoder(cfg("google.client.id", null))
                + "&client_secret=" + encoder(cfg("google.client.secret", null))
                + "&redirect_uri=" + encoder(cfg("google.redirect.uri", null));
        HttpRequest requete = HttpRequest.newBuilder(URI.create("https://oauth2.googleapis.com/token"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(corps)).build();
        JsonObject reponse = Json.createReader(lire(requete)).readObject();
        return reponse.getString("access_token");
    }

    // Infos utilisateur OAuth
    private JsonObject infosUtilisateur(String accessToken) throws Exception {
        HttpRequest requete = HttpRequest.newBuilder(
                URI.create("https://openidconnect.googleapis.com/v1/userinfo"))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + accessToken)
                .GET().build();
        return Json.createReader(lire(requete)).readObject();
    }

    // Lit la réponse HTTP
    private InputStream lire(HttpRequest requete) throws Exception {
        HttpResponse<InputStream> reponse = HTTP.send(requete, HttpResponse.BodyHandlers.ofInputStream());
        if (reponse.statusCode() != 200) {
            throw new IllegalStateException("Google a répondu " + reponse.statusCode());
        }
        return reponse.body();
    }

    private Properties configCache;

    // Charge la config OAuth
    private Properties chargerConfig() {
        if (configCache != null) return configCache;
        Properties props = new Properties();
        try (InputStream is = getClass().getClassLoader().getResourceAsStream("oauth.properties")) {
            if (is != null) props.load(is); // absent → les variables d'env suffisent
        } catch (Exception ignored) {
            // Config illisible: variables d'env
        }
        configCache = props;
        return props;
    }

    // Config ou défaut
    private String cfg(String cle, String defaut) {
        return EnvConfig.get(chargerConfig(), cle, defaut);
    }

    // Redirection frontend
    private Response rediriger(String url) {
        return Response.status(Response.Status.FOUND).header("Location", url).build();
    }

    // Encode en URL
    private static String encoder(String valeur) {
        return URLEncoder.encode(valeur, StandardCharsets.UTF_8);
    }
}

