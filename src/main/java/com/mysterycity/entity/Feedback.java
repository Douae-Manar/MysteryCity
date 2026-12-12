package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * Entité représentant un feedback/évaluation d'un utilisateur sur le jeu.
 * Permet aux joueurs d'évaluer les mini-jeux et donner leur avis.
 */
@Entity
@Table(name = "feedbacks")
@NamedQueries({
    @NamedQuery(name = "Feedback.findAll", query = "SELECT f FROM Feedback f"),
    @NamedQuery(name = "Feedback.findById", query = "SELECT f FROM Feedback f WHERE f.id = :id"),
    @NamedQuery(name = "Feedback.findByUser", query = "SELECT f FROM Feedback f WHERE f.user.id = :userId"),
    @NamedQuery(name = "Feedback.findByType", query = "SELECT f FROM Feedback f WHERE f.feedbackType = :feedbackType")
})
public class Feedback {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private FeedbackType feedbackType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private GameMode gameMode;

    @NotNull(message = "La note est obligatoire")
    @Min(value = 1, message = "La note doit être au moins 1")
    @Max(value = 5, message = "La note ne peut pas dépasser 5")
    @Column(nullable = false)
    private Integer rating;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Column(name = "session_id")
    private Long sessionId; // Partie concernée (un avis par joueur et par partie — BK-18)

    @Column(nullable = false)
    private Boolean isPublic = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Enums
    public enum FeedbackType {
        GENERAL,
        BUG_REPORT,
        SUGGESTION,
        GAME_RATING
    }

    public enum GameMode {
        SOLO,
        FRIENDS,
        COLLECTIVE
    }

    // Constructeurs
    public Feedback() {
        this.createdAt = LocalDateTime.now();
    }

    public Feedback(User user, FeedbackType feedbackType, GameMode gameMode, Integer rating) {
        this();
        this.user = user;
        this.feedbackType = feedbackType;
        this.gameMode = gameMode;
        this.rating = rating;
    }

    public Feedback(User user, FeedbackType feedbackType, GameMode gameMode, Integer rating, String comment) {
        this(user, feedbackType, gameMode, rating);
        this.comment = comment;
    }

    /**
     * Définit le feedback comme public ou privé.
     */
    public void setPublic(Boolean isPublic) {
        this.isPublic = isPublic;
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

    public FeedbackType getFeedbackType() {
        return feedbackType;
    }

    public void setFeedbackType(FeedbackType feedbackType) {
        this.feedbackType = feedbackType;
    }

    public GameMode getGameMode() {
        return gameMode;
    }

    public void setGameMode(GameMode gameMode) {
        this.gameMode = gameMode;
    }

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating;
    }

    public String getComment() {
        return comment;
    }

    public void setComment(String comment) {
        this.comment = comment;
    }

    public Long getSessionId() {
        return sessionId;
    }

    public void setSessionId(Long sessionId) {
        this.sessionId = sessionId;
    }

    public Boolean getIsPublic() {
        return isPublic;
    }

    public void setIsPublic(Boolean isPublic) {
        this.isPublic = isPublic;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    // Alias pour compatibilité avec model/
    public void setVisitorName(String visitorName) {
        // Alias - Feedback n'a pas de champ visitorName
    }

    public void setVisitorEmail(String visitorEmail) {
        // Alias - Feedback n'a pas de champ visitorEmail
    }

    public void setCategory(com.mysterycity.enums.FeedbackCategory category) {
        // Alias - Feedback utilise FeedbackType au lieu de FeedbackCategory
    }

    public void setMessage(String message) {
        this.comment = message;
    }

    public void setIpAddress(String ipAddress) {
        // Alias - Feedback n'a pas de champ ipAddress
    }

    @Override
    public String toString() {
        return "Feedback{" +
                "id=" + id +
                ", feedbackType=" + feedbackType +
                ", gameMode=" + gameMode +
                ", rating=" + rating +
                ", comment='" + comment + '\'' +
                ", isPublic=" + isPublic +
                '}';
    }
}
