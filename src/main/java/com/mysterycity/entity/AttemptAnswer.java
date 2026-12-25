package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

/**
 * Entité représentant la réponse d'un utilisateur à une question spécifique
 * lors d'une tentative de jeu.
 */
@Entity
@Table(name = "attempt_answers")
@NamedQueries({
    @NamedQuery(name = "AttemptAnswer.findAll", query = "SELECT aa FROM AttemptAnswer aa"),
    @NamedQuery(name = "AttemptAnswer.findById", query = "SELECT aa FROM AttemptAnswer aa WHERE aa.id = :id"),
    @NamedQuery(name = "AttemptAnswer.findByAttempt", query = "SELECT aa FROM AttemptAnswer aa WHERE aa.attempt.id = :attemptId"),
    @NamedQuery(name = "AttemptAnswer.findByQuestion", query = "SELECT aa FROM AttemptAnswer aa WHERE aa.question.id = :questionId"),
    @NamedQuery(name = "AttemptAnswer.findByAttemptAndQuestion", query = "SELECT aa FROM AttemptAnswer aa WHERE aa.attempt.id = :attemptId AND aa.question.id = :questionId")
})
public class AttemptAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Non sérialisé : évite le cycle JSON Attempt → answers → attempt
    @jakarta.json.bind.annotation.JsonbTransient
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "attempt_id", nullable = false)
    private Attempt attempt;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "question_id", nullable = false)
    private Question question;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String userAnswer;

    @Column(nullable = false)
    private String correctAnswer;

    @Column(nullable = false)
    private Boolean isCorrect = false;

    @Column(nullable = false)
    private Integer pointsEarned = 0;

    @Column(name = "time_taken")
    private Integer timeTaken; // en secondes

    @Column(name = "answered_at", nullable = false, updatable = false)
    private LocalDateTime answeredAt;

    // Constructeurs
    public AttemptAnswer() {
        this.answeredAt = LocalDateTime.now();
    }

    public AttemptAnswer(Attempt attempt, Question question, String userAnswer, String correctAnswer) {
        this();
        this.attempt = attempt;
        this.question = question;
        this.userAnswer = userAnswer;
        this.correctAnswer = correctAnswer;
        this.isCorrect = userAnswer.equalsIgnoreCase(correctAnswer);
        this.pointsEarned = this.isCorrect ? question.getPoints() : 0;
    }

    /**
     * Vérifie si la réponse est correcte et met à jour les points.
     */
    public void checkAnswer() {
        this.isCorrect = userAnswer.equalsIgnoreCase(correctAnswer);
        this.pointsEarned = this.isCorrect ? question.getPoints() : 0;
    }

    /**
     * Définit le temps pris pour répondre.
     */
    public void setTimeTaken(int seconds) {
        this.timeTaken = seconds;
    }

    // Getters et Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Attempt getAttempt() {
        return attempt;
    }

    public void setAttempt(Attempt attempt) {
        this.attempt = attempt;
    }

    public Question getQuestion() {
        return question;
    }

    public void setQuestion(Question question) {
        this.question = question;
    }

    public String getUserAnswer() {
        return userAnswer;
    }

    public void setUserAnswer(String userAnswer) {
        this.userAnswer = userAnswer;
    }

    public String getCorrectAnswer() {
        return correctAnswer;
    }

    public void setCorrectAnswer(String correctAnswer) {
        this.correctAnswer = correctAnswer;
    }

    public Boolean getIsCorrect() {
        return isCorrect;
    }

    public void setIsCorrect(Boolean isCorrect) {
        this.isCorrect = isCorrect;
    }

    public Integer getPointsEarned() {
        return pointsEarned;
    }

    public void setPointsEarned(Integer pointsEarned) {
        this.pointsEarned = pointsEarned;
    }

    public Integer getTimeTaken() {
        return timeTaken;
    }

    public void setTimeTaken(Integer timeTaken) {
        this.timeTaken = timeTaken;
    }

    public LocalDateTime getAnsweredAt() {
        return answeredAt;
    }

    public void setAnsweredAt(LocalDateTime answeredAt) {
        this.answeredAt = answeredAt;
    }

    @Override
    public String toString() {
        return "AttemptAnswer{" +
                "id=" + id +
                ", userAnswer='" + userAnswer + '\'' +
                ", correctAnswer='" + correctAnswer + '\'' +
                ", isCorrect=" + isCorrect +
                ", pointsEarned=" + pointsEarned +
                '}';
    }
}
