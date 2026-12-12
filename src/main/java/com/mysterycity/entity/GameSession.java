package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entité représentant une session de jeu (Solo, Collectif ou IA).
 * Modes: SOLO (Quiz, Memory, Enigmes), COLLECTIF (Le Traître, Escape Room), IA (jouer contre bot).
 */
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
    private String gameResult; // Résultat de la partie (TRAITORS_WIN, INNOCENTS_WIN, ESCAPED, TIME_OUT)

    // Champs pour Le Traître selon le cahier des charges Partie D
    @Column(name = "debate_seconds")
    private Integer debateSeconds; // Durée du débat en secondes (60, 90, 120)

    @Column(name = "fill_with_bots")
    private Boolean fillWithBots = false; // Compléter avec des robots

    @Column(name = "winner_side", length = 50)
    private String winnerSide; // Côté vainqueur (INNOCENTS ou TRAITORS)

    @Column(name = "consecutive_ties")
    private Integer consecutiveTies = 0; // Égalités de votes consécutives (D.9)

    // Moteur de phases serveur (TB-04/BK-25) : phase courante et heure de fin
    @Column(name = "current_phase", length = 30)
    private String currentPhase; // INSTRUCTIONS, ROLE_REVEAL, INVESTIGATION, DEBATE, VOTE, RESULT

    @Column(name = "phase_ends_at")
    private LocalDateTime phaseEndsAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Relations (EAGER : petites collections, évite LazyInitializationException
    // lors de la sérialisation JSON hors transaction — resources et WebSocket)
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
        LOBBY,     // En attente de joueurs
        WAITING,   // Alternative à LOBBY
        RUNNING,   // Alternative à IN_PROGRESS
        IN_PROGRESS,
        COMPLETED,
        FINISHED,  // Alternative à COMPLETED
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

    /**
     * Génère un code unique de 6 caractères pour rejoindre la session.
     */
    private String generateSessionCode() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            code.append(chars.charAt((int) (Math.random() * chars.length())));
        }
        return code.toString();
    }

    /**
     * Démarre la session de jeu.
     */
    public void start() {
        this.status = SessionStatus.IN_PROGRESS;
        this.startedAt = LocalDateTime.now();
        this.currentRound = 1;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Termine la session de jeu.
     */
    public void complete() {
        this.status = SessionStatus.COMPLETED;
        this.endedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Annule la session de jeu.
     */
    public void cancel() {
        this.status = SessionStatus.CANCELLED;
        this.endedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Vérifie si la session est annulée.
     */
    public boolean isCancelled() {
        return status == SessionStatus.CANCELLED;
    }

    /**
     * Passe au round suivant.
     */
    public void nextRound() {
        if (this.currentRound < this.totalRounds) {
            this.currentRound++;
            this.updatedAt = LocalDateTime.now();
        }
    }

    /**
     * Vérifie si la session peut démarrer (nombre minimum de joueurs atteint).
     */
    public boolean canStart() {
        return nbJoueursActifs() >= minPlayers && status == SessionStatus.WAITING;
    }

    /**
     * Joueurs encore présents dans la room (ni partis, ni remplacés, ni exclus).
     * Les SessionPlayer LEFT/REPLACED_BY_BOT restent en base pour l'historique
     * et les votes — ils ne comptent plus dans les places occupées.
     */
    public long nbJoueursActifs() {
        return players.stream()
                .filter(p -> p.getStatus() == SessionPlayer.PlayerStatus.ALIVE)
                .count();
    }

    /**
     * Vérifie si la session est pleine.
     */
    public boolean isFull() {
        return nbJoueursActifs() >= maxPlayers;
    }

    /**
     * Retourne le nombre de joueurs connectés.
     */
    public int getPlayerCount() {
        return (int) nbJoueursActifs();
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

    public User getCreator() {
        return creator;
    }

    public void setCreator(User creator) {
        this.creator = creator;
    }

    public String getSessionCode() {
        return sessionCode;
    }

    public void setSessionCode(String sessionCode) {
        this.sessionCode = sessionCode;
    }

    public GameType getGameType() {
        return gameType;
    }

    public void setGameType(GameType gameType) {
        this.gameType = gameType;
    }

    public GameMode getGameMode() {
        return gameMode;
    }

    public void setGameMode(GameMode gameMode) {
        this.gameMode = gameMode;
    }

    public SessionStatus getStatus() {
        return status;
    }

    public void setStatus(SessionStatus status) {
        this.status = status;
    }

    public Integer getMaxPlayers() {
        return maxPlayers;
    }

    public void setMaxPlayers(Integer maxPlayers) {
        this.maxPlayers = maxPlayers;
    }

    public Integer getMinPlayers() {
        return minPlayers;
    }

    public void setMinPlayers(Integer minPlayers) {
        this.minPlayers = minPlayers;
    }

    public Boolean getIsPublic() {
        return isPublic;
    }

    public void setIsPublic(Boolean isPublic) {
        this.isPublic = isPublic;
    }

    public Integer getCurrentRound() {
        return currentRound;
    }

    public void setCurrentRound(Integer currentRound) {
        this.currentRound = currentRound;
    }

    public Integer getTotalRounds() {
        return totalRounds;
    }

    public void setTotalRounds(Integer totalRounds) {
        this.totalRounds = totalRounds;
    }

    public Integer getTimeLimit() {
        return timeLimit;
    }

    public void setTimeLimit(Integer timeLimit) {
        this.timeLimit = timeLimit;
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

    public String getGameResult() {
        return gameResult;
    }

    public void setGameResult(String gameResult) {
        this.gameResult = gameResult;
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

    public List<SessionPlayer> getPlayers() {
        return players;
    }

    public void setPlayers(List<SessionPlayer> players) {
        this.players = players;
    }

    public List<TraitorRound> getTraitorRounds() {
        return traitorRounds;
    }

    public void setTraitorRounds(List<TraitorRound> traitorRounds) {
        this.traitorRounds = traitorRounds;
    }

    public Integer getDebateSeconds() {
        return debateSeconds;
    }

    public void setDebateSeconds(Integer debateSeconds) {
        this.debateSeconds = debateSeconds;
    }

    public Boolean getFillWithBots() {
        return fillWithBots;
    }

    public void setFillWithBots(Boolean fillWithBots) {
        this.fillWithBots = fillWithBots;
    }

    public String getWinnerSide() {
        return winnerSide;
    }

    public void setWinnerSide(String winnerSide) {
        this.winnerSide = winnerSide;
    }

    public Integer getConsecutiveTies() {
        return consecutiveTies;
    }

    public void setConsecutiveTies(Integer consecutiveTies) {
        this.consecutiveTies = consecutiveTies;
    }

    public String getCurrentPhase() {
        return currentPhase;
    }

    public void setCurrentPhase(String currentPhase) {
        this.currentPhase = currentPhase;
    }

    public LocalDateTime getPhaseEndsAt() {
        return phaseEndsAt;
    }

    public void setPhaseEndsAt(LocalDateTime phaseEndsAt) {
        this.phaseEndsAt = phaseEndsAt;
    }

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
