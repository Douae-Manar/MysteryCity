package com.mysterycity.servlet;

import com.mysterycity.entity.User;
import com.mysterycity.entity.Challenge;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/**
 * ============================================================================
 * ServletHelper — Méthodes utilitaires communes à toutes les Servlets.
 * ============================================================================
 * Factorise les opérations répétitives :
 *   - récupérer l'utilisateur connecté depuis la session
 *   - vérifier qu'un paramètre est présent et non vide
 *   - parser un paramètre en Long ou int avec gestion d'erreur
 *
 * Ces méthodes sont static car elles n'ont pas d'état et sont utilisées
 * ponctuellement par les Servlets.
 * ============================================================================
 */
public final class ServletHelper {

    private ServletHelper() { }  // pas d'instanciation

    /**
     * Récupère l'utilisateur connecté depuis la session.
     * Renvoie null si non connecté (l'AuthFilter devrait déjà empêcher cela,
     * mais on reste défensif).
     */
    public static User getLoggedUser(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return null;
        Object o = session.getAttribute("loggedUser");
        return (o instanceof User) ? (User) o : null;
    }

    /**
     * Récupère un paramètre non vide (trim). Renvoie null si absent ou vide.
     */
    public static String getParam(HttpServletRequest request, String name) {
        String v = request.getParameter(name);
        if (v == null) return null;
        v = v.trim();
        return v.isEmpty() ? null : v;
    }

    /**
     * Parse un paramètre en Long. Renvoie null si invalide ou absent.
     */
    public static Long getParamAsLong(HttpServletRequest request, String name) {
        String v = getParam(request, name);
        if (v == null) return null;
        try {
            return Long.parseLong(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * Parse un paramètre en int. Renvoie defaultValue si invalide.
     */
    public static int getParamAsInt(HttpServletRequest request, String name, int defaultValue) {
        String v = getParam(request, name);
        if (v == null) return defaultValue;
        try {
            return Integer.parseInt(v);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * Recharge l'utilisateur connecté depuis la base de données et met à jour
     * la session HTTP afin que totalXp et level soient toujours synchronisés
     * immédiatement après chaque partie (évite les valeurs obsolètes en session).
     */
    public static User refreshLoggedUser(HttpServletRequest request, com.mysterycity.dao.UserDAO userDAO) {
        User sessionUser = getLoggedUser(request);
        if (sessionUser == null || sessionUser.getId() == null) {
            return null;
        }
        User fresh = userDAO.findById(sessionUser.getId()).orElse(sessionUser);
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.setAttribute(com.mysterycity.filter.AuthFilter.SESSION_USER, fresh);
        }
        return fresh;
    }

    /** Échappe une chaîne pour l'inclure proprement dans une réponse JSON. */
    public static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    /** Retourne le chemin servlet correspondant à un type de défi. */
    public static String routeForType(Challenge.ChallengeType type) {
        if (type == null) return "/challenges";
        return switch (type) {
            case QUIZ -> "/quiz";
            case MEMORY -> "/memory";
            case ENIGME -> "/logic";
            case TRAITOR -> "/traitor";
            case ESCAPE_ROOM -> "/escape";
        };
    }
}
