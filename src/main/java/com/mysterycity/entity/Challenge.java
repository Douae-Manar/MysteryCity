package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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
    private Integer passingScore = 60; // Score minimum pour réussir le défi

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

    // Relations non sérialisées
    @jakarta.json.bind.annotation.JsonbTransient
    @OneToMany(mappedBy = "challenge", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Question> questions = new ArrayList<>();

    public enum ChallengeType {
        QUIZ("Quiz du Savoir", "bg_library_quiz.jpg", "quiz"),
        MEMORY("Memory des Runes", "bg_forest_memory.jpg", "memory"),
        ENIGME("Objets Cachés", "bg_lab_logic.jpg", "logic"),
        TRAITOR("Le Traître", "bg_mystery_city.jpg", "arena"),
        ESCAPE_ROOM("Escape Room", "bg_arena_challenge.jpg", "arena"),
        ARENA("Arène", "bg_arena_challenge.jpg", "arena");

        private final String submodeLabel;
        private final String bannerImage;
        private final String gameUrl;

        ChallengeType(String submodeLabel, String bannerImage, String gameUrl) {
            this.submodeLabel = submodeLabel;
            this.bannerImage = bannerImage;
            this.gameUrl = gameUrl;
        }

        // Retourne sous-mode libellé
        public String getSubmodeLabel() { return submodeLabel; }
        // Retourne banner image
        public String getBannerImage() { return bannerImage; }
        // Retourne jeu URL
        public String getGameUrl() { return gameUrl; }
    }

    public enum Difficulty {
        FACILE("Facile"),
        MOYENNE("Moyen"),
        DIFFICILE("Difficile");

        private final String label;

        Difficulty(String label) {
            this.label = label;
        }

        // Retourne libellé
        public String getLabel() { return label; }
    }

    // Retourne difficulté
    public Difficulty getDifficulty() {
        int l = level != null ? level : 1;
        if (l <= 2) return Difficulty.FACILE;
        if (l <= 3) return Difficulty.MOYENNE;
        return Difficulty.DIFFICILE;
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

    // Définit actifs
    public void setActive(Boolean active) {
        this.active = active;
        this.updatedAt = LocalDateTime.now();
    }

    // Indique si disponible pour joueurs
    public boolean isAvailableForPlayers(int playerCount) {
        return playerCount >= minPlayers && playerCount <= maxPlayers;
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

    // Retourne titre
    public String getTitle() {
        return title;
    }

    // Définit titre
    public void setTitle(String title) {
        this.title = title;
    }

    // Retourne description
    public String getDescription() {
        return description;
    }

    // Définit description
    public void setDescription(String description) {
        this.description = description;
    }

    // Retourne type
    public ChallengeType getType() {
        return type;
    }

    // Définit type
    public void setType(ChallengeType type) {
        this.type = type;
    }

    // Retourne lieu
    public Progression.Location getLocation() {
        return location;
    }

    // Définit lieu
    public void setLocation(Progression.Location location) {
        this.location = location;
    }

    // Retourne niveau
    public Integer getLevel() {
        return level;
    }

    // Définit niveau
    public void setLevel(Integer level) {
        this.level = level;
    }

    // Retourne XP récompense
    public Integer getXpReward() {
        return xpReward;
    }

    // Définit XP récompense
    public void setXpReward(Integer xpReward) {
        this.xpReward = xpReward;
    }

    // Retourne de réussite score
    public Integer getPassingScore() {
        return passingScore;
    }

    // Définit de réussite score
    public void setPassingScore(Integer passingScore) {
        this.passingScore = passingScore;
    }

    // Retourne temps limite
    public Integer getTimeLimit() {
        return timeLimit;
    }

    // Définit temps limite
    public void setTimeLimit(Integer timeLimit) {
        this.timeLimit = timeLimit;
    }

    // Retourne min joueurs
    public Integer getMinPlayers() {
        return minPlayers;
    }

    // Définit min joueurs
    public void setMinPlayers(Integer minPlayers) {
        this.minPlayers = minPlayers;
    }

    // Retourne max joueurs
    public Integer getMaxPlayers() {
        return maxPlayers;
    }

    // Définit max joueurs
    public void setMaxPlayers(Integer maxPlayers) {
        this.maxPlayers = maxPlayers;
    }

    // Retourne tri ordre
    public Integer getSortOrder() {
        return sortOrder;
    }

    // Définit tri ordre
    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    // Retourne actifs
    public Boolean getActive() {
        return active;
    }

    // Indique si actifs
    public boolean isActive() {
        return active != null && active;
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

    // Retourne questions
    public List<Question> getQuestions() {
        return questions;
    }

    // Définit questions
    public void setQuestions(List<Question> questions) {
        this.questions = questions;
    }

    // Représentation texte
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

