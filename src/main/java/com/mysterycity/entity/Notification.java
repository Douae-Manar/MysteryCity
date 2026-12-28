package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.time.LocalDateTime;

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

    // Marque lu
    public void markAsRead() {
        this.isRead = true;
        this.readAt = LocalDateTime.now();
    }

    // Marque non lu
    public void markAsUnread() {
        this.isRead = false;
        this.readAt = null;
    }

    // Getters et Setters
    public Long getId() {
        return id;
    }

    // Définit ID
    public void setId(Long id) {
        this.id = id;
    }

    // Retourne utilisateur
    public User getUser() {
        return user;
    }

    // Définit utilisateur
    public void setUser(User user) {
        this.user = user;
    }

    // Retourne type
    public NotificationType getType() {
        return type;
    }

    // Définit type
    public void setType(NotificationType type) {
        this.type = type;
    }

    // Retourne titre
    public String getTitle() {
        return title;
    }

    // Définit titre
    public void setTitle(String title) {
        this.title = title;
    }

    // Retourne message
    public String getMessage() {
        return message;
    }

    // Définit message
    public void setMessage(String message) {
        this.message = message;
    }

    // Retourne action URL
    public String getActionUrl() {
        return actionUrl;
    }

    // Définit action URL
    public void setActionUrl(String actionUrl) {
        this.actionUrl = actionUrl;
    }

    // Retourne lu
    public Boolean getIsRead() {
        return isRead;
    }

    // Définit lu
    public void setIsRead(Boolean isRead) {
        this.isRead = isRead;
    }

    // Retourne lu à
    public LocalDateTime getReadAt() {
        return readAt;
    }

    // Définit lu à
    public void setReadAt(LocalDateTime readAt) {
        this.readAt = readAt;
    }

    // Retourne créé à
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    // Définit créé à
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    // Représentation texte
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

