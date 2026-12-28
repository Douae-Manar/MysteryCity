package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "chat_messages", indexes = {
        @Index(name = "idx_chat_session", columnList = "session_code, id")
})
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_code", nullable = false, length = 100)
    private String sessionCode;

    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false, length = 100)
    private String pseudo;

    @Column(nullable = false, length = 600)
    private String text;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public ChatMessage() {
    }

    public ChatMessage(String sessionCode, Long userId, String pseudo, String text) {
        this.sessionCode = sessionCode;
        this.userId = userId;
        this.pseudo = pseudo;
        this.text = text;
    }

    // Retourne ID
    public Long getId() { return id; }
    // Définit ID
    public void setId(Long id) { this.id = id; }
    // Retourne session code
    public String getSessionCode() { return sessionCode; }
    // Définit session code
    public void setSessionCode(String sessionCode) { this.sessionCode = sessionCode; }
    // Retourne utilisateur ID
    public Long getUserId() { return userId; }
    // Définit utilisateur ID
    public void setUserId(Long userId) { this.userId = userId; }
    // Retourne pseudo
    public String getPseudo() { return pseudo; }
    // Définit pseudo
    public void setPseudo(String pseudo) { this.pseudo = pseudo; }
    // Retourne texte
    public String getText() { return text; }
    // Définit texte
    public void setText(String text) { this.text = text; }
    // Retourne créé à
    public LocalDateTime getCreatedAt() { return createdAt; }
    // Définit créé à
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
