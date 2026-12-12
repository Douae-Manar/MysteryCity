package com.mysterycity.websocket;

import com.mysterycity.security.WsAuth;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.websocket.*;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import jakarta.websocket.server.ServerEndpointConfig;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Endpoint WebSocket /ws/notifications/{userId} — notifications temps réel.
 * Le client se connecte après login ; chaque notification créée côté serveur
 * (XP, niveau, déblocage, invitation…) est poussée instantanément.
 * Le userId du chemin est vérifié contre la session HTTP (WsAuth) : un client
 * ne peut pas écouter les notifications d'un autre joueur.
 */
@ServerEndpoint(value = "/ws/notifications/{userId}", configurator = NotificationWebSocket.Configurateur.class)
public class NotificationWebSocket {

    private static final Jsonb JSONB = JsonbBuilder.create();
    private static final Logger LOG = Logger.getLogger(NotificationWebSocket.class.getName());
    private static final Map<Long, Set<Session>> SESSIONS = new ConcurrentHashMap<>();

    /** Authentifie le handshake via la session HTTP (comme /ws/rooms). */
    public static class Configurateur extends ServerEndpointConfig.Configurator {
        @Override
        public void modifyHandshake(ServerEndpointConfig config, HandshakeRequest request,
                                    HandshakeResponse response) {
            // Voie principale : attribut "userId" de la session HTTP
            // (répliquée en cluster via Infinispan). Fallback : cookie
            // JSESSIONID → map locale WsAuth (mono-instance).
            Long userId = WsAuth.userIdDepuisSessionHttp(
                    request.getHttpSession() instanceof jakarta.servlet.http.HttpSession http
                            ? http : null);
            if (userId == null) {
                userId = WsAuth.userIdDepuisHeaders(request.getHeaders());
            }
            if (userId != null) {
                config.getUserProperties().put("userId", userId);
            }
        }
    }

    @OnOpen
    public void onOpen(Session session, EndpointConfig config, @PathParam("userId") Long userId) {
        // Le userId du chemin doit correspondre à la session authentifiée
        Long userIdSession = (Long) config.getUserProperties().get("userId");
        if (userIdSession == null || !userIdSession.equals(userId)) {
            try {
                session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "non_authentifie"));
            } catch (Exception ignored) { }
            return;
        }
        SESSIONS.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    @OnMessage
    public void onMessage(String message, Session session) {
        // Canal unidirectionnel serveur → client : les messages client sont ignorés
    }

    @OnClose
    public void onClose(Session session, @PathParam("userId") Long userId) {
        Set<Session> sessions = SESSIONS.get(userId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) SESSIONS.remove(userId);
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        LOG.log(Level.WARNING, "Erreur WebSocket notifications", error);
    }

    /**
     * Pousse une notification à tous les onglets connectés d'un utilisateur.
     * Appelé par NotificationService à chaque création de notification.
     * CLUSTER : publié sur le topic JMS wsEvents — chaque nœud livre à ses
     * sessions locales du userId (la notification peut être créée sur un
     * nœud différent de celui qui héberge la connexion WS du joueur).
     */
    public static void diffuser(Long userId, Map<String, Object> notification) {
        diffuserJson(userId, JSONB.toJson(notification));
    }

    private static void diffuserJson(Long userId, String json) {
        WsEventBus bus = WsEventBus.get();
        if (bus != null) {
            bus.publier("notification", String.valueOf(userId), json);
        } else {
            diffuserLocal(userId, json);
        }
    }

    /** Livraison LOCALE : sessions de ce nœud pour ce userId. */
    public static void diffuserLocal(Long userId, String json) {
        Set<Session> sessions = SESSIONS.get(userId);
        if (sessions == null) return;
        sessions.removeIf(s -> !s.isOpen());
        for (Session s : sessions) {
            try {
                s.getAsyncRemote().sendText(json);
            } catch (Exception ignored) {
            }
        }
    }
}
