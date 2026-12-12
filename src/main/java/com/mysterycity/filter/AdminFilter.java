package com.mysterycity.filter;

import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.User;
import jakarta.enterprise.inject.spi.CDI;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;

/**
 * ============================================================================
 * AdminFilter — Réserve les URLs /admin/* au rôle ADMIN.
 * ============================================================================
 * Référence cahier des charges §12 (Filtres — AdminFilter) et scénario SA06
 * (joueur qui tente d'accéder à /admin => erreur 403).
 *
 * On suppose que AuthFilter a déjà vérifié la connexion (il s'exécute avant).
 * Ici on vérifie uniquement le rôle.
 *
 * RG08 (cahier des charges) : « Seul l'administrateur peut créer, modifier
 * ou supprimer des défis et des questions. »
 * ============================================================================
 */
// Le mapping /admin/* est déclaré dans web.xml.
// On ne met PAS urlPatterns ici pour éviter un double mapping avec web.xml.
@WebFilter(filterName = "AdminFilter")
public class AdminFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        // Rien à initialiser
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse resp, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest  request  = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) resp;

        HttpSession session = request.getSession(false);

        // Sécurité défensive : AuthFilter devrait déjà avoir vérifié la connexion
        if (session == null || session.getAttribute(AuthFilter.SESSION_USER) == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Connexion requise");
            return;
        }

        // L'attribut contient un SessionUser (DTO Serializable, voir AuthFilter)
        // ou une entité User legacy d'avant le refactor — les deux exposent getId().
        Object attr = session.getAttribute(AuthFilter.SESSION_USER);
        Long userId = attr instanceof com.mysterycity.bean.SessionUser s ? s.getId()
                : attr instanceof User u ? u.getId() : null;
        if (userId == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Connexion requise");
            return;
        }
        // RG08 + SA06 : rôle revérifié en base (le rôle en session date du
        // login — un admin rétrogradé ne doit pas garder l'accès).
        boolean admin = false;
        try {
            admin = CDI.current().select(UserDAO.class).get().findById(userId)
                    .map(u -> Boolean.TRUE.equals(u.getActive()) && u.isAdmin())
                    .orElse(false);
        } catch (Exception e) {
            admin = false; // en cas de doute, on refuse
        }
        if (!admin) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                                "Accès réservé aux administrateurs");
            return;
        }

        // OK : on continue
        chain.doFilter(req, resp);
    }

    @Override
    public void destroy() { }
}
