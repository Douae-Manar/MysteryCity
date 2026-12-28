package com.mysterycity.bean;

import com.mysterycity.entity.User;
import java.io.Serializable;
import java.time.LocalDateTime;

public class SessionUser implements Serializable {

    public static final String SESSION_ATTRIBUTE = "loggedUser";

    private static final long serialVersionUID = 1L;

    private Long id;
    private String username;
    private String email;
    private User.UserRole role;
    private Boolean active;
    private Integer totalXp;
    private Integer level;
    private String provider;
    private Boolean lightMode;
    private LocalDateTime createdAt;
    private LocalDateTime lastLogin;
    private Integer completedChallenges;
    private Integer totalAttempts;
    private Integer correctAnswers;
    private Integer currentStreak;
    private Integer maxStreak;

    public SessionUser() { }

    // Depuis entité User
    public static SessionUser from(User u) {
        if (u == null) return null;
        SessionUser s = new SessionUser();
        s.id = u.getId();
        s.username = u.getUsername();
        s.email = u.getEmail();
        s.role = u.getRole();
        s.active = u.getActive();
        s.totalXp = u.getTotalXp();
        s.level = u.getLevel();
        s.provider = u.getProvider();
        s.lightMode = u.getLightMode();
        s.createdAt = u.getCreatedAt();
        s.lastLogin = u.getLastLogin();
        s.completedChallenges = u.getCompletedChallenges();
        s.totalAttempts = u.getTotalAttempts();
        s.correctAnswers = u.getCorrectAnswers();
        s.currentStreak = u.getCurrentStreak();
        s.maxStreak = u.getMaxStreak();
        return s;
    }

    // Vers entité User
    public User toUser() {
        User u = new User();
        u.setId(id);
        u.setUsername(username);
        u.setEmail(email);
        u.setRole(role);
        u.setActive(active);
        u.setTotalXp(totalXp);
        u.setLevel(level);
        u.setProvider(provider);
        u.setLightMode(lightMode);
        u.setCreatedAt(createdAt);
        u.setLastLogin(lastLogin);
        u.setCompletedChallenges(completedChallenges);
        u.setTotalAttempts(totalAttempts);
        u.setCorrectAnswers(correctAnswers);
        u.setCurrentStreak(currentStreak);
        u.setMaxStreak(maxStreak);
        return u;
    }

    // --- Getters---

    public Long getId() { return id; }
    // Retourne pseudo
    public String getUsername() { return username; }
    // Retourne email
    public String getEmail() { return email; }
    // Retourne rôle
    public User.UserRole getRole() { return role; }
    // Retourne actifs
    public Boolean getActive() { return active; }
    // Retourne total XP
    public Integer getTotalXp() { return totalXp; }
    // Retourne niveau
    public Integer getLevel() { return level; }
    // Retourne fournisseur
    public String getProvider() { return provider; }
    // Retourne clair mode
    public Boolean getLightMode() { return lightMode; }
    // Retourne créé à
    public LocalDateTime getCreatedAt() { return createdAt; }
    // Retourne dernier connexion
    public LocalDateTime getLastLogin() { return lastLogin; }
    // Retourne terminé défis
    public Integer getCompletedChallenges() { return completedChallenges; }
    // Retourne total tentatives
    public Integer getTotalAttempts() { return totalAttempts; }
    // Retourne bonnes réponses
    public Integer getCorrectAnswers() { return correctAnswers; }
    // Retourne courant série
    public Integer getCurrentStreak() { return currentStreak; }
    // Retourne max série
    public Integer getMaxStreak() { return maxStreak; }

    // Est admin
    public boolean isAdmin() {
        return role == User.UserRole.ADMIN;
    }

    // Titre du rang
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
}

