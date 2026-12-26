package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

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

    // constructeurs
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

    // Vérifie la réponse
    public void checkAnswer() {
        this.isCorrect = userAnswer.equalsIgnoreCase(correctAnswer);
        this.pointsEarned = this.isCorrect ? question.getPoints() : 0;
    }

    // Définit temps pris
    public void setTimeTaken(int seconds) {
        this.timeTaken = seconds;
    }


    // Retourne ID
    public Long getId() {
        return id;
    }

    // Définit ID
    public void setId(Long id) {
        this.id = id;
    }

    // Retourne tentative
    public Attempt getAttempt() {
        return attempt;
    }

    // Définit tentative
    public void setAttempt(Attempt attempt) {
        this.attempt = attempt;
    }

    // Retourne question
    public Question getQuestion() {
        return question;
    }

    // Définit question
    public void setQuestion(Question question) {
        this.question = question;
    }

    // Retourne utilisateur réponse
    public String getUserAnswer() {
        return userAnswer;
    }

    // Définit utilisateur réponse
    public void setUserAnswer(String userAnswer) {
        this.userAnswer = userAnswer;
    }

    // Retourne bonnes réponse
    public String getCorrectAnswer() {
        return correctAnswer;
    }

    // Définit bonnes réponse
    public void setCorrectAnswer(String correctAnswer) {
        this.correctAnswer = correctAnswer;
    }

    // Retourne bonnes
    public Boolean getIsCorrect() {
        return isCorrect;
    }

    // Définit bonnes
    public void setIsCorrect(Boolean isCorrect) {
        this.isCorrect = isCorrect;
    }

    // Retourne points gagné
    public Integer getPointsEarned() {
        return pointsEarned;
    }

    // Définit points gagné
    public void setPointsEarned(Integer pointsEarned) {
        this.pointsEarned = pointsEarned;
    }

    // Retourne temps pris
    public Integer getTimeTaken() {
        return timeTaken;
    }

    // Définit temps pris
    public void setTimeTaken(Integer timeTaken) {
        this.timeTaken = timeTaken;
    }

    // Retourne répondu à
    public LocalDateTime getAnsweredAt() {
        return answeredAt;
    }

    // Définit répondu à
    public void setAnsweredAt(LocalDateTime answeredAt) {
        this.answeredAt = answeredAt;
    }

    // Représentation texte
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

