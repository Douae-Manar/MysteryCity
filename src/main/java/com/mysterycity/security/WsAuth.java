package com.mysterycity.security;

import jakarta.servlet.annotation.WebListener;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Registre session HTTP → userId pour authentifier les WebSockets.
 * Le handshake WS porte le cookie JSESSIONID : on vérifie côté serveur que
 * la session existe et qu'elle appartient au userId revendiqué. Le client
 * ne peut plus usurper un autre joueur via le paramètre userId de l'URL.
 * Le nettoyage est automatique à la destruction/expiration de la session.
 */
@WebListener
public class WsAuth implements HttpSessionListener {

    private static final Map<String, Long> USER_PAR_SESSION = new ConcurrentHashMap<>();

    /** À appeler juste après session.setAttribute("userId", ...) au login. */
    public static void enregistrer(HttpSession session) {
        Object uid = session.getAttribute("userId");
        if (uid instanceof Long id) {
            USER_PAR_SESSION.put(session.getId(), id);
        }
    }

    /** userId authentifié pour un header Cookie HTTP, ou null si absent/inconnu. */
    public static Long userIdDepuisCookie(String cookieHeader) {
        if (cookieHeader == null) return null;
        for (String cookie : cookieHeader.split(";")) {
            String[] kv = cookie.trim().split("=", 2);
            if (kv.length == 2 && "JSESSIONID".equals(kv[0].trim())) {
                String id = kv[1].trim().replace("\"", "");
                Long userId = USER_PAR_SESSION.get(id);
                if (userId != null) return userId;
                // Undertow suffixe le JSESSIONID du cookie (id.worker) pour la
                // répartition de charge : on compare alors le préfixe.
                for (Map.Entry<String, Long> e : USER_PAR_SESSION.entrySet()) {
                    if (id.startsWith(e.getKey() + ".")) return e.getValue();
                }
                return null;
            }
        }
        return null;
    }

    /** Extrait le userId authentifié des en-têtes d'un handshake WebSocket. */
    public static Long userIdDepuisHeaders(Map<String, List<String>> headers) {
        if (headers == null) return null;
        for (Map.Entry<String, List<String>> e : headers.entrySet()) {
            if ("cookie".equalsIgnoreCase(e.getKey()) && e.getValue() != null
                    && !e.getValue().isEmpty()) {
                return userIdDepuisCookie(e.getValue().get(0));
            }
        }
        return null;
    }

    @Override
    public void sessionCreated(HttpSessionEvent event) {
        // Le userId n'est posé qu'après login : rien à faire à la création.
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent event) {
        USER_PAR_SESSION.remove(event.getSession().getId());
    }
}
