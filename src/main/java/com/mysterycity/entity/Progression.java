package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

import com.mysterycity.enums.ProgressionStatus;

/**
 * Entité représentant la progression d'un utilisateur dans un lieu spécifique.
 * Chaque utilisateur a une progression par lieu (Bibliothèque, Laboratoire, Forêt, Arène).
 */
@Entity
@Table(name = "progression")
@NamedQueries({
    @NamedQuery(name = "Progression.findAll", query = "SELECT p FROM Progression p"),
    @NamedQuery(name = "Progression.findByUser", query = "SELECT p FROM Progression p WHERE p.user.id = :userId"),
    @NamedQuery(name = "Progression.findByUserAndLocation", query = "SELECT p FROM Progression p WHERE p.user.id = :userId AND p.location = :location"),
    @NamedQuery(name = "Progression.findByLocation", query = "SELECT p FROM Progression p WHERE p.location = :location")
})
public class Progression {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Location location;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "challenge_id")
    private Challenge challenge;

    @Column(nullable = false)
    private Boolean unlocked = false;

    @Column(nullable = false)
    private Integer completedChallenges = 0;

    @Column(nullable = false)
    private Integer totalChallenges = 0;

    @Column(nullable = false)
    private Integer locationXp = 0;

    @Column(nullable = false)
    private Integer stars = 0; // 0-3 étoiles selon la performance

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ProgressionStatus status = ProgressionStatus.LOCKED;

    @Column(nullable = false)
    private Integer bestScore = 0;

    @Column(nullable = false)
    private Boolean rewardGiven = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Enum pour les lieux
    public enum Location {
        BIBLIOTHEQUE,
        LABORATOIRE,
        FORET,
        ARENE
    }

    // Constructeurs
    public Progression() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public Progression(User user, Location location) {
        this();
        this.user = user;
        this.location = location;
        // Premier lieu (Bibliothèque) débloqué par défaut
        this.unlocked = (location == Location.BIBLIOTHEQUE);
    }

    public Progression(User user, Challenge challenge) {
        this();
        this.user = user;
        this.challenge = challenge;
        this.location = challenge != null && challenge.getLocation() != null
                ? challenge.getLocation() : Location.BIBLIOTHEQUE;
        this.unlocked = true;
    }

    /**
     * Débloque ce lieu pour l'utilisateur.
     */
    public void unlock() {
        this.unlocked = true;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Incrémente le nombre de défis complétés dans ce lieu.
     */
    public void completeChallenge() {
        this.completedChallenges++;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Ajoute de l'XP spécifique à ce lieu.
     */
    public void addLocationXp(int xp) {
        this.locationXp += xp;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Définit le nombre d'étoiles (0-3) selon la performance.
     */
    public void setStars(int stars) {
        if (stars >= 0 && stars <= 3) {
            this.stars = stars;
            this.updatedAt = LocalDateTime.now();
        }
    }

    /**
     * Vérifie si tous les défis du lieu sont complétés.
     */
    public boolean isComplete() {
        return completedChallenges >= totalChallenges && totalChallenges > 0;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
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

    public Location getLocation() {
        return location;
    }

    public void setLocation(Location location) {
        this.location = location;
    }

    public Challenge getChallenge() {
        return challenge;
    }

    public void setChallenge(Challenge challenge) {
        this.challenge = challenge;
    }

    public Boolean getUnlocked() {
        return unlocked;
    }

    public void setUnlocked(Boolean unlocked) {
        this.unlocked = unlocked;
    }

    public Integer getCompletedChallenges() {
        return completedChallenges;
    }

    public void setCompletedChallenges(Integer completedChallenges) {
        this.completedChallenges = completedChallenges;
    }

    public Integer getTotalChallenges() {
        return totalChallenges;
    }

    public void setTotalChallenges(Integer totalChallenges) {
        this.totalChallenges = totalChallenges;
    }

    public Integer getLocationXp() {
        return locationXp;
    }

    public void setLocationXp(Integer locationXp) {
        this.locationXp = locationXp;
    }

    public Integer getStars() {
        return stars;
    }

    public void setStars(Integer stars) {
        this.stars = stars;
    }

    public ProgressionStatus getStatus() {
        return status;
    }

    public void setStatus(ProgressionStatus status) {
        this.status = status;
    }

    public Integer getBestScore() {
        return bestScore;
    }

    public void setBestScore(Integer bestScore) {
        this.bestScore = bestScore;
    }

    public Boolean isRewardGiven() {
        return rewardGiven;
    }

    public void setRewardGiven(Boolean rewardGiven) {
        this.rewardGiven = rewardGiven;
    }

    public boolean isActive() {
        return unlocked;
    }

    public boolean isCompleted() {
        return isComplete();
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public String toString() {
        return "Progression{" +
                "id=" + id +
                ", location=" + location +
                ", unlocked=" + unlocked +
                ", completedChallenges=" + completedChallenges +
                ", totalChallenges=" + totalChallenges +
                ", stars=" + stars +
                '}';
    }
}
