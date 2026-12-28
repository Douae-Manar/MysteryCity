package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

import com.mysterycity.enums.ProgressionStatus;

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

    // Débloque
    public void unlock() {
        this.unlocked = true;
        this.updatedAt = LocalDateTime.now();
    }

    // Marque défi réussi
    public void completeChallenge() {
        this.completedChallenges++;
        this.updatedAt = LocalDateTime.now();
    }

    // Ajoute XP du lieu
    public void addLocationXp(int xp) {
        this.locationXp += xp;
        this.updatedAt = LocalDateTime.now();
    }

    // Définit étoiles
    public void setStars(int stars) {
        if (stars >= 0 && stars <= 3) {
            this.stars = stars;
            this.updatedAt = LocalDateTime.now();
        }
    }

    // Indique si terminé
    public boolean isComplete() {
        return completedChallenges >= totalChallenges && totalChallenges > 0;
    }

    // Avant mise à jour
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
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

    // Retourne lieu
    public Location getLocation() {
        return location;
    }

    // Définit lieu
    public void setLocation(Location location) {
        this.location = location;
    }

    // Retourne défi
    public Challenge getChallenge() {
        return challenge;
    }

    // Définit défi
    public void setChallenge(Challenge challenge) {
        this.challenge = challenge;
    }

    // Retourne débloqué
    public Boolean getUnlocked() {
        return unlocked;
    }

    // Définit débloqué
    public void setUnlocked(Boolean unlocked) {
        this.unlocked = unlocked;
    }

    // Retourne terminé défis
    public Integer getCompletedChallenges() {
        return completedChallenges;
    }

    // Définit terminé défis
    public void setCompletedChallenges(Integer completedChallenges) {
        this.completedChallenges = completedChallenges;
    }

    // Retourne total défis
    public Integer getTotalChallenges() {
        return totalChallenges;
    }

    // Définit total défis
    public void setTotalChallenges(Integer totalChallenges) {
        this.totalChallenges = totalChallenges;
    }

    // Retourne lieu XP
    public Integer getLocationXp() {
        return locationXp;
    }

    // Définit lieu XP
    public void setLocationXp(Integer locationXp) {
        this.locationXp = locationXp;
    }

    // Retourne étoiles
    public Integer getStars() {
        return stars;
    }

    // Définit étoiles
    public void setStars(Integer stars) {
        this.stars = stars;
    }

    // Retourne statut
    public ProgressionStatus getStatus() {
        return status;
    }

    // Définit statut
    public void setStatus(ProgressionStatus status) {
        this.status = status;
    }

    // Retourne meilleur score
    public Integer getBestScore() {
        return bestScore;
    }

    // Définit meilleur score
    public void setBestScore(Integer bestScore) {
        this.bestScore = bestScore;
    }

    // Indique si récompense donnée
    public Boolean isRewardGiven() {
        return rewardGiven;
    }

    // Définit récompense donnée
    public void setRewardGiven(Boolean rewardGiven) {
        this.rewardGiven = rewardGiven;
    }

    // Indique si actifs
    public boolean isActive() {
        return unlocked;
    }

    // Indique si terminé
    public boolean isCompleted() {
        return isComplete();
    }

    // Retourne créé à
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    // Définit créé à
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    // Retourne modifié à
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    // Définit modifié à
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    // Représentation texte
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

