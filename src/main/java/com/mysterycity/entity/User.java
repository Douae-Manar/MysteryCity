package com.mysterycity.entity;

import jakarta.json.bind.annotation.JsonbTransient;
import jakarta.persistence.*;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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
    private String facebookId; // Identifiant Facebook OAuth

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
    private Boolean lightMode = false; // Thème clair

    // Relations non sérialisées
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
    // Ajoute XP et niveau
    public boolean addXp(int xpToAdd) {
        this.totalXp += xpToAdd;
        this.updatedAt = LocalDateTime.now();
        return checkLevelUp();
    }

    public static int XP_PAR_NIVEAU = 100;

    // Monte niveau si seuil
    private boolean checkLevelUp() {
        int newLevel = (int) Math.sqrt(this.totalXp / (double) XP_PAR_NIVEAU) + 1;
        if (newLevel > this.level) {
            this.level = newLevel;
            return true;
        }
        return false;
    }

    // Incrémente série
    public void incrementStreak() {
        this.currentStreak++;
        if (this.currentStreak > this.maxStreak) {
            this.maxStreak = this.currentStreak;
        }
        this.updatedAt = LocalDateTime.now();
    }

    // Réinitialise série
    public void resetStreak() {
        this.currentStreak = 0;
        this.updatedAt = LocalDateTime.now();
    }

    // Enregistre tentative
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

    // Retourne pseudo
    public String getUsername() {
        return username;
    }

    // Définit pseudo
    public void setUsername(String username) {
        this.username = username;
    }

    // Retourne email
    public String getEmail() {
        return email;
    }

    // Définit email
    public void setEmail(String email) {
        this.email = email;
    }

    // Retourne mot de passe
    public String getPassword() {
        return password;
    }

    // Définit mot de passe
    public void setPassword(String password) {
        this.password = password;
    }

    // Retourne fournisseur
    public String getProvider() {
        return provider;
    }

    // Définit fournisseur
    public void setProvider(String provider) {
        this.provider = provider;
    }

    // Retourne fournisseur ID
    public String getProviderId() {
        return providerId;
    }

    // Définit fournisseur ID
    public void setProviderId(String providerId) {
        this.providerId = providerId;
    }

    // Retourne Google ID
    public String getGoogleId() {
        return googleId;
    }

    // Définit Google ID
    public void setGoogleId(String googleId) {
        this.googleId = googleId;
    }

    // Retourne Facebook ID
    public String getFacebookId() {
        return facebookId;
    }

    // Définit Facebook ID
    public void setFacebookId(String facebookId) {
        this.facebookId = facebookId;
    }

    // Indique si admin
    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    // Retourne rôle
    public UserRole getRole() {
        return role;
    }

    // Définit rôle
    public void setRole(UserRole role) {
        this.role = role;
    }

    // Retourne total XP
    public Integer getTotalXp() {
        return totalXp;
    }

    // Définit total XP
    public void setTotalXp(Integer totalXp) {
        this.totalXp = totalXp;
    }

    // Retourne niveau
    public Integer getLevel() {
        return level;
    }

    // Définit niveau
    public void setLevel(Integer level) {
        this.level = level;
    }

    // Retourne rang titre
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

    // Retourne terminé défis
    public Integer getCompletedChallenges() {
        return completedChallenges;
    }

    // Définit terminé défis
    public void setCompletedChallenges(Integer completedChallenges) {
        this.completedChallenges = completedChallenges;
    }

    // Retourne total tentatives
    public Integer getTotalAttempts() {
        return totalAttempts;
    }

    // Définit total tentatives
    public void setTotalAttempts(Integer totalAttempts) {
        this.totalAttempts = totalAttempts;
    }

    // Retourne bonnes réponses
    public Integer getCorrectAnswers() {
        return correctAnswers;
    }

    // Définit bonnes réponses
    public void setCorrectAnswers(Integer correctAnswers) {
        this.correctAnswers = correctAnswers;
    }

    // Retourne courant série
    public Integer getCurrentStreak() {
        return currentStreak;
    }

    // Définit courant série
    public void setCurrentStreak(Integer currentStreak) {
        this.currentStreak = currentStreak;
    }

    // Retourne max série
    public Integer getMaxStreak() {
        return maxStreak;
    }

    // Définit max série
    public void setMaxStreak(Integer maxStreak) {
        this.maxStreak = maxStreak;
    }

    // Retourne actifs
    public Boolean getActive() {
        return active;
    }

    // Définit actifs
    public void setActive(Boolean active) {
        this.active = active;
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

    // Retourne dernier connexion
    public LocalDateTime getLastLogin() {
        return lastLogin;
    }

    // Définit dernier connexion
    public void setLastLogin(LocalDateTime lastLogin) {
        this.lastLogin = lastLogin;
    }

    // Retourne clair mode
    public Boolean getLightMode() {
        return lightMode;
    }

    // Définit clair mode
    public void setLightMode(Boolean lightMode) {
        this.lightMode = lightMode;
    }

    // Retourne progressions
    public List<Progression> getProgressions() {
        return progressions;
    }

    // Définit progressions
    public void setProgressions(List<Progression> progressions) {
        this.progressions = progressions;
    }

    // Retourne tentatives
    public List<Attempt> getAttempts() {
        return attempts;
    }

    // Définit tentatives
    public void setAttempts(List<Attempt> attempts) {
        this.attempts = attempts;
    }

    // Retourne session joueurs
    public List<SessionPlayer> getSessionPlayers() {
        return sessionPlayers;
    }

    // Définit session joueurs
    public void setSessionPlayers(List<SessionPlayer> sessionPlayers) {
        this.sessionPlayers = sessionPlayers;
    }

    // Retourne feedbacks
    public List<Feedback> getFeedbacks() {
        return feedbacks;
    }

    // Définit feedbacks
    public void setFeedbacks(List<Feedback> feedbacks) {
        this.feedbacks = feedbacks;
    }

    // Retourne notifications
    public List<Notification> getNotifications() {
        return notifications;
    }

    // Définit notifications
    public void setNotifications(List<Notification> notifications) {
        this.notifications = notifications;
    }

    // Représentation texte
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

