package com.mysterycity.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.annotation.WebInitParam;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Set;

/**
 * ============================================================================
 * AuthFilter — Protège toutes les pages privées (sauf /login, /register,
 * /assets et la page d'accueil publique).
 * ============================================================================
 * Référence cahier des charges §12 (Filtres — AuthFilter) et scénario SC04
 * (page privée sans connexion => redirection vers /login).
 *
 * Cours Partie 1 (Servlets) + Partie 4 (Sessions/Sécurité) :
 *   - Un Filter Jakarta implémente javax.servlet.Filter (jakarta.servlet.Filter).
 *   - La méthode doFilter(request, response, chain) est appelée AVANT chaque
 *     Servlet mappée. Elle décide soit :
 *       * de continuer (chain.doFilter) — la requête atteint la Servlet,
 *       * de court-circuiter (redirection, sendError).
 *
 * Annotation @WebFilter (cours Partie 1) : déclare le filtre sans XML.
 *   - urlPatterns = "/*"  => intercepte TOUTES les URLs.
 *   - On laisse passer les URLs publiques (login, register, assets, index).
 *
 * Sécurité (cours Partie 4) :
 *   - On regarde si l'attribut "loggedUser" existe dans la session.
 *   - Si non, on redirige vers /login?error=auth_required.
 * ============================================================================
 */
// Le mapping /* est déclaré dans web.xml (ordre garanti : Encoding -> Auth -> Admin).
// On ne met PAS urlPatterns ici pour éviter un double mapping avec web.xml.
@WebFilter(filterName = "AuthFilter",
           initParams = { @WebInitParam(name = "excludedPaths", value = "/login,/register,/logout,/assets,/index.jsp,/api,/feedback,/notifications,/api/admin,/api/auth") })
public class AuthFilter implements Filter {

    /** Attribut de session qui contient l'utilisateur connecté (cahier §14.3) */
    public static final String SESSION_USER = "loggedUser";

    private Set<String> excludedPrefixes;

    @Override
    public void init(FilterConfig filterConfig) throws ServletException {
        // Charge les URLs publiques depuis le paramètre d'initialisation
        String param = filterConfig.getInitParameter("excludedPaths");
        if (param != null) {
            excludedPrefixes = Set.of(param.split(","));
        } else {
            excludedPrefixes = Set.of();
        }
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse resp, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest  request  = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) resp;

        String path = request.getRequestURI().substring(request.getContextPath().length());

        // (1) Laisse passer les URLs publiques
        if (isPublic(path)) {
            chain.doFilter(req, resp);
            return;
        }

        // (2) Vérifie la session (cours Partie 4 — HttpSession)
        HttpSession session = request.getSession(false);
        boolean isConnected = session != null && session.getAttribute(SESSION_USER) != null;

        if (!isConnected) {
            // SC04 : redirection vers /login avec un message d'erreur
            response.sendRedirect(request.getContextPath() + "/login?error=auth_required");
            return;
        }

        // (3) Tout est OK : on continue vers la Servlet
        chain.doFilter(req, resp);
    }

    /** Vrai si l'URL est publique (login, register, assets, accueil) */
    private boolean isPublic(String path) {
        if (path == null || path.isEmpty() || "/".equals(path)) return true;
        for (String prefix : excludedPrefixes) {
            String p = prefix.trim();
            // Segment entier uniquement : "/login" ne doit pas exclure "/loginxxx"
            if (path.equals(p) || path.startsWith(p + "/")) return true;
        }
        return false;
    }

    @Override
    public void destroy() { }
}
