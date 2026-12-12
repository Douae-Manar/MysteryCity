package com.mysterycity.model;

import com.mysterycity.enums.UserRole;
import jakarta.persistence.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * ============================================================================
 * User — Entité JPA représentant un compte (joueur ou administrateur).
 * ============================================================================
 * Cette classe est principalement gérée par le Membre 1 (AuthServlet,
 * RegisterServlet, AdminServlet...). Le Membre 2 (jeux) l'utilise en LECTURE
 * SEULE pour récupérer le joueur connecté depuis la session et mettre à jour
 * son total_xp (méthode UserDAO.updateXp).
 *
 * Conventions JavaBean (voir cours Partie 4 "Le JavaBean : conventions") :
 *   - classe publique, constructeur public sans argument
 *   - attributs privés, getters/setters publics (isX() pour boolean)
 *   - implémente Serializable (cours Partie 4 + Partie 5 : un bean
 *     @SessionScoped doit être sérialisable)
 *
 * Annotations JPA :
 *   - @Entity              : cette classe est une entité persistée
 *   - @Table(name=...)     : nom de la table SQL correspondante
 *   - @Id + @GeneratedValue: clé primaire auto-incrémentée
 *   - @Enumerated(STRING)  : l'enum UserRole est stockée par son nom (lisible)
 * ============================================================================
 */
@Entity
@Table(name = "users")
public class User implements Serializable {

    private static final long serialVersionUID = 1L;

    // ------------------------------------------------------------------
    // Attributs — correspondent aux colonnes SQL (voir schema.sql)
    // ------------------------------------------------------------------
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_user")
    private Long id;

    /** Pseudo affiché dans le classement et l'interface */
    @Column(nullable = false, length = 50)
    private String username;

    /** Email unique (RG11) — sert de login */
    @Column(nullable = false, unique = true, length = 120)
    private String email;

    /** Hash PBKDF2 au format "iter:saltHex:hashHex" — JAMAIS le mot de passe en clair.
     *  NULL pour les comptes créés via OAuth (Google/Facebook). */
    @Column(name = "password_hash", nullable = true, length = 255)
    private String passwordHash;

    /** Identifiant Google (claim "sub" de l'ID token) — NULL si compte classique */
    @Column(name = "google_id", unique = true, length = 64)
    private String googleId;

    /** Identifiant Facebook (champ "id" du Graph API) — NULL si compte classique */
    @Column(name = "facebook_id", unique = true, length = 64)
    private String facebookId;

    /** PLAYER ou ADMIN — RG10 : ADMIN n'est jamais auto-attribué */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private UserRole role = UserRole.PLAYER;

    /** XP cumulés — détermine le niveau (RG07) et le classement (BF14) */
    @Column(name = "total_xp", nullable = false)
    private int totalXp = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // ------------------------------------------------------------------
    // Constructeurs — JavaBean exige un constructeur public sans argument
    // ------------------------------------------------------------------
    /** Requis par JPA et CDI (instanciation par réflexion) */
    public User() {
    }

    public User(String username, String email, String passwordHash, UserRole role) {
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    // ------------------------------------------------------------------
    // Hooks JPA — @PrePersist appelé avant le INSERT en base
    // ------------------------------------------------------------------
    @PrePersist
    void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    // ------------------------------------------------------------------
    // Méthodes métier (logique simple liée à l'entité)
    // ------------------------------------------------------------------

    /**
     * Calcule le niveau du joueur à partir de ses XP cumulés.
     * Référence cahier des charges §6.6 :
     *   niveau 1 : 0–49 XP
     *   niveau 2 : 50–119 XP
     *   niveau 3 : 120–219 XP
     *   niveau 4 : 220–339 XP
     *   niveau 5 : 340+ XP
     *
     * Cette méthode est ici plutôt que dans ProgressionService car elle ne
     * dépend QUE de l'entité (bonne pratique : logique d'entité dans l'entité).
     */
    public int getLevel() {
        if (totalXp >= 340) return 5;
        if (totalXp >= 220) return 4;
        if (totalXp >= 120) return 3;
        if (totalXp >= 50)  return 2;
        return 1;
    }

    /**
     * Titre honorifique RPG adapté au rang atteint dans Mystery City.
     */
    public String getRankTitle() {
        if (isAdmin()) return "Grand Archiviste";
        return switch (getLevel()) {
            case 5 -> "Légende Céleste";
            case 4 -> "Grand Alchimiste";
            case 3 -> "Traqueur des Bois";
            case 2 -> "Initié des Savoirs";
            default -> "Novice Explorateur";
        };
    }

    /** XP de départ du niveau actuel */
    public int getLevelFloorXp() {
        return switch (getLevel()) {
            case 5 -> 340;
            case 4 -> 220;
            case 3 -> 120;
            case 2 -> 50;
            default -> 0;
        };
    }

    /** XP cible pour atteindre le niveau suivant */
    public int getLevelCeilingXp() {
        return switch (getLevel()) {
            case 5 -> 340;
            case 4 -> 340;
            case 3 -> 220;
            case 2 -> 120;
            default -> 50;
        };
    }

    /** Pourcentage d'avancement vers le prochain niveau (0 à 100) */
    public int getLevelProgressPercent() {
        int lvl = getLevel();
        if (lvl >= 5) return 100;
        int floor = getLevelFloorXp();
        int ceiling = getLevelCeilingXp();
        int range = ceiling - floor;
        if (range <= 0) return 100;
        int pct = (totalXp - floor) * 100 / range;
        return Math.max(0, Math.min(100, pct));
    }

    /** Nombre de points XP manquants pour gravir le niveau suivant */
    public int getXpToNextLevel() {
        if (getLevel() >= 5) return 0;
        return Math.max(0, getLevelCeilingXp() - totalXp);
    }

    /** Ajoute des XP au total (utilisé par ProgressionService après une réussite) */
    public void addXp(int xp) {
        if (xp > 0) {
            this.totalXp += xp;
        }
    }

    /** true si l'utilisateur a le rôle ADMIN (RG08) */
    public boolean isAdmin() {
        return role == UserRole.ADMIN;
    }

    // ------------------------------------------------------------------
    // Getters / Setters — conventions JavaBean (cours Partie 4)
    // ------------------------------------------------------------------
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }

    public String getGoogleId() { return googleId; }
    public void setGoogleId(String googleId) { this.googleId = googleId; }

    public String getFacebookId() { return facebookId; }
    public void setFacebookId(String facebookId) { this.facebookId = facebookId; }

    public UserRole getRole() { return role; }
    public void setRole(UserRole role) { this.role = role; }

    public int getTotalXp() { return totalXp; }
    public void setTotalXp(int totalXp) { this.totalXp = totalXp; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    // ------------------------------------------------------------------
    // equals/hashCode — requis pour utiliser un User dans une collection
    // (HashMap, Set...) et comparer deux sessions. On se base sur l'id.
    // ------------------------------------------------------------------
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof User u)) return false;
        return id != null && id.equals(u.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "User{id=" + id + ", username='" + username + "', role=" + role + ", xp=" + totalXp + "}";
    }
}
