package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entité représentant un round du jeu "Le Traître".
 * Chaque round contient une phase de discussion et un vote.
 */
@Entity
@Table(name = "traitor_rounds")
@NamedQueries({
    @NamedQuery(name = "TraitorRound.findAll", query = "SELECT tr FROM TraitorRound tr"),
    @NamedQuery(name = "TraitorRound.findById", query = "SELECT tr FROM TraitorRound tr WHERE tr.id = :id"),
    @NamedQuery(name = "TraitorRound.findBySession", query = "SELECT tr FROM TraitorRound tr WHERE tr.gameSession.id = :sessionId"),
    @NamedQuery(name = "TraitorRound.findBySessionAndRoundNumber", query = "SELECT tr FROM TraitorRound tr WHERE tr.gameSession.id = :sessionId AND tr.roundNumber = :roundNumber"),
    @NamedQuery(name = "TraitorRound.findByStatus", query = "SELECT tr FROM TraitorRound tr WHERE tr.status = :status")
})
public class TraitorRound {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Non sérialisé : évite le cycle JSON GameSession → traitorRounds → gameSession
    @jakarta.json.bind.annotation.JsonbTransient
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "session_id", nullable = false)
    private GameSession gameSession;

    @Column(nullable = false)
    private Integer roundNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private RoundStatus status = RoundStatus.DISCUSSION;

    @Column(name = "discussion_start")
    private LocalDateTime discussionStart;

    @Column(name = "discussion_end")
    private LocalDateTime discussionEnd;

    @Column(name = "vote_start")
    private LocalDateTime voteStart;

    @Column(name = "vote_end")
    private LocalDateTime voteEnd;

    @Column(name = "discussion_duration")
    private Integer discussionDuration = 60; // en secondes

    @Column(name = "vote_duration")
    private Integer voteDuration = 30; // en secondes

    // Champs pour Le Traître selon le cahier des charges Partie D
    @Column(name = "is_tie")
    private Boolean isTie = false; // Égalité de votes

    @Column(name = "excluded_player_id")
    private Long excludedPlayerId; // ID du joueur exclu dans ce round

    @Column(name = "investigations_used")
    private Integer investigationsUsed = 0; // Nombre d'enquêtes utilisées dans ce round

    @Column(name = "vote_attempts")
    private Integer voteAttempts = 0; // 0 = 1er vote, 1 = re-vote après égalité

    @Column(name = "started_at")
    private LocalDateTime startedAt; // Heure de début du round

    @Column(name = "ended_at")
    private LocalDateTime endedAt; // Heure de fin du round

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Relations
    @OneToMany(mappedBy = "traitorRound", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<TraitorVote> votes = new ArrayList<>();

    // Enum pour les statuts du round
    public enum RoundStatus {
        DISCUSSION,
        VOTING,
        COMPLETED,
        SKIPPED
    }

    // Constructeurs
    public TraitorRound() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public TraitorRound(GameSession gameSession, Integer roundNumber) {
        this();
        this.gameSession = gameSession;
        this.roundNumber = roundNumber;
    }

    /**
     * Démarre la phase de discussion.
     */
    public void startDiscussion() {
        this.status = RoundStatus.DISCUSSION;
        this.discussionStart = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Termine la phase de discussion et commence le vote.
     */
    public void startVoting() {
        this.status = RoundStatus.VOTING;
        this.discussionEnd = LocalDateTime.now();
        this.voteStart = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Termine le round.
     */
    public void complete() {
        this.status = RoundStatus.COMPLETED;
        this.voteEnd = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Saute ce round.
     */
    public void skip() {
        this.status = RoundStatus.SKIPPED;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Vérifie si la phase de discussion est terminée.
     */
    public boolean isDiscussionOver() {
        if (discussionStart == null) return false;
        LocalDateTime now = LocalDateTime.now();
        return now.isAfter(discussionStart.plusSeconds(discussionDuration));
    }

    /**
     * Vérifie si la phase de vote est terminée.
     */
    public boolean isVotingOver() {
        if (voteStart == null) return false;
        LocalDateTime now = LocalDateTime.now();
        return now.isAfter(voteStart.plusSeconds(voteDuration));
    }

    /**
     * Retourne le nombre de votes enregistrés pour ce round.
     */
    public int getVoteCount() {
        return votes.size();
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

    public GameSession getGameSession() {
        return gameSession;
    }

    public void setGameSession(GameSession gameSession) {
        this.gameSession = gameSession;
    }

    public Integer getRoundNumber() {
        return roundNumber;
    }

    public void setRoundNumber(Integer roundNumber) {
        this.roundNumber = roundNumber;
    }

    public RoundStatus getStatus() {
        return status;
    }

    public void setStatus(RoundStatus status) {
        this.status = status;
    }

    public LocalDateTime getDiscussionStart() {
        return discussionStart;
    }

    public void setDiscussionStart(LocalDateTime discussionStart) {
        this.discussionStart = discussionStart;
    }

    public LocalDateTime getDiscussionEnd() {
        return discussionEnd;
    }

    public void setDiscussionEnd(LocalDateTime discussionEnd) {
        this.discussionEnd = discussionEnd;
    }

    public LocalDateTime getVoteStart() {
        return voteStart;
    }

    public void setVoteStart(LocalDateTime voteStart) {
        this.voteStart = voteStart;
    }

    public LocalDateTime getVoteEnd() {
        return voteEnd;
    }

    public void setVoteEnd(LocalDateTime voteEnd) {
        this.voteEnd = voteEnd;
    }

    public Integer getDiscussionDuration() {
        return discussionDuration;
    }

    public void setDiscussionDuration(Integer discussionDuration) {
        this.discussionDuration = discussionDuration;
    }

    public Integer getVoteDuration() {
        return voteDuration;
    }

    public void setVoteDuration(Integer voteDuration) {
        this.voteDuration = voteDuration;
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

    public List<TraitorVote> getVotes() {
        return votes;
    }

    public void setVotes(List<TraitorVote> votes) {
        this.votes = votes;
    }

    public Boolean getIsTie() {
        return isTie;
    }

    public void setIsTie(Boolean isTie) {
        this.isTie = isTie;
    }

    public Long getExcludedPlayerId() {
        return excludedPlayerId;
    }

    public void setExcludedPlayerId(Long excludedPlayerId) {
        this.excludedPlayerId = excludedPlayerId;
    }

    public Integer getInvestigationsUsed() {
        return investigationsUsed;
    }

    public void setInvestigationsUsed(Integer investigationsUsed) {
        this.investigationsUsed = investigationsUsed;
    }

    public Integer getVoteAttempts() {
        return voteAttempts;
    }

    public void setVoteAttempts(Integer voteAttempts) {
        this.voteAttempts = voteAttempts;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(LocalDateTime endedAt) {
        this.endedAt = endedAt;
    }

    @Override
    public String toString() {
        return "TraitorRound{" +
                "id=" + id +
                ", roundNumber=" + roundNumber +
                ", status=" + status +
                ", voteCount=" + votes.size() +
                '}';
    }
}
