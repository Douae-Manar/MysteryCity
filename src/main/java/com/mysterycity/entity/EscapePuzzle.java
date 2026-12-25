package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entité représentant une énigme de l'Escape Room.
 * Chaque énigme a des indices et une solution.
 */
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

    // Essais ratés par l'équipe sur cette énigme (partagés — pas par joueur)
    @Column(name = "wrong_attempts")
    private Integer wrongAttempts = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Relations (non sérialisées : évite les fuites et le lazy-loading hors tx)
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

    /**
     * Débloque et démarre l'énigme.
     */
    public void start() {
        this.status = PuzzleStatus.IN_PROGRESS;
        this.startedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Marque l'énigme comme résolue.
     */
    public void solve() {
        this.status = PuzzleStatus.SOLVED;
        this.solvedAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Saute cette énigme.
     */
    public void skip() {
        this.status = PuzzleStatus.SKIPPED;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Vérifie si la solution fournie est correcte.
     * Plusieurs réponses acceptées : séparées par | ; ou saut de ligne
     * dans le champ solution. Comparaison tolérante : casse, accents
     * et espaces multiples ignorés.
     */
    public boolean checkSolution(String userSolution) {
        if (solution == null || userSolution == null) return false;
        String saisie = normaliser(userSolution);
        if (saisie.isEmpty()) return false;
        for (String alternative : solution.split("[|;\\n]")) {
            if (normaliser(alternative).equals(saisie)) return true;
        }
        return false;
    }

    /** Minuscule, sans accents ni espaces superflus — comparaison tolérante. */
    private static String normaliser(String s) {
        return Normalizer.normalize(s.trim().toLowerCase(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replaceAll("\\s+", " ");
    }

    /**
     * Calcule le temps passé sur cette énigme.
     */
    public Long getTimeSpent() {
        if (startedAt == null) return 0L;
        LocalDateTime end = solvedAt != null ? solvedAt : LocalDateTime.now();
        return java.time.Duration.between(startedAt, end).getSeconds();
    }

    /**
     * Vérifie si le temps limite est dépassé.
     */
    public boolean isTimeOver() {
        if (timeLimit == null || startedAt == null) return false;
        LocalDateTime now = LocalDateTime.now();
        return now.isAfter(startedAt.plusSeconds(timeLimit));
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getSolution() {
        return solution;
    }

    public void setSolution(String solution) {
        this.solution = solution;
    }

    public PuzzleStatus getStatus() {
        return status;
    }

    public void setStatus(PuzzleStatus status) {
        this.status = status;
    }

    public Integer getPuzzleOrder() {
        return puzzleOrder;
    }

    public void setPuzzleOrder(Integer puzzleOrder) {
        this.puzzleOrder = puzzleOrder;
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

    public LocalDateTime getSolvedAt() {
        return solvedAt;
    }

    public void setSolvedAt(LocalDateTime solvedAt) {
        this.solvedAt = solvedAt;
    }

    /** Essais ratés par l'équipe (0 si jamais initialisé). */
    public int getWrongAttempts() {
        return wrongAttempts == null ? 0 : wrongAttempts;
    }

    public void setWrongAttempts(Integer wrongAttempts) {
        this.wrongAttempts = wrongAttempts;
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

    public List<EscapeClue> getClues() {
        return clues;
    }

    public void setClues(List<EscapeClue> clues) {
        this.clues = clues;
    }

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
