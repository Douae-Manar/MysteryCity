package com.mysterycity.security;

import com.mysterycity.entity.User;
import jakarta.servlet.annotation.WebListener;
import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@WebListener
public class WsAuth implements HttpSessionListener {

    private static final Map<String, Long> USER_PAR_SESSION = new ConcurrentHashMap<>();

    // UserId depuis session HTTP
    public static Long userIdDepuisSessionHttp(jakarta.servlet.http.HttpSession session) {
        if (session == null) return null;
        Object uid = session.getAttribute("userId");
        return uid instanceof Long id ? id : null;
    }

    // Enregistre mapping
    public static void enregistrer(HttpSession session) {
        Object uid = session.getAttribute("userId");
        if (uid instanceof Long id) {
            USER_PAR_SESSION.put(session.getId(), id);
        }
    }

    // Connecte session
    public static void connecter(HttpSession session, User user) {
        session.setAttribute("userId", user.getId());
        enregistrer(session);
    }

    // UserId depuis cookie
    public static Long userIdDepuisCookie(String cookieHeader) {
        if (cookieHeader == null) return null;
        for (String cookie : cookieHeader.split(";")) {
            String[] kv = cookie.trim().split("=", 2);
            if (kv.length == 2 && "JSESSIONID".equals(kv[0].trim())) {
                String id = kv[1].trim().replace("\"", "");
                // Match exact d'abord (cas courant, O(1))
                Long userId = USER_PAR_SESSION.get(id);
                if (userId != null) return userId;
                int point = id.lastIndexOf('.');
                if (point > 0) {
                    userId = USER_PAR_SESSION.get(id.substring(0, point));
                    if (userId != null) return userId;
                }
                // Comparaison préfixe
                for (Map.Entry<String, Long> e : USER_PAR_SESSION.entrySet()) {
                    if (id.startsWith(e.getKey() + ".")) return e.getValue();
                }
                return null;
            }
        }
        return null;
    }

    // UserId depuis headers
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

    // Nouvelle session
    @Override
    public void sessionCreated(HttpSessionEvent event) {
        // userId posé au login
    }

    // Session détruite
    @Override
    public void sessionDestroyed(HttpSessionEvent event) {
        USER_PAR_SESSION.remove(event.getSession().getId());
    }
}

