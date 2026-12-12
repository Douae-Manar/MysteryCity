package com.mysterycity.model;

import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Objects;

/**
 * ============================================================================
 * AttemptAnswer — Réponse donnée par le joueur à UNE question d'une tentative.
 * ============================================================================
 * Référence cahier des charges §13 (table attempt_answers).
 *
 * Pour chaque Attempt (une partie), on enregistre ici le détail question par
 * question. Cela permet :
 *   - l'historique détaillé (BF13, géré par Membre 1 dans le profil)
 *   - le calcul du score côté serveur (chaque bonne réponse = points)
 *
 * selected_option :
 *   - "A"/"B"/"C"/"D" pour un QUIZ
 *   - la valeur saisie par le joueur (ex : "32", "Oui") pour le LOGIC
 *
 * is_correct : true si selected_option correspond à la bonne réponse.
 * ============================================================================
 */
@Entity
@Table(name = "attempt_answers")
public class AttemptAnswer implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_answer")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_attempt", nullable = false)
    private Attempt attempt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_question", nullable = false)
    private Question question;

    @Column(name = "selected_option", length = 255)
    private String selectedOption;

    @Column(name = "is_correct", nullable = false)
    private boolean correct;

    // ------------------------------------------------------------------
    // Constructeurs
    // ------------------------------------------------------------------
    public AttemptAnswer() { }

    public AttemptAnswer(Attempt attempt, Question question, String selectedOption, boolean correct) {
        this.attempt = attempt;
        this.question = question;
        this.selectedOption = selectedOption;
        this.correct = correct;
    }

    // ------------------------------------------------------------------
    // Getters / Setters
    // ------------------------------------------------------------------
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Attempt getAttempt() { return attempt; }
    public void setAttempt(Attempt attempt) { this.attempt = attempt; }

    public Question getQuestion() { return question; }
    public void setQuestion(Question question) { this.question = question; }

    public String getSelectedOption() { return selectedOption; }
    public void setSelectedOption(String selectedOption) { this.selectedOption = selectedOption; }

    public boolean isCorrect() { return correct; }
    public void setCorrect(boolean correct) { this.correct = correct; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AttemptAnswer a)) return false;
        return id != null && id.equals(a.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "AttemptAnswer{id=" + id + ", question=" +
               (question != null ? question.getId() : null) +
               ", selected='" + selectedOption + "', correct=" + correct + "}";
    }
}
