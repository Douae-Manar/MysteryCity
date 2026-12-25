package com.mysterycity.security;

import com.mysterycity.bean.UtilisateurSession;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Filtre d'authentification pour toutes les routes /api/**.
 * Vérifie que l'utilisateur est authentifié via le bean de session CDI
 * UtilisateurSession (cookie JSESSIONID), conformément au TP3.
 */
@WebFilter(urlPatterns = "/api/*")
public class AuthFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String uri = httpRequest.getRequestURI();
        String method = httpRequest.getMethod();

        // Chemin relatif à /api : la whitelist porte sur des segments
        // explicites, jamais sur des sous-chaînes de l'URI complète.
        int idx = uri.indexOf("/api/");
        String apiPath = idx >= 0 ? uri.substring(idx + 5) : uri;

        // Routes publiques : health, toute l'API /auth/*, notifications
        // système en GET (la page /notifications est publique), GET
        // /leaderboard (classement visible par les visiteurs ; /rank et
        // /around exigent la session dans la ressource elle-même),
        // OPTIONS (CORS)
        boolean publique = method.equals("OPTIONS")
                || apiPath.equals("health")
                || apiPath.startsWith("auth/")
                || (method.equals("GET") && apiPath.equals("notifications"))
                || (method.equals("GET") && apiPath.equals("leaderboard"));
        if (publique) {
            chain.doFilter(request, response);
            return;
        }

        if (!estAuthentifie()) {
            httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            httpResponse.setContentType("application/json");
            httpResponse.getWriter().write("{\"error\": \"Non authentifié\"}");
            return;
        }

        chain.doFilter(request, response);
    }

    /**
     * Vérifie la session via le bean CDI UtilisateurSession.
     * En l'absence de session HTTP active, le bean n'est pas résolvable → non connecté.
     */
    private boolean estAuthentifie() {
        try {
            return CDI.current().select(UtilisateurSession.class).get().estConnecte();
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public void destroy() {
    }
}
