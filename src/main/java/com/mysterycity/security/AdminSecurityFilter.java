package com.mysterycity.security;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.User;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

@WebFilter(urlPatterns = "/api/admin/*")
public class AdminSecurityFilter implements Filter {

    // Initialise
    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
    }

    // Vérifie droit admin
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
        if (!estAdminEnBase(session)) {
            httpResponse.setStatus(HttpServletResponse.SC_FORBIDDEN);
            httpResponse.setContentType("application/json");
            httpResponse.getWriter().write("{\"error\": \"Accès non autorisé : rôle ADMIN requis\"}");
            return;
        }
        chain.doFilter(request, response);
    }

    // Session utilisateur
    private UtilisateurSession sessionUtilisateur() {
        try {
            return CDI.current().select(UtilisateurSession.class).get();
        } catch (Exception e) {
            return null;
        }
    }

    // Admin en base
    private boolean estAdminEnBase(UtilisateurSession session) {
        try {
            Long id = session.getIdUtilisateur();
            if (id == null) return false;
            return CDI.current().select(UserDAO.class).get().findById(id)
                    .map(u -> Boolean.TRUE.equals(u.getActive())
                            && u.getRole() == User.UserRole.ADMIN)
                    .orElse(false);
        } catch (Exception e) {
            return false;
        }
    }

    // Détruit
    @Override
    public void destroy() {
    }
}
