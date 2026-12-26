package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "escape_puzzles")
@NamedQueries({
    @NamedQuery(name = "EscapePuzzle.findAll", query = "SELECT ep FROM EscapePuzzle ep"),
    @NamedQuery(name = "EscapePuzzle.findById", query = "SELECT ep FROM EscapePuzzle ep WHERE ep.id = :id"),
    @NamedQuery(name = "EscapePuzzle.findBySession", query = "SELECT ep FROM EscapePuzzle ep WHERE ep.gameSession.id = :sessionId"),
    @NamedQuery(name = "EscapePuzzle.findByStatus", query = "SELECT ep FROM EscapePuzzle ep WHERE ep.status = :status"),
    @NamedQuery(name = "EscapePuzzle.findBySessionAndOrder", query = "SELECT ep FROM EscapePuzzle ep WHERE ep.gameSession.id = :sessionId AND ep.puzzleOrder = :puzzleOrder")
})
public class EscapePuzzle {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "session_id", nullable = false)
    private GameSession gameSession;

    @NotBlank(message = "Le titre de l'énigme est obligatoire")
    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(columnDefinition = "TEXT")
    private String solution;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private PuzzleStatus status = PuzzleStatus.LOCKED;

    @Column(nullable = false)
    private Integer puzzleOrder = 0;

    @Column(name = "time_limit")
    private Integer timeLimit; // en secondes

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "solved_at")
    private LocalDateTime solvedAt;

    // Essais ratés partagés
    @Column(name = "wrong_attempts")
    private Integer wrongAttempts = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Relations non sérialisées
    @jakarta.json.bind.annotation.JsonbTransient
    @OneToMany(mappedBy = "escapePuzzle", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<EscapeClue> clues = new ArrayList<>();

    // Enum pour les statuts de l'énigme
    public enum PuzzleStatus {
        LOCKED,
        IN_PROGRESS,
        SOLVED,
        SKIPPED
    }

    // Constructeurs
    public EscapePuzzle() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public EscapePuzzle(GameSession gameSession, String title, Integer puzzleOrder) {
        this();
        this.gameSession = gameSession;
        this.title = title;
        this.puzzleOrder = puzzleOrder;
    }

    // Démarre le puzzle
    public void start() {
        this.status = PuzzleStatus.IN_PROGRESS;
        this.startedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Résout le puzzle
    public void solve() {
        this.status = PuzzleStatus.SOLVED;
        this.solvedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    // Passe le puzzle
    public void skip() {
        this.status = PuzzleStatus.SKIPPED;
        this.updatedAt = LocalDateTime.now();
    }

    // Vérifie solution
    public boolean checkSolution(String userSolution) {
        if (solution == null || userSolution == null) return false;
        String saisie = normaliser(userSolution);
        if (saisie.isEmpty()) return false;
        for (String alternative : solution.split("[|;\\n]")) {
            if (normaliser(alternative).equals(saisie)) return true;
        }
        return false;
    }

    // Normalise le texte
    private static String normaliser(String s) {
        return Normalizer.normalize(s.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("\\s+", " ");
    }

    // Retourne temps dépensé
    public Long getTimeSpent() {
        if (startedAt == null) return 0L;
        LocalDateTime end = solvedAt != null ? solvedAt : LocalDateTime.now();
        return java.time.Duration.between(startedAt, end).getSeconds();
    }

    // Est-ce fini ?
    public boolean isTimeOver() {
        if (timeLimit == null || startedAt == null) return false;
        LocalDateTime now = LocalDateTime.now();
        return now.isAfter(startedAt.plusSeconds(timeLimit));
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

    // Retourne titre
    public String getTitle() {
        return title;
    }

    // Définit titre
    public void setTitle(String title) {
        this.title = title;
    }

    // Retourne description
    public String getDescription() {
        return description;
    }

    // Définit description
    public void setDescription(String description) {
        this.description = description;
    }

    // Retourne solution
    public String getSolution() {
        return solution;
    }

    // Définit solution
    public void setSolution(String solution) {
        this.solution = solution;
    }

    // Retourne statut
    public PuzzleStatus getStatus() {
        return status;
    }

    // Définit statut
    public void setStatus(PuzzleStatus status) {
        this.status = status;
    }

    // Retourne puzzle ordre
    public Integer getPuzzleOrder() {
        return puzzleOrder;
    }

    // Définit puzzle ordre
    public void setPuzzleOrder(Integer puzzleOrder) {
        this.puzzleOrder = puzzleOrder;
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

    // Retourne résolu à
    public LocalDateTime getSolvedAt() {
        return solvedAt;
    }

    // Définit résolu à
    public void setSolvedAt(LocalDateTime solvedAt) {
        this.solvedAt = solvedAt;
    }

    // Retourne mauvais tentatives
    public int getWrongAttempts() {
        return wrongAttempts == null ? 0 : wrongAttempts;
    }

    // Définit mauvais tentatives
    public void setWrongAttempts(Integer wrongAttempts) {
        this.wrongAttempts = wrongAttempts;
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

    // Retourne indices
    public List<EscapeClue> getClues() {
        return clues;
    }

    // Définit indices
    public void setClues(List<EscapeClue> clues) {
        this.clues = clues;
    }

    // Représentation texte
    @Override
    public String toString() {
        return "EscapePuzzle{" +
                "id=" + id +
                ", title='" + title + '\'' +
                ", status=" + status +
                ", puzzleOrder=" + puzzleOrder +
                '}';
    }
}

