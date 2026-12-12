package com.mysterycity.entity;

import jakarta.json.bind.annotation.JsonbTransient;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entité représentant un utilisateur du jeu Mystery City.
 * Table centrale du système - contient les informations d'authentification,
 * le rôle (USER ou ADMIN), et les statistiques de progression (XP, niveau).
 */
@Entity
@Table(name = "users")
@NamedQueries({
    @NamedQuery(name = "User.findAll", query = "SELECT u FROM User u"),
    @NamedQuery(name = "User.findById", query = "SELECT u FROM User u WHERE u.id = :id"),
    @NamedQuery(name = "User.findByEmail", query = "SELECT u FROM User u WHERE u.email = :email"),
    @NamedQuery(name = "User.findByUsername", query = "SELECT u FROM User u WHERE u.username = :username"),
    @NamedQuery(name = "User.findTopByTotalXp", query = "SELECT u FROM User u ORDER BY u.totalXp DESC")
})
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Le nom d'utilisateur est obligatoire")
    @Size(min = 3, max = 50, message = "Le nom d'utilisateur doit contenir entre 3 et 50 caractères")
    @Column(unique = true, nullable = false, length = 50)
    private String username;

    @NotBlank(message = "L'email est obligatoire")
    @Email(message = "L'email doit être valide")
    @Column(unique = true, nullable = false, length = 100)
    private String email;

    @NotBlank(message = "Le mot de passe est obligatoire")
    @Column(nullable = false, length = 255)
    @JsonbTransient // jamais exposé dans les réponses JSON
    private String password;

    @Column(length = 20)
    private String provider; // GOOGLE, LOCAL

    @Column(length = 255)
    private String providerId; // "sub" Google du compte lié

    @Column(length = 64)
    private String googleId; // Identifiant Google (OAuth), NULL si compte classique

    @Column(length = 64)
    private String facebookId; // Identifiant Facebook (OAuth), NULL si compte classique

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private UserRole role = UserRole.USER;

    @Column(nullable = false)
    private Integer totalXp = 0;

    @Column(nullable = false)
    private Integer level = 1;

    @Column(nullable = false)
    private Integer completedChallenges = 0;

    @Column(nullable = false)
    private Integer totalAttempts = 0;

    @Column(nullable = false)
    private Integer correctAnswers = 0;

    @Column(nullable = false)
    private Integer currentStreak = 0;

    @Column(nullable = false)
    private Integer maxStreak = 0;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "last_login")
    private LocalDateTime lastLogin;

    @Column(name = "light_mode")
    private Boolean lightMode = false; // Thème clair (BK-19/BK-27)

    // Relations (jamais sérialisées : évite les fuites et le lazy-loading hors tx)
    @JsonbTransient
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Progression> progressions = new ArrayList<>();

    @JsonbTransient
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Attempt> attempts = new ArrayList<>();

    @JsonbTransient
    @OneToMany(mappedBy = "player", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SessionPlayer> sessionPlayers = new ArrayList<>();

    @JsonbTransient
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Feedback> feedbacks = new ArrayList<>();

    @JsonbTransient
    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Notification> notifications = new ArrayList<>();

    // Enum pour les rôles
    public enum UserRole {
        USER,
        ADMIN
    }

    // Constructeurs
    public User() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public User(String username, String email, String password) {
        this();
        this.username = username;
        this.email = email;
        this.password = password;
    }

    public User(String username, String email, String password, UserRole role) {
        this(username, email, password);
        this.role = role;
    }

    // Méthodes de gestion XP et niveau
    /**
     * Ajoute de l'XP à l'utilisateur et met à jour le niveau si nécessaire.
     * @param xpToAdd L'XP à ajouter
     * @return true si le niveau a augmenté
     */
    public boolean addXp(int xpToAdd) {
        this.totalXp += xpToAdd;
        this.updatedAt = LocalDateTime.now();
        return checkLevelUp();
    }

    /** Base XP du calcul de niveau — configurable par l'admin (ParametreJeu). */
    public static int XP_PAR_NIVEAU = 100;

    /**
     * Vérifie si l'utilisateur doit monter de niveau selon son XP total.
     * Formule: niveau = sqrt(totalXp / XP_PAR_NIVEAU) + 1
     */
    private boolean checkLevelUp() {
        int newLevel = (int) Math.sqrt(this.totalXp / (double) XP_PAR_NIVEAU) + 1;
        if (newLevel > this.level) {
            this.level = newLevel;
            return true;
        }
        return false;
    }

    /**
     * Incrémente la série de réponses correctes.
     */
    public void incrementStreak() {
        this.currentStreak++;
        if (this.currentStreak > this.maxStreak) {
            this.maxStreak = this.currentStreak;
        }
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Réinitialise la série de réponses correctes.
     */
    public void resetStreak() {
        this.currentStreak = 0;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Enregistre une tentative de réponse.
     */
    public void recordAttempt(boolean correct) {
        this.totalAttempts++;
        if (correct) {
            this.correctAnswers++;
            this.incrementStreak();
        } else {
            this.resetStreak();
        }
        this.updatedAt = LocalDateTime.now();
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

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    // Alias pour compatibilité avec model/
    public String getPasswordHash() {
        return password;
    }

    public void setPasswordHash(String passwordHash) {
        this.password = passwordHash;
    }

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getProviderId() {
        return providerId;
    }

    public void setProviderId(String providerId) {
        this.providerId = providerId;
    }

    public String getGoogleId() {
        return googleId;
    }

    public void setGoogleId(String googleId) {
        this.googleId = googleId;
    }

    public String getFacebookId() {
        return facebookId;
    }

    public void setFacebookId(String facebookId) {
        this.facebookId = facebookId;
    }

    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    public UserRole getRole() {
        return role;
    }

    public void setRole(UserRole role) {
        this.role = role;
    }

    public Integer getTotalXp() {
        return totalXp;
    }

    public void setTotalXp(Integer totalXp) {
        this.totalXp = totalXp;
    }

    public Integer getLevel() {
        return level;
    }

    public void setLevel(Integer level) {
        this.level = level;
    }

    /**
     * Titre honorifique RPG dérivé du niveau — affiché dans les JSP
     * (${user.rankTitle}). Non persisté : calculé à la volée.
     */
    public String getRankTitle() {
        if (isAdmin()) return "Grand Archiviste";
        return switch (level != null ? level : 1) {
            case 5 -> "Légende Céleste";
            case 4 -> "Grand Alchimiste";
            case 3 -> "Traqueur des Bois";
            case 2 -> "Initié des Savoirs";
            default -> "Novice Explorateur";
        };
    }

    public Integer getCompletedChallenges() {
        return completedChallenges;
    }

    public void setCompletedChallenges(Integer completedChallenges) {
        this.completedChallenges = completedChallenges;
    }

    public Integer getTotalAttempts() {
        return totalAttempts;
    }

    public void setTotalAttempts(Integer totalAttempts) {
        this.totalAttempts = totalAttempts;
    }

    public Integer getCorrectAnswers() {
        return correctAnswers;
    }

    public void setCorrectAnswers(Integer correctAnswers) {
        this.correctAnswers = correctAnswers;
    }

    public Integer getCurrentStreak() {
        return currentStreak;
    }

    public void setCurrentStreak(Integer currentStreak) {
        this.currentStreak = currentStreak;
    }

    public Integer getMaxStreak() {
        return maxStreak;
    }

    public void setMaxStreak(Integer maxStreak) {
        this.maxStreak = maxStreak;
    }

    public Boolean getActive() {
        return active;
    }

    public void setActive(Boolean active) {
        this.active = active;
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

    public LocalDateTime getLastLogin() {
        return lastLogin;
    }

    public void setLastLogin(LocalDateTime lastLogin) {
        this.lastLogin = lastLogin;
    }

    public Boolean getLightMode() {
        return lightMode;
    }

    public void setLightMode(Boolean lightMode) {
        this.lightMode = lightMode;
    }

    public List<Progression> getProgressions() {
        return progressions;
    }

    public void setProgressions(List<Progression> progressions) {
        this.progressions = progressions;
    }

    public List<Attempt> getAttempts() {
        return attempts;
    }

    public void setAttempts(List<Attempt> attempts) {
        this.attempts = attempts;
    }

    public List<SessionPlayer> getSessionPlayers() {
        return sessionPlayers;
    }

    public void setSessionPlayers(List<SessionPlayer> sessionPlayers) {
        this.sessionPlayers = sessionPlayers;
    }

    public List<Feedback> getFeedbacks() {
        return feedbacks;
    }

    public void setFeedbacks(List<Feedback> feedbacks) {
        this.feedbacks = feedbacks;
    }

    public List<Notification> getNotifications() {
        return notifications;
    }

    public void setNotifications(List<Notification> notifications) {
        this.notifications = notifications;
    }

    @Override
    public String toString() {
        return "User{" +
                "id=" + id +
                ", username='" + username + '\'' +
                ", email='" + email + '\'' +
                ", role=" + role +
                ", totalXp=" + totalXp +
                ", level=" + level +
                '}';
    }
}
