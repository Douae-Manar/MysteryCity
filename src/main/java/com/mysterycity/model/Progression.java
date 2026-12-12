package com.mysterycity.model;

import com.mysterycity.enums.ProgressionStatus;
import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Objects;

/**
 * ============================================================================
 * Progression — État d'une étape pour un joueur donné.
 * ============================================================================
 * Référence cahier des charges §13 (table progression) et §12.2.
 *
 * Cette entité est le COEUR du travail du Membre 2 :
 *   - permet au tableau de bord (Membre 1) d'afficher l'état des étapes
 *   - gère le déblocage (RG05) : une étape n'est AVAILABLE que si la
 *     précédente est COMPLETED.
 *   - gère l'attribution unique des XP (RG06) via le drapeau reward_given.
 *
 * Clé primaire composée (id_user, id_challenge) : on n'a qu'une seule ligne
 * progression par couple (joueur, défi). C'est une @IdClass "légère"
 * implémentée via @EmbeddedId pour rester simple.
 *
 * Mise en œuvre : on utilise une classe interne statique ProgressionId
 * annotée @Embeddable.
 * ============================================================================
 */
@Entity
@Table(name = "progression")
public class Progression implements Serializable {

    private static final long serialVersionUID = 1L;

    @EmbeddedId
    private ProgressionId id;

    @MapsId("userId")      // partie de la clé composée = FK vers User
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_user")
    private User user;

    @MapsId("challengeId") // partie de la clé composée = FK vers Challenge
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_challenge")
    private Challenge challenge;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private ProgressionStatus status = ProgressionStatus.LOCKED;

    @Column(name = "best_score", nullable = false)
    private int bestScore;

    @Column(name = "reward_given", nullable = false)
    private boolean rewardGiven;

    // ------------------------------------------------------------------
    // Classe embarquée = clé primaire composée
    // ------------------------------------------------------------------
    @Embeddable
    public static class ProgressionId implements Serializable {
        private static final long serialVersionUID = 1L;

        @Column(name = "id_user")
        private Long userId;

        @Column(name = "id_challenge")
        private Long challengeId;

        public ProgressionId() { }

        public ProgressionId(Long userId, Long challengeId) {
            this.userId = userId;
            this.challengeId = challengeId;
        }

        public Long getUserId() { return userId; }
        public void setUserId(Long userId) { this.userId = userId; }

        public Long getChallengeId() { return challengeId; }
        public void setChallengeId(Long challengeId) { this.challengeId = challengeId; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof ProgressionId p)) return false;
            return Objects.equals(userId, p.userId) && Objects.equals(challengeId, p.challengeId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(userId, challengeId);
        }
    }

    // ------------------------------------------------------------------
    // Constructeurs
    // ------------------------------------------------------------------
    public Progression() {
        this.id = new ProgressionId();
    }

    public Progression(User user, Challenge challenge) {
        this.user = user;
        this.challenge = challenge;
        this.id = new ProgressionId(user.getId(), challenge.getId());
    }

    // ------------------------------------------------------------------
    // Méthodes utilitaires
    // ------------------------------------------------------------------

    /** true si l'étape peut être lancée par le joueur (status == AVAILABLE) */
    public boolean canStart() {
        return status == ProgressionStatus.AVAILABLE;
    }

    /** true si l'étape est déjà réussie (status == COMPLETED) */
    public boolean isCompleted() {
        return status == ProgressionStatus.COMPLETED;
    }

    // ------------------------------------------------------------------
    // Getters / Setters
    // ------------------------------------------------------------------
    public ProgressionId getId() { return id; }
    public void setId(ProgressionId id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public Challenge getChallenge() { return challenge; }
    public void setChallenge(Challenge challenge) { this.challenge = challenge; }

    public ProgressionStatus getStatus() { return status; }
    public void setStatus(ProgressionStatus status) { this.status = status; }

    public int getBestScore() { return bestScore; }
    public void setBestScore(int bestScore) { this.bestScore = bestScore; }

    public boolean isRewardGiven() { return rewardGiven; }
    public void setRewardGiven(boolean rewardGiven) { this.rewardGiven = rewardGiven; }

    @Override
    public String toString() {
        return "Progression{user=" + (user != null ? user.getId() : null) +
               ", challenge=" + (challenge != null ? challenge.getId() : null) +
               ", status=" + status + ", best=" + bestScore + ", reward=" + rewardGiven + "}";
    }
}
