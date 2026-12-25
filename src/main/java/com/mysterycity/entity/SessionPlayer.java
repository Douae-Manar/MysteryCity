package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Entité représentant un joueur dans une session de jeu collective.
 * Stocke le rôle du joueur (pour Le Traître) et son score dans la session.
 */
@Entity
@Table(name = "session_players")
@NamedQueries({
    @NamedQuery(name = "SessionPlayer.findAll", query = "SELECT sp FROM SessionPlayer sp"),
    @NamedQuery(name = "SessionPlayer.findById", query = "SELECT sp FROM SessionPlayer sp WHERE sp.id = :id"),
    @NamedQuery(name = "SessionPlayer.findBySession", query = "SELECT sp FROM SessionPlayer sp WHERE sp.gameSession.id = :sessionId"),
    @NamedQuery(name = "SessionPlayer.findByPlayer", query = "SELECT sp FROM SessionPlayer sp WHERE sp.player.id = :playerId"),
    @NamedQuery(name = "SessionPlayer.findBySessionAndPlayer", query = "SELECT sp FROM SessionPlayer sp WHERE sp.gameSession.id = :sessionId AND sp.player.id = :playerId"),
    @NamedQuery(name = "SessionPlayer.findByRole", query = "SELECT sp FROM SessionPlayer sp WHERE sp.role = :role")
})
public class SessionPlayer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Non sérialisé : évite le cycle JSON GameSession → players → gameSession
    @jakarta.json.bind.annotation.JsonbTransient
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "session_id", nullable = false)
    private GameSession gameSession;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "player_id")
    private User player; // null pour les joueurs IA

    @Column(length = 100)
    private String displayName; // Pseudo du joueur (humain ou IA)

    @Column(nullable = false)
    private Boolean isBot = false; // true pour les joueurs IA

    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private PlayerRole role; // Pour Le Traître: CITIZEN, DETECTIVE, TRAITOR

    @Column(length = 500)
    private String mission; // Mission secrète (Traître) — null pour les traîtres

    @Column(name = "mission_task", columnDefinition = "TEXT")
    private String missionTask; // Tâche interactive JSON (preuve de mission)

    @Column(nullable = false)
    private Integer score = 0;

    @Column(nullable = false)
    private Integer xpEarned = 0;

    @Column(nullable = false)
    private Boolean isReady = false; // Pour le lobby

    @Column(nullable = false)
    private Boolean isAlive = true; // Pour Le Traître: joueur toujours en jeu

    @Column(nullable = false)
    private Boolean isEliminated = false;

    // Champs pour Le Traître selon le cahier des charges Partie D
    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private PlayerStatus status = PlayerStatus.ALIVE; // ALIVE, EXCLUDED, LEFT, REPLACED_BY_BOT

    @Column(name = "excluded_round")
    private Integer excludedRound; // Round auquel le joueur a été exclu

    @Column(name = "investigations_used")
    private Integer investigationsUsed = 0; // Enquêtes utilisées (max 2 par partie, D.1)

    @Column(name = "last_investigation_round")
    private Long lastInvestigationRound; // ID du round de la dernière enquête (1 par round)

    @Column(name = "joined_at", nullable = false, updatable = false)
    private LocalDateTime joinedAt;

    @Column(name = "left_at")
    private LocalDateTime leftAt;

    // Enum pour les rôles dans Le Traître
    public enum PlayerRole {
        CITIZEN,
        DETECTIVE,
        TRAITOR,
        PLAYER // Pour Escape Room (tous les joueurs sont égaux)
    }

    // Enum pour le statut du joueur selon le cahier des charges Partie D
    public enum PlayerStatus {
        ALIVE,
        EXCLUDED,
        LEFT,
        REPLACED_BY_BOT
    }

    // Constructeurs
    public SessionPlayer() {
        this.joinedAt = LocalDateTime.now();
    }

    public SessionPlayer(GameSession gameSession, User player) {
        this();
        this.gameSession = gameSession;
        this.player = player;
        this.displayName = player != null ? player.getUsername() : null;
    }

    public SessionPlayer(GameSession gameSession, User player, PlayerRole role) {
        this(gameSession, player);
        this.role = role;
    }

    public SessionPlayer(GameSession gameSession, String displayName, boolean isBot) {
        this();
        this.gameSession = gameSession;
        this.displayName = displayName;
        this.isBot = isBot;
    }

    /**
     * Attribue un rôle aléatoire au joueur (pour Le Traître).
     */
    public void assignRandomRole() {
        PlayerRole[] roles = PlayerRole.values();
        this.role = roles[(int) (Math.random() * roles.length)];
    }

    /**
     * Élimine le joueur du jeu (pour Le Traître).
     */
    public void eliminate() {
        this.isAlive = false;
        this.isEliminated = true;
    }

    /**
     * Ajoute des points au score du joueur.
     */
    public void addScore(int points) {
        this.score += points;
    }

    /**
     * Enregistre le moment où le joueur quitte la session.
     */
    public void leave() {
        this.leftAt = LocalDateTime.now();
    }

    /**
     * Vérifie si le joueur est encore actif dans la session.
     */
    public boolean isActive() {
        return !isEliminated && leftAt == null;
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

    public User getPlayer() {
        return player;
    }

    public void setPlayer(User player) {
        this.player = player;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public Boolean getIsBot() {
        return isBot;
    }

    public void setIsBot(Boolean isBot) {
        this.isBot = isBot;
    }

    public Boolean getIsReady() {
        return isReady;
    }

    public void setIsReady(Boolean isReady) {
        this.isReady = isReady;
    }

    public PlayerRole getRole() {
        return role;
    }

    public void setRole(PlayerRole role) {
        this.role = role;
    }

    public String getMission() {
        return mission;
    }

    public void setMission(String mission) {
        this.mission = mission;
    }

    public String getMissionTask() {
        return missionTask;
    }

    public void setMissionTask(String missionTask) {
        this.missionTask = missionTask;
    }

    public Integer getScore() {
        return score;
    }

    public void setScore(Integer score) {
        this.score = score;
    }

    public Integer getXpEarned() {
        return xpEarned;
    }

    public void setXpEarned(Integer xpEarned) {
        this.xpEarned = xpEarned;
    }

    public Boolean getIsAlive() {
        return isAlive;
    }

    public void setIsAlive(Boolean isAlive) {
        this.isAlive = isAlive;
    }

    public Boolean getIsEliminated() {
        return isEliminated;
    }

    public void setIsEliminated(Boolean isEliminated) {
        this.isEliminated = isEliminated;
    }

    public LocalDateTime getJoinedAt() {
        return joinedAt;
    }

    public void setJoinedAt(LocalDateTime joinedAt) {
        this.joinedAt = joinedAt;
    }

    public LocalDateTime getLeftAt() {
        return leftAt;
    }

    public void setLeftAt(LocalDateTime leftAt) {
        this.leftAt = leftAt;
    }

    public PlayerStatus getStatus() {
        return status;
    }

    public void setStatus(PlayerStatus status) {
        this.status = status;
    }

    public Integer getExcludedRound() {
        return excludedRound;
    }

    public void setExcludedRound(Integer excludedRound) {
        this.excludedRound = excludedRound;
    }

    public Integer getInvestigationsUsed() {
        return investigationsUsed;
    }

    public void setInvestigationsUsed(Integer investigationsUsed) {
        this.investigationsUsed = investigationsUsed;
    }

    public Long getLastInvestigationRound() {
        return lastInvestigationRound;
    }

    public void setLastInvestigationRound(Long lastInvestigationRound) {
        this.lastInvestigationRound = lastInvestigationRound;
    }

    @Override
    public String toString() {
        return "SessionPlayer{" +
                "id=" + id +
                ", role=" + role +
                ", score=" + score +
                ", isAlive=" + isAlive +
                ", isEliminated=" + isEliminated +
                '}';
    }
}
