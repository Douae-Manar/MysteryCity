package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

/**
 * Entité représentant une notification pour un utilisateur.
 * Types de notifications: déblocages, invitations, XP gagné, etc.
 */
@Entity
@Table(name = "notifications")
@NamedQueries({
    @NamedQuery(name = "Notification.findAll", query = "SELECT n FROM Notification n"),
    @NamedQuery(name = "Notification.findById", query = "SELECT n FROM Notification n WHERE n.id = :id"),
    @NamedQuery(name = "Notification.findByUser", query = "SELECT n FROM Notification n WHERE n.user.id = :userId"),
    @NamedQuery(name = "Notification.findByType", query = "SELECT n FROM Notification n WHERE n.type = :type"),
    @NamedQuery(name = "Notification.findUnreadByUser", query = "SELECT n FROM Notification n WHERE n.user.id = :userId AND n.isRead = false ORDER BY n.createdAt DESC")
})
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private NotificationType type;

    @NotBlank(message = "Le titre de la notification est obligatoire")
    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String message;

    @Column(length = 500)
    private String actionUrl; // Lien vers l'action concernée

    @Column(nullable = false)
    private Boolean isRead = false;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Enum pour les types de notifications
    public enum NotificationType {
        LEVEL_UP,
        XP_GAINED,
        LOCATION_UNLOCKED,
        CHALLENGE_COMPLETED,
        GAME_INVITATION,
        GAME_STARTED,
        GAME_COMPLETED,
        NEW_HIGH_SCORE,
        ADMIN_MESSAGE,
        WELCOME,
        // Notifications automatiques du système (nouveau contenu, rang,
        // alertes admin) — PAS des annonces publiées par l'admin :
        // exclues de l'onglet Annonces, visibles dans la cloche.
        SYSTEM
    }

    // Constructeurs
    public Notification() {
        this.createdAt = LocalDateTime.now();
    }

    public Notification(User user, NotificationType type, String title) {
        this();
        this.user = user;
        this.type = type;
        this.title = title;
    }

    public Notification(User user, NotificationType type, String title, String message) {
        this(user, type, title);
        this.message = message;
    }

    public Notification(User user, NotificationType type, String title, String message, String actionUrl) {
        this(user, type, title, message);
        this.actionUrl = actionUrl;
    }

    /**
     * Marque la notification comme lue.
     */
    public void markAsRead() {
        this.isRead = true;
        this.readAt = LocalDateTime.now();
    }

    /**
     * Marque la notification comme non lue.
     */
    public void markAsUnread() {
        this.isRead = false;
        this.readAt = null;
    }

    // Getters et Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public NotificationType getType() {
        return type;
    }

    public void setType(NotificationType type) {
        this.type = type;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public String getActionUrl() {
        return actionUrl;
    }

    public void setActionUrl(String actionUrl) {
        this.actionUrl = actionUrl;
    }

    public Boolean getIsRead() {
        return isRead;
    }

    public void setIsRead(Boolean isRead) {
        this.isRead = isRead;
    }

    public LocalDateTime getReadAt() {
        return readAt;
    }

    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return "Notification{" +
                "id=" + id +
                ", type=" + type +
                ", title='" + title + '\'' +
                ", isRead=" + isRead +
                ", createdAt=" + createdAt +
                '}';
    }
}
