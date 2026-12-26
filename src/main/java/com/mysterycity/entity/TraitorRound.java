package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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

    // Non sérialisé (cycle JSON)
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

    // Champs pour Le Traître selon le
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

    // Ouvre débat
    public void startDiscussion() {
        this.status = RoundStatus.DISCUSSION;
        this.discussionStart = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Ouvre vote
    public void startVoting() {
        this.status = RoundStatus.VOTING;
        this.discussionEnd = LocalDateTime.now();
        this.voteStart = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Termine le round
    public void complete() {
        this.status = RoundStatus.COMPLETED;
        this.voteEnd = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Saute le round
    public void skip() {
        this.status = RoundStatus.SKIPPED;
        this.updatedAt = LocalDateTime.now();
    }

    // Est-ce fini ?
    public boolean isDiscussionOver() {
        if (discussionStart == null) return false;
        LocalDateTime now = LocalDateTime.now();
        return now.isAfter(discussionStart.plusSeconds(discussionDuration));
    }

    // Est-ce fini ?
    public boolean isVotingOver() {
        if (voteStart == null) return false;
        LocalDateTime now = LocalDateTime.now();
        return now.isAfter(voteStart.plusSeconds(voteDuration));
    }

    // Retourne vote nombre
    public int getVoteCount() {
        return votes.size();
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

    // Retourne jeu session
    public GameSession getGameSession() {
        return gameSession;
    }

    // Définit jeu session
    public void setGameSession(GameSession gameSession) {
        this.gameSession = gameSession;
    }

    // Retourne round nombre
    public Integer getRoundNumber() {
        return roundNumber;
    }

    // Définit round nombre
    public void setRoundNumber(Integer roundNumber) {
        this.roundNumber = roundNumber;
    }

    // Retourne statut
    public RoundStatus getStatus() {
        return status;
    }

    // Définit statut
    public void setStatus(RoundStatus status) {
        this.status = status;
    }

    // Retourne discussion début
    public LocalDateTime getDiscussionStart() {
        return discussionStart;
    }

    // Définit discussion début
    public void setDiscussionStart(LocalDateTime discussionStart) {
        this.discussionStart = discussionStart;
    }

    // Retourne discussion fin
    public LocalDateTime getDiscussionEnd() {
        return discussionEnd;
    }

    // Définit discussion fin
    public void setDiscussionEnd(LocalDateTime discussionEnd) {
        this.discussionEnd = discussionEnd;
    }

    // Retourne vote début
    public LocalDateTime getVoteStart() {
        return voteStart;
    }

    // Définit vote début
    public void setVoteStart(LocalDateTime voteStart) {
        this.voteStart = voteStart;
    }

    // Retourne vote fin
    public LocalDateTime getVoteEnd() {
        return voteEnd;
    }

    // Définit vote fin
    public void setVoteEnd(LocalDateTime voteEnd) {
        this.voteEnd = voteEnd;
    }

    // Retourne discussion durée
    public Integer getDiscussionDuration() {
        return discussionDuration;
    }

    // Définit discussion durée
    public void setDiscussionDuration(Integer discussionDuration) {
        this.discussionDuration = discussionDuration;
    }

    // Retourne vote durée
    public Integer getVoteDuration() {
        return voteDuration;
    }

    // Définit vote durée
    public void setVoteDuration(Integer voteDuration) {
        this.voteDuration = voteDuration;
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

    // Retourne votes
    public List<TraitorVote> getVotes() {
        return votes;
    }

    // Définit votes
    public void setVotes(List<TraitorVote> votes) {
        this.votes = votes;
    }

    // Retourne égalité
    public Boolean getIsTie() {
        return isTie;
    }

    // Définit égalité
    public void setIsTie(Boolean isTie) {
        this.isTie = isTie;
    }

    // Retourne exclu joueur ID
    public Long getExcludedPlayerId() {
        return excludedPlayerId;
    }

    // Définit exclu joueur ID
    public void setExcludedPlayerId(Long excludedPlayerId) {
        this.excludedPlayerId = excludedPlayerId;
    }

    // Retourne enquêtes utilisé
    public Integer getInvestigationsUsed() {
        return investigationsUsed;
    }

    // Définit enquêtes utilisé
    public void setInvestigationsUsed(Integer investigationsUsed) {
        this.investigationsUsed = investigationsUsed;
    }

    // Retourne vote tentatives
    public Integer getVoteAttempts() {
        return voteAttempts;
    }

    // Définit vote tentatives
    public void setVoteAttempts(Integer voteAttempts) {
        this.voteAttempts = voteAttempts;
    }

    // Retourne démarré à
    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    // Définit démarré à
    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    // Retourne terminé à
    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    // Définit terminé à
    public void setEndedAt(LocalDateTime endedAt) {
        this.endedAt = endedAt;
    }

    // Représentation texte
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

