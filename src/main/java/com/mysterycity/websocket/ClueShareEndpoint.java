package com.mysterycity.websocket;

import jakarta.websocket.*;
import jakarta.websocket.server.PathParam;
import jakarta.websocket.server.ServerEndpoint;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ServerEndpoint("/ws/clues/{roomCode}")
public class ClueShareEndpoint {
    private static Map<String, Map<String, Session>> rooms = new ConcurrentHashMap<>();

    @OnOpen
    public void onOpen(Session session, @PathParam("roomCode") String roomCode) {
        rooms.computeIfAbsent(roomCode, k -> new ConcurrentHashMap<>()).put(session.getId(), session);
    }

    @OnMessage
    public void onMessage(String clueData, Session session, @PathParam("roomCode") String roomCode) {
        // clueData format: "playerName|clueText|clueType"
        String[] parts = clueData.split("\\|");
        if (parts.length >= 2) {
            String playerName = parts[0];
            String clueText = parts[1];
            String clueType = parts.length > 2 ? parts[2] : "CLUE";
            broadcastClue(roomCode, playerName, clueText, clueType);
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

    private void broadcastClue(String roomCode, String playerName, String clueText, String clueType) {
        Map<String, Session> room = rooms.get(roomCode);
        if (room != null) {
            String message = String.format("CLUE:%s|%s|%s", playerName, clueText, clueType);
            room.values().forEach(session -> {
                try {
                    session.getBasicRemote().sendText(message);
                } catch (IOException e) {
                    e.printStackTrace();
                }
            });
        }
    }
}
