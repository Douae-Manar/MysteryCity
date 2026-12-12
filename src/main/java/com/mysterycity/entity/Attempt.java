package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entité représentant une tentative de jeu par un utilisateur.
 * Une tentative est créée quand un utilisateur commence un défi.
 */
@Entity
@Table(name = "attempts")
@NamedQueries({
    @NamedQuery(name = "Attempt.findAll", query = "SELECT a FROM Attempt a"),
    @NamedQuery(name = "Attempt.findById", query = "SELECT a FROM Attempt a WHERE a.id = :id"),
    @NamedQuery(name = "Attempt.findByUser", query = "SELECT a FROM Attempt a WHERE a.user.id = :userId"),
    @NamedQuery(name = "Attempt.findByChallenge", query = "SELECT a FROM Attempt a WHERE a.challenge.id = :challengeId"),
    @NamedQuery(name = "Attempt.findByUserAndChallenge", query = "SELECT a FROM Attempt a WHERE a.user.id = :userId AND a.challenge.id = :challengeId"),
    @NamedQuery(name = "Attempt.findRecentByUser", query = "SELECT a FROM Attempt a WHERE a.user.id = :userId ORDER BY a.startedAt DESC")
})
public class Attempt {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "challenge_id", nullable = false)
    private Challenge challenge;

    @Column(nullable = false)
    private Integer score = 0;

    @Column(nullable = false)
    private Integer xpEarned = 0;

    @Column(nullable = false)
    private Integer correctAnswers = 0;

    @Column(nullable = false)
    private Integer totalQuestions = 0;

    @Column(nullable = false)
    private Integer timeTaken = 0; // en secondes (0 jusqu'à la fin de la tentative)

    @Column(nullable = false)
    private Boolean completed = false;

    @Column(nullable = false)
    private Boolean passed = false;

    @Column(name = "started_at", nullable = false, updatable = false)
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    // Relations
    @OneToMany(mappedBy = "attempt", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<AttemptAnswer> answers = new ArrayList<>();

    // Constructeurs
    public Attempt() {
        this.startedAt = LocalDateTime.now();
    }

    public Attempt(User user, Challenge challenge) {
        this();
        this.user = user;
        this.challenge = challenge;
    }

    public Attempt(User user, Challenge challenge, Integer score, Boolean completed, Integer xpEarned) {
        this(user, challenge);
        this.score = score;
        this.completed = completed;
        this.xpEarned = xpEarned;
    }

    /**
     * Termine la tentative et calcule le résultat final.
     * @param passingScore Seuil de réussite du challenge (null = défaut 50%)
     */
    public void complete(Integer passingScore) {
        this.completed = true;
        this.completedAt = LocalDateTime.now();
        this.timeTaken = (int) java.time.Duration.between(this.startedAt, this.completedAt).getSeconds();
        int seuil = (passingScore != null) ? passingScore : (this.totalQuestions / 2);
        this.passed = (this.score >= seuil);
    }

    /**
     * Termine la tentative avec le seuil par défaut (50%).
     */
    public void complete() {
        complete(null);
    }

    /**
     * Ajoute une réponse correcte à la tentative.
     */
    public void addCorrectAnswer() {
        this.correctAnswers++;
    }

    /**
     * Définit le nombre total de questions.
     */
    public void setTotalQuestions(int total) {
        this.totalQuestions = total;
    }

    /**
     * Met à jour le score de la tentative.
     */
    public void updateScore(int points) {
        this.score += points;
    }

    /**
     * Calcule le pourcentage de réussite.
     */
    public double getSuccessRate() {
        if (totalQuestions == 0) return 0.0;
        return (double) correctAnswers / totalQuestions * 100;
    }

    // Getters et Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Challenge getChallenge() {
        return challenge;
    }

    public void setChallenge(Challenge challenge) {
        this.challenge = challenge;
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

    public Integer getCorrectAnswers() {
        return correctAnswers;
    }

    public void setCorrectAnswers(Integer correctAnswers) {
        this.correctAnswers = correctAnswers;
    }

    public Integer getTotalQuestions() {
        return totalQuestions;
    }

    public void setTotalQuestions(Integer totalQuestions) {
        this.totalQuestions = totalQuestions;
    }

    public Integer getTimeTaken() {
        return timeTaken;
    }

    public void setTimeTaken(Integer timeTaken) {
        this.timeTaken = timeTaken;
    }

    public Boolean getCompleted() {
        return completed;
    }

    public void setCompleted(Boolean completed) {
        this.completed = completed;
    }

    public Boolean getPassed() {
        return passed;
    }

    public void setPassed(Boolean passed) {
        this.passed = passed;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    public List<AttemptAnswer> getAnswers() {
        return answers;
    }

    public void setAnswers(List<AttemptAnswer> answers) {
        this.answers = answers;
    }

    @Override
    public String toString() {
        return "Attempt{" +
                "id=" + id +
                ", score=" + score +
                ", xpEarned=" + xpEarned +
                ", correctAnswers=" + correctAnswers +
                ", totalQuestions=" + totalQuestions +
                ", completed=" + completed +
                ", passed=" + passed +
                '}';
    }
}
