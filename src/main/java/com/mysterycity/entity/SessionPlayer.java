package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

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

    // Non sérialisé (cycle JSON)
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
    private String mission; // Mission secrète Traître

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

    // Champs pour Le Traître selon le
    @Enumerated(EnumType.STRING)
    @Column(length = 50)
    private PlayerStatus status = PlayerStatus.ALIVE; // ALIVE, EXCLUDED, LEFT, REPLACED_BY_BOT

    @Column(name = "excluded_round")
    private Integer excludedRound; // Round auquel le joueur a été exclu

    @Column(name = "investigations_used")
    private Integer investigationsUsed = 0; // Enquêtes utilisées (max 2 par partie)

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

    // Enum pour le statut du joueur selon le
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

    // Attribue rôle aléatoire
    public void assignRandomRole() {
        PlayerRole[] roles = PlayerRole.values();
        this.role = roles[(int) (Math.random() * roles.length)];
    }

    // Élimine le joueur
    public void eliminate() {
        this.isAlive = false;
        this.isEliminated = true;
    }

    // Ajoute score
    public void addScore(int points) {
        this.score += points;
    }

    // Quitte la partie
    public void leave() {
        this.leftAt = LocalDateTime.now();
    }

    // Indique si actifs
    public boolean isActive() {
        return !isEliminated && leftAt == null;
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

    // Retourne joueur
    public User getPlayer() {
        return player;
    }

    // Définit joueur
    public void setPlayer(User player) {
        this.player = player;
    }

    // Retourne affiché nom
    public String getDisplayName() {
        return displayName;
    }

    // Définit affiché nom
    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    // Retourne bot
    public Boolean getIsBot() {
        return isBot;
    }

    // Définit bot
    public void setIsBot(Boolean isBot) {
        this.isBot = isBot;
    }

    // Retourne prêt
    public Boolean getIsReady() {
        return isReady;
    }

    // Définit prêt
    public void setIsReady(Boolean isReady) {
        this.isReady = isReady;
    }

    // Retourne rôle
    public PlayerRole getRole() {
        return role;
    }

    // Définit rôle
    public void setRole(PlayerRole role) {
        this.role = role;
    }

    // Retourne mission
    public String getMission() {
        return mission;
    }

    // Définit mission
    public void setMission(String mission) {
        this.mission = mission;
    }

    // Retourne mission tâche
    public String getMissionTask() {
        return missionTask;
    }

    // Définit mission tâche
    public void setMissionTask(String missionTask) {
        this.missionTask = missionTask;
    }

    // Retourne score
    public Integer getScore() {
        return score;
    }

    // Définit score
    public void setScore(Integer score) {
        this.score = score;
    }

    // Retourne XP gagné
    public Integer getXpEarned() {
        return xpEarned;
    }

    // Définit XP gagné
    public void setXpEarned(Integer xpEarned) {
        this.xpEarned = xpEarned;
    }

    // Retourne vivant
    public Boolean getIsAlive() {
        return isAlive;
    }

    // Définit vivant
    public void setIsAlive(Boolean isAlive) {
        this.isAlive = isAlive;
    }

    // Retourne éliminé
    public Boolean getIsEliminated() {
        return isEliminated;
    }

    // Définit éliminé
    public void setIsEliminated(Boolean isEliminated) {
        this.isEliminated = isEliminated;
    }

    // Retourne joint à
    public LocalDateTime getJoinedAt() {
        return joinedAt;
    }

    // Définit joint à
    public void setJoinedAt(LocalDateTime joinedAt) {
        this.joinedAt = joinedAt;
    }

    // Retourne gauche à
    public LocalDateTime getLeftAt() {
        return leftAt;
    }

    // Définit gauche à
    public void setLeftAt(LocalDateTime leftAt) {
        this.leftAt = leftAt;
    }

    // Retourne statut
    public PlayerStatus getStatus() {
        return status;
    }

    // Définit statut
    public void setStatus(PlayerStatus status) {
        this.status = status;
    }

    // Retourne exclu round
    public Integer getExcludedRound() {
        return excludedRound;
    }

    // Définit exclu round
    public void setExcludedRound(Integer excludedRound) {
        this.excludedRound = excludedRound;
    }

    // Retourne enquêtes utilisé
    public Integer getInvestigationsUsed() {
        return investigationsUsed;
    }

    // Définit enquêtes utilisé
    public void setInvestigationsUsed(Integer investigationsUsed) {
        this.investigationsUsed = investigationsUsed;
    }

    // Retourne dernier enquête round
    public Long getLastInvestigationRound() {
        return lastInvestigationRound;
    }

    // Définit dernier enquête round
    public void setLastInvestigationRound(Long lastInvestigationRound) {
        this.lastInvestigationRound = lastInvestigationRound;
    }

    // Représentation texte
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

