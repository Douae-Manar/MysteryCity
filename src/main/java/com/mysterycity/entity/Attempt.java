package com.mysterycity.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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
    private Integer timeTaken = 0; // en secondes 0 jusqu a la fin de la tentative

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

    // Note réussite selon seuil
    public void complete(Integer passingScore) {
        this.completed = true;
        this.completedAt = LocalDateTime.now();
        this.timeTaken = (int) java.time.Duration.between(this.startedAt, this.completedAt).getSeconds();
        int seuil = (passingScore != null) ? passingScore : 60;
        this.passed = (this.score >= seuil);
    }

    // Termine tentative
    public void complete() {
        complete(null);
    }

    // Ajoute bonne réponse
    public void addCorrectAnswer() {
        this.correctAnswers++;
    }

    // Définit total questions
    public void setTotalQuestions(int total) {
        this.totalQuestions = total;
    }

    // Met à jour score
    public void updateScore(int points) {
        this.score += points;
    }

    // Retourne succès taux
    public double getSuccessRate() {
        if (totalQuestions == 0) return 0.0;
        return (double) correctAnswers / totalQuestions * 100;
    }

    // Getters et Setters
    public Long getId() {
        return id;
    }

    // Définit ID
    public void setId(Long id) {
        this.id = id;
    }

    // Retourne utilisateur
    public User getUser() {
        return user;
    }

    // Définit utilisateur
    public void setUser(User user) {
        this.user = user;
    }

    // Retourne défi
    public Challenge getChallenge() {
        return challenge;
    }

    // Définit défi
    public void setChallenge(Challenge challenge) {
        this.challenge = challenge;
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

    // Retourne bonnes réponses
    public Integer getCorrectAnswers() {
        return correctAnswers;
    }

    // Définit bonnes réponses
    public void setCorrectAnswers(Integer correctAnswers) {
        this.correctAnswers = correctAnswers;
    }

    // Retourne total questions
    public Integer getTotalQuestions() {
        return totalQuestions;
    }

    // Définit total questions
    public void setTotalQuestions(Integer totalQuestions) {
        this.totalQuestions = totalQuestions;
    }

    // Retourne temps pris
    public Integer getTimeTaken() {
        return timeTaken;
    }

    // Définit temps pris
    public void setTimeTaken(Integer timeTaken) {
        this.timeTaken = timeTaken;
    }

    // Retourne terminé
    public Boolean getCompleted() {
        return completed;
    }

    // Définit terminé
    public void setCompleted(Boolean completed) {
        this.completed = completed;
    }

    // Retourne réussi
    public Boolean getPassed() {
        return passed;
    }

    // Définit réussi
    public void setPassed(Boolean passed) {
        this.passed = passed;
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
    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    // Définit terminé à
    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }

    // Retourne réponses
    public List<AttemptAnswer> getAnswers() {
        return answers;
    }

    // Définit réponses
    public void setAnswers(List<AttemptAnswer> answers) {
        this.answers = answers;
    }

    // Représentation texte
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

