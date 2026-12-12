package com.mysterycity.websocket;

import jakarta.websocket.*;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ServerEndpoint("/ws/chat/{roomCode}")
public class GameChatEndpoint {
    private static Map<String, Map<String, Session>> rooms = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(Session session, @PathParam("roomCode") String roomCode) {
        rooms.computeIfAbsent(roomCode, k -> new ConcurrentHashMap<>()).put(session.getId(), session);
        broadcastToRoom(roomCode, "System", "Un joueur a rejoint le salon.");
    }

    @OnMessage
    public void onMessage(String message, Session session, @PathParam("roomCode") String roomCode) {
        broadcastToRoom(roomCode, "Player", message);
    }

    @OnClose
    public void onClose(Session session, @PathParam("roomCode") String roomCode) {
        Map<String, Session> room = rooms.get(roomCode);
        if (room != null) {
            room.remove(session.getId());
            if (room.isEmpty()) {
                rooms.remove(roomCode);
            } else {
                broadcastToRoom(roomCode, "System", "Un joueur a quitté le salon.");
            }
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        error.printStackTrace();
    }

    private void broadcastToRoom(String roomCode, String sender, String message) {
        Map<String, Session> room = rooms.get(roomCode);
        if (room != null) {
            room.values().forEach(session -> {
                try {
                    session.getBasicRemote().sendText(sender + ": " + message);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            });
        }
    }
}
