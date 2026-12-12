package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entité représentant un défi/mini-jeu dans Mystery City.
 * Types: QUIZ, MEMORY, ENIGME (niveau 1 solo)
 */
@Entity
@Table(name = "challenges")
@NamedQueries({
    @NamedQuery(name = "Challenge.findAll", query = "SELECT c FROM Challenge c"),
    @NamedQuery(name = "Challenge.findById", query = "SELECT c FROM Challenge c WHERE c.id = :id"),
    @NamedQuery(name = "Challenge.findByLocation", query = "SELECT c FROM Challenge c WHERE c.location = :location"),
    @NamedQuery(name = "Challenge.findByType", query = "SELECT c FROM Challenge c WHERE c.type = :type"),
    @NamedQuery(name = "Challenge.findByLocationAndLevel", query = "SELECT c FROM Challenge c WHERE c.location = :location AND c.level = :level")
})
public class Challenge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Le titre est obligatoire")
    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private ChallengeType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Progression.Location location;

    @Column(nullable = false)
    private Integer level;

    @Column(nullable = false)
    private Integer xpReward = 10;

    @Column(nullable = false)
    private Integer timeLimit; // en secondes, null = pas de limite

    @Column(nullable = false)
    private Integer minPlayers = 1;

    @Column(nullable = false)
    private Integer maxPlayers = 1;

    @Column(nullable = false)
    private Integer sortOrder = 0;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Relations (non sérialisées : évite les fuites et le lazy-loading hors tx)
    @jakarta.json.bind.annotation.JsonbTransient
    @OneToMany(mappedBy = "challenge", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Question> questions = new ArrayList<>();

    // Enum pour les types de défis
    public enum ChallengeType {
        QUIZ,           // Niveau 1 - Quiz avec 4 choix
        MEMORY,         // Niveau 1 - Jeu de mémoire
        ENIGME,         // Niveau 1 - Énigmes logiques
        TRAITOR,        // Niveau 2 - Le Traître (6-10 joueurs)
        ESCAPE_ROOM     // Niveau 3 - Escape Room (3-5 joueurs)
    }

    // Constructeurs
    public Challenge() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public Challenge(String title, ChallengeType type, Progression.Location location, Integer level) {
        this();
        this.title = title;
        this.type = type;
        this.location = location;
        this.level = level;
    }

    /**
     * Active ou désactive ce défi.
     */
    public void setActive(Boolean active) {
        this.active = active;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Vérifie si le défi est disponible pour le nombre de joueurs spécifié.
     */
    public boolean isAvailableForPlayers(int playerCount) {
        return playerCount >= minPlayers && playerCount <= maxPlayers;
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public ChallengeType getType() {
        return type;
    }

    public void setType(ChallengeType type) {
        this.type = type;
    }

    public Progression.Location getLocation() {
        return location;
    }

    public void setLocation(Progression.Location location) {
        this.location = location;
    }

    public Integer getLevel() {
        return level;
    }

    public void setLevel(Integer level) {
        this.level = level;
    }

    public Integer getXpReward() {
        return xpReward;
    }

    public void setXpReward(Integer xpReward) {
        this.xpReward = xpReward;
    }

    public Integer getTimeLimit() {
        return timeLimit;
    }

    public void setTimeLimit(Integer timeLimit) {
        this.timeLimit = timeLimit;
    }

    public Integer getMinPlayers() {
        return minPlayers;
    }

    public void setMinPlayers(Integer minPlayers) {
        this.minPlayers = minPlayers;
    }

    public Integer getMaxPlayers() {
        return maxPlayers;
    }

    public void setMaxPlayers(Integer maxPlayers) {
        this.maxPlayers = maxPlayers;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    // Alias pour compatibilité avec model/
    public Integer getOrderIndex() {
        return sortOrder;
    }

    public void setOrderIndex(Integer orderIndex) {
        this.sortOrder = orderIndex;
    }

    public Boolean getActive() {
        return active;
    }

    public boolean isActive() {
        return active != null && active;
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

    public List<Question> getQuestions() {
        return questions;
    }

    public void setQuestions(List<Question> questions) {
        this.questions = questions;
    }

    @Override
    public String toString() {
        return "Challenge{" +
                "id=" + id +
                ", title='" + title + '\'' +
                ", type=" + type +
                ", location=" + location +
                ", level=" + level +
                ", xpReward=" + xpReward +
                '}';
    }
}
