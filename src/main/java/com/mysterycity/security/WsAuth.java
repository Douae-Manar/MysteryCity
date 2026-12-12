package com.mysterycity.security;

import com.mysterycity.entity.User;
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
 *
 * CLUSTER : la voie principale est l'attribut "userId" de la session HTTP
 * (posée par connecter()), lue directement au handshake WebSocket via
 * HandshakeRequest.getHttpSession(). Les prérequis cluster sont en place :
 * l'entité User n'est plus stockée en session (DTO SessionUser Serializable)
 * et <distributable/> est activé dans web.xml — avec standalone-ha.xml les
 * sessions sont répliquées via Infinispan. La map locale USER_PAR_SESSION
 * reste le fallback mono-instance (cookie→sessionId sans getHttpSession).
 */
@WebListener
public class WsAuth implements HttpSessionListener {

    private static final Map<String, Long> USER_PAR_SESSION = new ConcurrentHashMap<>();

    /**
     * Lit le userId depuis les attributs de la session HTTP — voie
     * cluster-safe : si les sessions sont répliquées (Infinispan),
     * l'attribut est accessible depuis n'importe quel nœud.
     * @param session La session HTTP du handshake (peut être null)
     * @return Le userId ou null
     */
    public static Long userIdDepuisSessionHttp(jakarta.servlet.http.HttpSession session) {
        if (session == null) return null;
        Object uid = session.getAttribute("userId");
        return uid instanceof Long id ? id : null;
    }

    /**
     * À appeler juste après session.setAttribute("userId", ...) au login.
     */
    public static void enregistrer(HttpSession session) {
        Object uid = session.getAttribute("userId");
        if (uid instanceof Long id) {
            USER_PAR_SESSION.put(session.getId(), id);
        }
    }

    /**
     * Enregistre la session pour l'authentification WebSocket.
     * À appeler par TOUS les chemins de login (servlet, REST, OAuth) après
     * le changement d'ID de session (anti session-fixation).
     */
    public static void connecter(HttpSession session, User user) {
        session.setAttribute("userId", user.getId());
        enregistrer(session);
    }

    /** userId authentifié pour un header Cookie HTTP, ou null si absent/inconnu. */
    public static Long userIdDepuisCookie(String cookieHeader) {
        if (cookieHeader == null) return null;
        for (String cookie : cookieHeader.split(";")) {
            String[] kv = cookie.trim().split("=", 2);
            if (kv.length == 2 && "JSESSIONID".equals(kv[0].trim())) {
                String id = kv[1].trim().replace("\"", "");
                // Match exact d'abord (cas courant, O(1))
                Long userId = USER_PAR_SESSION.get(id);
                if (userId != null) return userId;
                // Undertow suffixe le JSESSIONID du cookie (id.worker) pour la
                // répartition de charge : on retire le dernier suffixe.
                int point = id.lastIndexOf('.');
                if (point > 0) {
                    userId = USER_PAR_SESSION.get(id.substring(0, point));
                    if (userId != null) return userId;
                }
                // Filet de sécurité : comparaison préfixe (cas multi-suffixes)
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
