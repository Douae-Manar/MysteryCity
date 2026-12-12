package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Entité représentant un vote lors d'un round de "Le Traître".
 * Conforme au schéma D.10 : voter_player_id et target_player_id référencent session_players.
 * target peut être null pour un vote "Passer".
 */
@Entity
@Table(name = "traitor_votes",
        uniqueConstraints = @UniqueConstraint(columnNames = {"round_id", "voter_player_id"}))
@NamedQueries({
    @NamedQuery(name = "TraitorVote.findAll", query = "SELECT tv FROM TraitorVote tv"),
    @NamedQuery(name = "TraitorVote.findById", query = "SELECT tv FROM TraitorVote tv WHERE tv.id = :id"),
    @NamedQuery(name = "TraitorVote.findByRoundAndVoter", query = "SELECT tv FROM TraitorVote tv WHERE tv.traitorRound.id = :roundId AND tv.voter.id = :voterId")
})
public class TraitorVote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Non sérialisé : évite le cycle JSON TraitorRound → votes → traitorRound
    @jakarta.json.bind.annotation.JsonbTransient
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "round_id", nullable = false)
    private TraitorRound traitorRound;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "voter_player_id", nullable = false)
    private SessionPlayer voter;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "target_player_id")
    private SessionPlayer target; // null = vote "Passer"

    @Column(name = "cast_at", nullable = false)
    private LocalDateTime castAt;

    // Constructeurs
    public TraitorVote() {
        this.castAt = LocalDateTime.now();
    }

    public TraitorVote(TraitorRound traitorRound, SessionPlayer voter, SessionPlayer target) {
        this();
        this.traitorRound = traitorRound;
        this.voter = voter;
        this.target = target;
    }

    // Getters et Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public TraitorRound getTraitorRound() {
        return traitorRound;
    }

    public void setTraitorRound(TraitorRound traitorRound) {
        this.traitorRound = traitorRound;
    }

    public SessionPlayer getVoter() {
        return voter;
    }

    public void setVoter(SessionPlayer voter) {
        this.voter = voter;
    }

    public SessionPlayer getTarget() {
        return target;
    }

    public void setTarget(SessionPlayer target) {
        this.target = target;
    }

    public LocalDateTime getCastAt() {
        return castAt;
    }

    public void setCastAt(LocalDateTime castAt) {
        this.castAt = castAt;
    }

    @Override
    public String toString() {
        return "TraitorVote{" +
                "id=" + id +
                ", voter=" + (voter != null ? voter.getDisplayName() : "?") +
                ", target=" + (target != null ? target.getDisplayName() : "Passer") +
                '}';
    }
}
