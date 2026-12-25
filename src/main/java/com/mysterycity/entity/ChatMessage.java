package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Message de chat public d'une salle multijoueur.
 * Persisté pour restaurer l'historique après reconnexion ou redémarrage
 * (l'historique mémoire HISTORIQUE_CHAT est un cache, pas la source).
 * Le chat privé des spectateurs (spectator_chat) n'est PAS persisté.
 */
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

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSessionCode() { return sessionCode; }
    public void setSessionCode(String sessionCode) { this.sessionCode = sessionCode; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getPseudo() { return pseudo; }
    public void setPseudo(String pseudo) { this.pseudo = pseudo; }
    public String getText() { return text; }
    public void setText(String text) { this.text = text; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
