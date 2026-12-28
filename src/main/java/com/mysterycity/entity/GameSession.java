package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "game_sessions")
@NamedQueries({
    @NamedQuery(name = "GameSession.findAll", query = "SELECT gs FROM GameSession gs"),
    @NamedQuery(name = "GameSession.findById", query = "SELECT gs FROM GameSession gs WHERE gs.id = :id"),
    @NamedQuery(name = "GameSession.findByType", query = "SELECT gs FROM GameSession gs WHERE gs.gameType = :gameType"),
    @NamedQuery(name = "GameSession.findByGameMode", query = "SELECT gs FROM GameSession gs WHERE gs.gameMode = :gameMode"),
    @NamedQuery(name = "GameSession.findByCreator", query = "SELECT gs FROM GameSession gs WHERE gs.creator.id = :creatorId")
})
public class GameSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "creator_id", nullable = false)
    private User creator;

    @Column(nullable = false, length = 100, unique = true)
    private String sessionCode; // Code unique pour rejoindre la session

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private GameType gameType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private GameMode gameMode = GameMode.SOLO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private SessionStatus status = SessionStatus.WAITING;

    @Column(nullable = false)
    private Integer maxPlayers = 10;

    @Column(nullable = false)
    private Integer minPlayers = 2;

    @Column(nullable = false)
    private Boolean isPublic = false;

    @Column(nullable = false)
    private Integer currentRound = 0;

    @Column(nullable = false)
    private Integer totalRounds = 5;

    @Column(name = "time_limit")
    private Integer timeLimit; // en secondes par round

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @Column(name = "game_result", length = 50)
    private String gameResult; // Résultat de la partie

    // Champs pour Le Traître selon le
    @Column(name = "debate_seconds")
    private Integer debateSeconds; // Durée du débat en secondes (60, 90, 120)

    @Column(name = "fill_with_bots")
    private Boolean fillWithBots = false; // Compléter avec des robots

    @Column(name = "winner_side", length = 50)
    private String winnerSide; // Côté vainqueur (INNOCENTS ou TRAITORS)

    @Column(name = "consecutive_ties")
    private Integer consecutiveTies = 0; // Égalités de votes consécutives

    // Phase courante et fin
    @Column(name = "current_phase", length = 30)
    private String currentPhase; // Phases de la partie

    @Column(name = "phase_ends_at")
    private LocalDateTime phaseEndsAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "gameSession", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<SessionPlayer> players = new ArrayList<>();

    @OneToMany(mappedBy = "gameSession", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<TraitorRound> traitorRounds = new ArrayList<>();

    // Enums
    public enum GameType {
        QUIZ,
        MEMORY,
        ENIGME,
        TRAITOR,
        ESCAPE_ROOM
    }

    public enum GameMode {
        SOLO,
        COLLECTIF,
        IA
    }

    public enum SessionStatus {
        LOBBY, // En attente de joueurs
                WAITING, // Alternative à LOBBY
                RUNNING, // Alternative à IN_PROGRESS
        IN_PROGRESS,
        COMPLETED,
                FINISHED, // Alternative à COMPLETED
        CANCELLED
    }

    // Constructeurs
    public GameSession() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        this.sessionCode = generateSessionCode();
    }

    public GameSession(User creator, GameType gameType) {
        this();
        this.creator = creator;
        this.gameType = gameType;
    }

    public GameSession(User creator, GameType gameType, GameMode gameMode) {
        this();
        this.creator = creator;
        this.gameType = gameType;
        this.gameMode = gameMode;
    }

    // Génère code de session
    private String generateSessionCode() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            code.append(chars.charAt((int) (Math.random() * chars.length())));
        }
        return code.toString();
    }

    // Démarre la partie
    public void start() {
        this.status = SessionStatus.IN_PROGRESS;
        this.startedAt = LocalDateTime.now();
        this.currentRound = 1;
        this.updatedAt = LocalDateTime.now();
    }

    // Termine la partie
    public void complete() {
        this.status = SessionStatus.COMPLETED;
        this.endedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Annule la partie
    public void cancel() {
        this.status = SessionStatus.CANCELLED;
        this.endedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Indique si annulée
    public boolean isCancelled() {
        return status == SessionStatus.CANCELLED;
    }

    // Round suivant
    public void nextRound() {
        if (this.currentRound < this.totalRounds) {
            this.currentRound++;
            this.updatedAt = LocalDateTime.now();
        }
    }

    // Peut démarrer
    public boolean canStart() {
        return nbJoueursActifs() >= minPlayers && status == SessionStatus.WAITING;
    }

    // Joueurs actifs
    public long nbJoueursActifs() {
        return players.stream()
                .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .count();
    }

    // Indique si pleine
    public boolean isFull() {
        return nbJoueursActifs() >= maxPlayers;
    }

    // Retourne joueur nombre
    public int getPlayerCount() {
        return (int) nbJoueursActifs();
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

    // Retourne créateur
    public User getCreator() {
        return creator;
    }

    // Définit créateur
    public void setCreator(User creator) {
        this.creator = creator;
    }

    // Retourne session code
    public String getSessionCode() {
        return sessionCode;
    }

    // Définit session code
    public void setSessionCode(String sessionCode) {
        this.sessionCode = sessionCode;
    }

    // Retourne jeu type
    public GameType getGameType() {
        return gameType;
    }

    // Définit jeu type
    public void setGameType(GameType gameType) {
        this.gameType = gameType;
    }

    // Retourne jeu mode
    public GameMode getGameMode() {
        return gameMode;
    }

    // Définit jeu mode
    public void setGameMode(GameMode gameMode) {
        this.gameMode = gameMode;
    }

    // Retourne statut
    public SessionStatus getStatus() {
        return status;
    }

    // Définit statut
    public void setStatus(SessionStatus status) {
        this.status = status;
    }

    // Retourne max joueurs
    public Integer getMaxPlayers() {
        return maxPlayers;
    }

    // Définit max joueurs
    public void setMaxPlayers(Integer maxPlayers) {
        this.maxPlayers = maxPlayers;
    }

    // Retourne min joueurs
    public Integer getMinPlayers() {
        return minPlayers;
    }

    // Définit min joueurs
    public void setMinPlayers(Integer minPlayers) {
        this.minPlayers = minPlayers;
    }

    // Retourne public
    public Boolean getIsPublic() {
        return isPublic;
    }

    // Définit public
    public void setIsPublic(Boolean isPublic) {
        this.isPublic = isPublic;
    }

    // Retourne courant round
    public Integer getCurrentRound() {
        return currentRound;
    }

    // Définit courant round
    public void setCurrentRound(Integer currentRound) {
        this.currentRound = currentRound;
    }

    // Retourne total rounds
    public Integer getTotalRounds() {
        return totalRounds;
    }

    // Définit total rounds
    public void setTotalRounds(Integer totalRounds) {
        this.totalRounds = totalRounds;
    }

    // Retourne temps limite
    public Integer getTimeLimit() {
        return timeLimit;
    }

    // Définit temps limite
    public void setTimeLimit(Integer timeLimit) {
        this.timeLimit = timeLimit;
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

    // Retourne jeu résultat
    public String getGameResult() {
        return gameResult;
    }

    // Définit jeu résultat
    public void setGameResult(String gameResult) {
        this.gameResult = gameResult;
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

    // Retourne joueurs
    public List<SessionPlayer> getPlayers() {
        return players;
    }

    // Définit joueurs
    public void setPlayers(List<SessionPlayer> players) {
        this.players = players;
    }

    // Retourne traître rounds
    public List<TraitorRound> getTraitorRounds() {
        return traitorRounds;
    }

    // Définit traître rounds
    public void setTraitorRounds(List<TraitorRound> traitorRounds) {
        this.traitorRounds = traitorRounds;
    }

    // Retourne débat secondes
    public Integer getDebateSeconds() {
        return debateSeconds;
    }

    // Définit débat secondes
    public void setDebateSeconds(Integer debateSeconds) {
        this.debateSeconds = debateSeconds;
    }

    // Retourne rempli avec bots
    public Boolean getFillWithBots() {
        return fillWithBots;
    }

    // Définit rempli avec bots
    public void setFillWithBots(Boolean fillWithBots) {
        this.fillWithBots = fillWithBots;
    }

    // Retourne gagnant côté
    public String getWinnerSide() {
        return winnerSide;
    }

    // Définit gagnant côté
    public void setWinnerSide(String winnerSide) {
        this.winnerSide = winnerSide;
    }

    // Retourne consécutifs égalités
    public Integer getConsecutiveTies() {
        return consecutiveTies;
    }

    // Définit consécutifs égalités
    public void setConsecutiveTies(Integer consecutiveTies) {
        this.consecutiveTies = consecutiveTies;
    }

    // Retourne courant phase
    public String getCurrentPhase() {
        return currentPhase;
    }

    // Définit courant phase
    public void setCurrentPhase(String currentPhase) {
        this.currentPhase = currentPhase;
    }

    // Retourne phase terminée à
    public LocalDateTime getPhaseEndsAt() {
        return phaseEndsAt;
    }

    // Définit phase terminée à
    public void setPhaseEndsAt(LocalDateTime phaseEndsAt) {
        this.phaseEndsAt = phaseEndsAt;
    }

    // Représentation texte
    @Override
    public String toString() {
        return "GameSession{" +
                "id=" + id +
                ", sessionCode='" + sessionCode + '\'' +
                ", gameType=" + gameType +
                ", status=" + status +
                ", currentRound=" + currentRound +
                ", playerCount=" + players.size() +
                '}';
    }
}

