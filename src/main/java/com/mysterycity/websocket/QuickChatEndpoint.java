package com.mysterycity.websocket;

import jakarta.websocket.*;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ServerEndpoint("/ws/quickchat/{roomCode}")
public class QuickChatEndpoint {
    private static Map<String, Map<String, Session>> rooms = new ConcurrentHashMap<>();

    // Messages rapides prédéfinis
    private static final String[] QUICK_MESSAGES = {
        "J'ai un indice !",
        "Votez contre lui",
        "Attention au piège !",
        "Bien joué !",
        "Je suis sûr de moi",
        "Attendez..."
    };

    @OnOpen
    public void onOpen(Session session, @PathParam("roomCode") String roomCode) {
        rooms.computeIfAbsent(roomCode, k -> new ConcurrentHashMap<>()).put(session.getId(), session);
    }

    @OnMessage
    public void onMessage(String messageIndex, Session session, @PathParam("roomCode") String roomCode) {
        try {
            int index = Integer.parseInt(messageIndex);
            if (index >= 0 && index < QUICK_MESSAGES.length) {
                broadcastQuickMessage(roomCode, QUICK_MESSAGES[index]);
            }
        } catch (NumberFormatException e) {
            // Message libre
            broadcastQuickMessage(roomCode, messageIndex);
        }
    }

    @OnClose
    public void onClose(Session session, @PathParam("roomCode") String roomCode) {
        Map<String, Session> room = rooms.get(roomCode);
        if (room != null) {
            room.remove(session.getId());
            if (room.isEmpty()) {
                rooms.remove(roomCode);
            }
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        error.printStackTrace();
    }

    private void broadcastQuickMessage(String roomCode, String message) {
        Map<String, Session> room = rooms.get(roomCode);
        if (room != null) {
            room.values().forEach(session -> {
                try {
                    session.getBasicRemote().sendText("QUICK:" + message);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            });
        }
    }
}
