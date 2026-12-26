package com.mysterycity.dto;

import java.io.Serializable;

// Entrée classement
public class LeaderboardEntry implements Serializable {

    private static final long serialVersionUID = 1L;

    private int rank;

    private Long userId;
    private String username;
    private int totalXp;
    private int level; // niveau calculé
    private int completedStages; // nombre d'étapes COMPLETED

    public LeaderboardEntry() { }

    public LeaderboardEntry(Long userId, String username, int totalXp, int completedStages) {
        this.userId = userId;
        this.username = username;
        this.totalXp = totalXp;
        this.completedStages = completedStages;
    }

    // Getters / Setters
    public int getRank() { return rank; }
    // Définit rang
    public void setRank(int rank) { this.rank = rank; }

    // Retourne utilisateur ID
    public Long getUserId() { return userId; }
    // Définit utilisateur ID
    public void setUserId(Long userId) { this.userId = userId; }

    // Retourne pseudo
    public String getUsername() { return username; }
    // Définit pseudo
    public void setUsername(String username) { this.username = username; }

    // Retourne total XP
    public int getTotalXp() { return totalXp; }
    // Définit total XP
    public void setTotalXp(int totalXp) { this.totalXp = totalXp; }

    // Retourne niveau
    public int getLevel() { return level; }
    // Définit niveau
    public void setLevel(int level) { this.level = level; }

    // Retourne terminé étapes
    public int getCompletedStages() { return completedStages; }
    // Définit terminé étapes
    public void setCompletedStages(int completedStages) { this.completedStages = completedStages; }

    // Représentation texte
    @Override
    public String toString() {
        return "LeaderboardEntry{rank=" + rank + ", user='" + username + "', xp=" + totalXp +
               ", level=" + level + ", stages=" + completedStages + "}";
    }
}

