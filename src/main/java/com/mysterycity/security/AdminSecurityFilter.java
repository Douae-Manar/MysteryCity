package com.mysterycity.security;

import com.mysterycity.bean.UtilisateurSession;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Filtre de sécurité pour les endpoints admin.
 * Vérifie que l'utilisateur connecté a le rôle ADMIN en session
 * (rôle stocké dans UtilisateurSession, vérifié à chaque requête /api/admin/*).
 */
@WebFilter(urlPatterns = "/api/admin/*")
public class AdminSecurityFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        UtilisateurSession session = sessionUtilisateur();
        if (session == null || !session.estConnecte()) {
            httpResponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            httpResponse.setContentType("application/json");
            httpResponse.getWriter().write("{\"error\": \"Non authentifié\"}");
            return;
        }
        if (!session.estAdmin()) {
            httpResponse.setStatus(HttpServletResponse.SC_FORBIDDEN);
            httpResponse.setContentType("application/json");
            httpResponse.getWriter().write("{\"error\": \"Accès non autorisé : rôle ADMIN requis\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    private UtilisateurSession sessionUtilisateur() {
        try {
            return CDI.current().select(UtilisateurSession.class).get();
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public void destroy() {
    }
}
