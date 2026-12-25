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
        // Le rôle est revérifié en base à chaque requête : un admin rétrogradé
        // ou désactivé perd l'accès immédiatement (le bean de session garde
        // le rôle capturé au login — trop périssable pour de l'autorisation).
        if (!estAdminEnBase(session)) {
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

    /** Rôle ADMIN revérifié en base (actif + rôle courant, pas celui du login). */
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

    @Override
    public void destroy() {
    }
}
