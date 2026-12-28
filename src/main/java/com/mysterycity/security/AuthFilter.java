package com.mysterycity.security;

import com.mysterycity.bean.UtilisateurSession;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@WebFilter(urlPatterns = "/api/*")
public class AuthFilter implements Filter {

    // Initialise
    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
    }

    // Vérifie authentification
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        String uri = httpRequest.getRequestURI();
        String method = httpRequest.getMethod();

        int idx = uri.indexOf("/api/");
        String apiPath = idx >= 0 ? uri.substring(idx + 5) : uri;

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

    // Session authentifiée
    private boolean estAuthentifie() {
        try {
            return CDI.current().select(UtilisateurSession.class).get().estConnecte();
        } catch (Exception e) {
            return false;
        }
    }

    // Détruit
    @Override
    public void destroy() {
    }
}
