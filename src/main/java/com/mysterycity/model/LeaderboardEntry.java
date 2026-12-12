package com.mysterycity.model;

import java.io.Serializable;

/**
 * ============================================================================
 * LeaderboardEntry — DTO pour le classement (n'est PAS une entité JPA).
 * ============================================================================
 * Référence cahier des charges §12.2 : « objet d'affichage, sans table ».
 *
 * Le classement s'obtient avec une simple requête SQL sur total_xp, mais on
 * veut aussi afficher le nombre d'étapes terminées par joueur (comptage sur
 * la table progression). On utilise donc ce DTO pour transporter les données
 * du DAO vers la JSP, sans avoir besoin d'une vraie table dédiée.
 *
 * Bonne pratique MVC : le DTO isole la couche présentation du modèle persistance.
 * ============================================================================
 */
public class LeaderboardEntry implements Serializable {

    private static final long serialVersionUID = 1L;

    /** Rang dans le classement (1 = premier) — calculé côté service */
    private int rank;

    private Long userId;
    private String username;
    private int totalXp;
    private int level;          // niveau calculé (RG07)
    private int completedStages; // nombre d'étapes COMPLETED

    public LeaderboardEntry() { }

    public LeaderboardEntry(Long userId, String username, int totalXp, int completedStages) {
        this.userId = userId;
        this.username = username;
        this.totalXp = totalXp;
        this.completedStages = completedStages;
    }

    // ------------------------------------------------------------------
    // Getters / Setters
    // ------------------------------------------------------------------
    public int getRank() { return rank; }
    public void setRank(int rank) { this.rank = rank; }

    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public int getTotalXp() { return totalXp; }
    public void setTotalXp(int totalXp) { this.totalXp = totalXp; }

    public int getLevel() { return level; }
    public void setLevel(int level) { this.level = level; }

    public int getCompletedStages() { return completedStages; }
    public void setCompletedStages(int completedStages) { this.completedStages = completedStages; }

    @Override
    public String toString() {
        return "LeaderboardEntry{rank=" + rank + ", user='" + username + "', xp=" + totalXp +
               ", level=" + level + ", stages=" + completedStages + "}";
    }
}
