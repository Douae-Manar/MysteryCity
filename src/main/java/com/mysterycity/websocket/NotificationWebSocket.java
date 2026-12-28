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

@ServerEndpoint(value = "/ws/notifications/{userId}", configurator = NotificationWebSocket.Configurateur.class)
public class NotificationWebSocket {

    private static final Jsonb JSONB = JsonbBuilder.create();
    private static final Logger LOG = Logger.getLogger(NotificationWebSocket.class.getName());
    private static final Map<Long, Set<Session>> SESSIONS = new ConcurrentHashMap<>();

    public static class Configurateur extends ServerEndpointConfig.Configurator {
        // Authentifie connexion
        @Override
        public void modifyHandshake(ServerEndpointConfig config, HandshakeRequest request,
                                    HandshakeResponse response) {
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

    // Ouvre connexion
    @OnOpen
    public void onOpen(Session session, EndpointConfig config, @PathParam("userId") Long userId) {
        // userId = session
        Long userIdSession = (Long) config.getUserProperties().get("userId");
        if (userIdSession == null || !userIdSession.equals(userId)) {
            try {
                session.close(new CloseReason(CloseReason.CloseCodes.VIOLATED_POLICY, "non_authentifie"));
            } catch (Exception ignored) { }
            return;
        }
        SESSIONS.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(session);
    }

    // Reçoit message
    @OnMessage
    public void onMessage(String message, Session session) {
        // Unidirectionnel
    }

    // Ferme connexion
    @OnClose
    public void onClose(Session session, @PathParam("userId") Long userId) {
        Set<Session> sessions = SESSIONS.get(userId);
        if (sessions != null) {
            sessions.remove(session);
            if (sessions.isEmpty()) SESSIONS.remove(userId);
        }
    }

    // Gère erreur
    @OnError
    public void onError(Session session, Throwable error) {
        LOG.log(Level.WARNING, "Erreur WebSocket notifications", error);
    }

    // Diffuse notification
    public static void diffuser(Long userId, Map<String, Object> notification) {
        diffuserJson(userId, JSONB.toJson(notification));
    }

    // Diffuse JSON
    private static void diffuserJson(Long userId, String json) {
        WsEventBus bus = WsEventBus.get();
        if (bus != null) {
            bus.publier("notification", String.valueOf(userId), json);
        } else {
            diffuserLocal(userId, json);
        }
    }

    // Diffuse localement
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

