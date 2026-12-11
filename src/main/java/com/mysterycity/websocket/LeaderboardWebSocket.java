package com.mysterycity.websocket;

import com.mysterycity.entity.User;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.json.Json;
import jakarta.json.JsonArrayBuilder;
import jakarta.websocket.*;
import jakarta.websocket.server.ServerEndpoint;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

/**
 * WebSocket de classement global — BK-16.
 * Endpoint : /ws/leaderboard
 * Diffuse le top 10 (pseudo, XP, niveau — RG07) à chaque gain d'XP.
 */
@ApplicationScoped
@ServerEndpoint("/ws/leaderboard")
public class LeaderboardWebSocket {

    private static final Set<Session> SESSIONS = new CopyOnWriteArraySet<>();

    @OnOpen
    public void onOpen(Session session) {
        SESSIONS.add(session);
    }

    @OnClose
    public void onClose(Session session) {
        SESSIONS.remove(session);
    }

    @OnError
    public void onError(Session session, Throwable error) {
        SESSIONS.remove(session);
    }

    /**
     * Diffuse le classement courant à tous les clients connectés.
     * Appelé par UserService.addXp à chaque gain d'XP.
     * @param top Liste des meilleurs utilisateurs (UserDAO.findTopByTotalXp)
     */
    public static void diffuserClassement(List<User> top) {
        if (SESSIONS.isEmpty()) return;

        JsonArrayBuilder classement = Json.createArrayBuilder();
        int rang = 1;
        for (User u : top) {
            classement.add(Json.createObjectBuilder()
                    .add("rang", rang++)
                    .add("pseudo", u.getUsername() != null ? u.getUsername() : "")
                    .add("xp", u.getTotalXp() != null ? u.getTotalXp() : 0)
                    .add("niveau", u.getLevel() != null ? u.getLevel() : 1)
                    .build());
        }

        String json = Json.createObjectBuilder()
                .add("type", "leaderboard")
                .add("classement", classement)
                .build()
                .toString();

        for (Session s : SESSIONS) {
            if (s.isOpen()) {
                s.getAsyncRemote().sendText(json);
            }
        }
    }
}
