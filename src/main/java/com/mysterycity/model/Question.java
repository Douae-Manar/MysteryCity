package com.mysterycity.model;

import com.mysterycity.enums.WidgetType;
import jakarta.persistence.*;

import java.io.Serializable;
import java.util.Objects;

/**
 * ============================================================================
 * Question — Entité JPA représentant une question de quiz ou une énigme logique.
 * ============================================================================
 * Référence cahier des charges §13 (table questions) et §12.2.
 *
 * Deux usages selon le type de défi parent :
 *
 * 1. QUIZ (Bibliothèque / Arène) :
 *    - option_a..option_d contiennent les 4 propositions
 *    - correct_option vaut "A", "B", "C" ou "D"
 *    - points = 20 par question (max 100 pour 5 questions)
 *
 * 2. LOGIC (Laboratoire secret) :
 *    - option_a..option_d sont NULL (saisie libre dans un champ texte)
 *    - correct_option contient la réponse attendue (ex : "32", "oui")
 *    - Le serveur normalise (espaces, casse) avant de comparer
 *      (LogicService.normalizeAnswer, voir SC10 du cahier des charges)
 *
 * SECURITE (RG02 + cours Partie 4) : la colonne correct_option n'est JAMAIS
 * envoyée au navigateur. On utilise QuestionDAO.findForPlay qui ne sélectionne
 * que les colonnes "publiques" (id, énoncé, options), pas la bonne réponse.
 * ============================================================================
 */
@Entity
@Table(name = "questions")
public class Question implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_question")
    private Long id;

    /**
     * Lien ManyToOne vers Challenge. Côté propriétaire de la relation
     * (voir Challenge.questions). @JoinColumn indique la colonne FK.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "id_challenge", nullable = false)
    private Challenge challenge;

    @Column(name = "question_text", nullable = false, columnDefinition = "TEXT")
    private String text;

    @Column(name = "option_a", length = 255)
    private String optionA;

    @Column(name = "option_b", length = 255)
    private String optionB;

    @Column(name = "option_c", length = 255)
    private String optionC;

    @Column(name = "option_d", length = 255)
    private String optionD;

    /**
     * Réponse correcte :
     *   - "A"/"B"/"C"/"D" pour un QUIZ
     *   - la valeur attendue (ex : "32", "oui") pour le LOGIC
     * NE JAMAIS exposer cette valeur au navigateur (RG02).
     */
    @Column(name = "correct_option", nullable = false, length = 255)
    private String correctOption;

    @Column(nullable = false)
    private int points = 20;

    /**
     * Type de widget d'affichage (RADIO, NUMPAD, YESNO, SEQUENCE, TEXT).
     * Permet à la JSP + JS de choisir le composant visuel adapté à chaque
     * question/énigme. Côté serveur, ce champ n'affecte que l'affichage.
     * Valeur par défaut TEXT (rétro-compatible avec les questions existantes).
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "widget_type", length = 10)
    private WidgetType widgetType = WidgetType.TEXT;

    // ------------------------------------------------------------------
    // Constructeurs
    // ------------------------------------------------------------------
    public Question() { }

    public Question(String text, String correctOption, int points) {
        this.text = text;
        this.correctOption = correctOption;
        this.points = points;
    }

    public Question(String text, String correctOption, int points, WidgetType widgetType) {
        this.text = text;
        this.correctOption = correctOption;
        this.points = points;
        this.widgetType = widgetType;
    }

    // ------------------------------------------------------------------
    // Méthode utilitaire : récupère une option par lettre (A/B/C/D)
    // ------------------------------------------------------------------
    public String getOptionByLetter(String letter) {
        if (letter == null) return null;
        return switch (letter.toUpperCase()) {
            case "A" -> optionA;
            case "B" -> optionB;
            case "C" -> optionC;
            case "D" -> optionD;
            default  -> null;
        };
    }

    // ------------------------------------------------------------------
    // Getters / Setters
    // ------------------------------------------------------------------
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Challenge getChallenge() { return challenge; }
    public void setChallenge(Challenge challenge) { this.challenge = challenge; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public String getOptionA() { return optionA; }
    public void setOptionA(String optionA) { this.optionA = optionA; }

    public String getOptionB() { return optionB; }
    public void setOptionB(String optionB) { this.optionB = optionB; }

    public String getOptionC() { return optionC; }
    public void setOptionC(String optionC) { this.optionC = optionC; }

    public String getOptionD() { return optionD; }
    public void setOptionD(String optionD) { this.optionD = optionD; }

    public String getCorrectOption() { return correctOption; }
    public void setCorrectOption(String correctOption) { this.correctOption = correctOption; }

    public int getPoints() { return points; }
    public void setPoints(int points) { this.points = points; }

    public WidgetType getWidgetType() { return widgetType; }
    public void setWidgetType(WidgetType widgetType) { this.widgetType = widgetType; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Question q)) return false;
        return id != null && id.equals(q.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Question{id=" + id + ", challenge=" +
               (challenge != null ? challenge.getId() : "null") +
               ", text='" + (text != null && text.length() > 30 ? text.substring(0, 30) + "..." : text) + "'}";
    }
}
