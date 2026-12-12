package com.mysterycity.model;

import jakarta.persistence.*;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;
import java.util.Objects;

/**
 * ============================================================================
 * Attempt — Entité JPA représentant une tentative d'un joueur sur un défi.
 * ============================================================================
 * Référence cahier des charges §13 (table attempts) et §12.2.
 *
 * Une tentative est créée à chaque fois qu'un joueur TERMINE un mini-jeu
 * (validation de ses réponses). RG03 : une tentative = 1 joueur + 1 défi.
 *
 * Attributs clés :
 *   - score      : 0 à 100 (calculé côté serveur uniquement, RG02)
 *   - success    : true si score >= seuil de réussite (60 pour quiz/logic)
 *   - xpEarned   : XP attribués (0 si étape déjà réussie avant — RG06)
 *   - completedAt: horodatage de la tentative
 *
 * Transaction (RG06 + Cahier §8 "Intégrité des données") :
 *   L'enregistrement de la tentative ET l'attribution des XP se font dans la
 *   MÊME transaction (méthode @Transactional du ProgressionService).
 *   Si l'attribution échoue, la tentative n'est pas non plus enregistrée.
 * ============================================================================
 */
@Entity
@Table(name = "attempts")
public class Attempt implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_attempt")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_user", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_challenge", nullable = false)
    private Challenge challenge;

    @Column(nullable = false)
    private int score;

    @Column(nullable = false)
    private boolean success;

    @Column(name = "xp_earned", nullable = false)
    private int xpEarned;

    @Column(name = "completed_at", nullable = false, updatable = false)
    private LocalDateTime completedAt;

    // ------------------------------------------------------------------
    // Hook JPA : horodateur automatiquement la tentative à la création
    // ------------------------------------------------------------------
    @PrePersist
    void onComplete() {
        if (completedAt == null) {
            completedAt = LocalDateTime.now();
        }
    }

    // ------------------------------------------------------------------
    // Constructeurs
    // ------------------------------------------------------------------
    public Attempt() { }

    public Attempt(User user, Challenge challenge, int score, boolean success, int xpEarned) {
        this.user = user;
        this.challenge = challenge;
        this.score = score;
        this.success = success;
        this.xpEarned = xpEarned;
    }

    // ------------------------------------------------------------------
    // Getters / Setters
    // ------------------------------------------------------------------
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public Challenge getChallenge() { return challenge; }
    public void setChallenge(Challenge challenge) { this.challenge = challenge; }

    public int getScore() { return score; }
    public void setScore(int score) { this.score = score; }

    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }

    public int getXpEarned() { return xpEarned; }
    public void setXpEarned(int xpEarned) { this.xpEarned = xpEarned; }

    public LocalDateTime getCompletedAt() { return completedAt; }
    public void setCompletedAt(LocalDateTime completedAt) { this.completedAt = completedAt; }

    /** Convertit LocalDateTime en java.util.Date pour JSTL fmt:formatDate (évite JspException) */
    @Transient
    public Date getCompletedAtDate() {
        if (completedAt == null) return null;
        return Date.from(completedAt.atZone(ZoneId.systemDefault()).toInstant());
    }

    /** Retourne la date formatée dd/MM/yyyy HH:mm directement pour EL */
    @Transient
    public String getFormattedCompletedAt() {
        if (completedAt == null) return "";
        return completedAt.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Attempt a)) return false;
        return id != null && id.equals(a.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Attempt{id=" + id + ", user=" + (user != null ? user.getId() : null) +
               ", challenge=" + (challenge != null ? challenge.getId() : null) +
               ", score=" + score + ", success=" + success + ", xp=" + xpEarned + "}";
    }
}
