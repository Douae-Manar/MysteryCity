package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "traitor_votes")
@NamedQueries({
    @NamedQuery(name = "TraitorVote.findAll", query = "SELECT tv FROM TraitorVote tv"),
    @NamedQuery(name = "TraitorVote.findById", query = "SELECT tv FROM TraitorVote tv WHERE tv.id = :id"),
    @NamedQuery(name = "TraitorVote.findByRoundAndVoter", query = "SELECT tv FROM TraitorVote tv WHERE tv.traitorRound.id = :roundId AND tv.voter.id = :voterId")
})
public class TraitorVote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Non sérialisé (cycle JSON)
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

    // Définit ID
    public void setId(Long id) {
        this.id = id;
    }

    // Retourne traître round
    public TraitorRound getTraitorRound() {
        return traitorRound;
    }

    // Définit traître round
    public void setTraitorRound(TraitorRound traitorRound) {
        this.traitorRound = traitorRound;
    }

    // Retourne voter
    public SessionPlayer getVoter() {
        return voter;
    }

    // Définit voter
    public void setVoter(SessionPlayer voter) {
        this.voter = voter;
    }

    // Retourne cible
    public SessionPlayer getTarget() {
        return target;
    }

    // Définit cible
    public void setTarget(SessionPlayer target) {
        this.target = target;
    }

    // Retourne lancé à
    public LocalDateTime getCastAt() {
        return castAt;
    }

    // Définit lancé à
    public void setCastAt(LocalDateTime castAt) {
        this.castAt = castAt;
    }

    // Représentation texte
    @Override
    public String toString() {
        return "TraitorVote{" +
                "id=" + id +
                ", voter=" + (voter != null ? voter.getDisplayName() : "?") +
                ", target=" + (target != null ? target.getDisplayName() : "Passer") +
                '}';
    }
}

