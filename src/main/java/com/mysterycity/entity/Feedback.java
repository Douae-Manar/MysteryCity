package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDateTime;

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
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private FeedbackType feedbackType;

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private GameMode gameMode;

    @Min(value = 1, message = "La note doit être au moins 1")
    @Max(value = 5, message = "La note ne peut pas dépasser 5")
    private Integer rating;

    @Column(columnDefinition = "TEXT")
    private String comment;

    @Column(name = "session_id")
    private Long sessionId; // Partie concernée (un avis par joueur et par partie)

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

    // Définit public
    public void setPublic(Boolean isPublic) {
        this.isPublic = isPublic;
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

    // Retourne feedback type
    public FeedbackType getFeedbackType() {
        return feedbackType;
    }

    // Définit feedback type
    public void setFeedbackType(FeedbackType feedbackType) {
        this.feedbackType = feedbackType;
    }

    // Retourne jeu mode
    public GameMode getGameMode() {
        return gameMode;
    }

    // Définit jeu mode
    public void setGameMode(GameMode gameMode) {
        this.gameMode = gameMode;
    }

    // Retourne note
    public Integer getRating() {
        return rating;
    }

    // Définit note
    public void setRating(Integer rating) {
        this.rating = rating;
    }

    // Retourne commentaire
    public String getComment() {
        return comment;
    }

    // Définit commentaire
    public void setComment(String comment) {
        this.comment = comment;
    }

    // Retourne session ID
    public Long getSessionId() {
        return sessionId;
    }

    // Définit session ID
    public void setSessionId(Long sessionId) {
        this.sessionId = sessionId;
    }

    // Retourne public
    public Boolean getIsPublic() {
        return isPublic;
    }

    // Définit public
    public void setIsPublic(Boolean isPublic) {
        this.isPublic = isPublic;
    }

    // Retourne créé à
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    // Définit créé à
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    // Définit message
    public void setMessage(String message) {
        this.comment = message;
    }

    // Représentation texte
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

