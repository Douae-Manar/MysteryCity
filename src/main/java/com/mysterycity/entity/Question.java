package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Entité représentant une question d'un défi (quiz ou énigme).
 * Contient la question, 4 options de réponse QCM et la réponse correcte.
 * Catégories: PROGRAMMATION, CULTURE, PAYS_DRAPEAUX, AUTRE
 */
@Entity
@Table(name = "questions")
@NamedQueries({
    @NamedQuery(name = "Question.findAll", query = "SELECT q FROM Question q"),
    @NamedQuery(name = "Question.findById", query = "SELECT q FROM Question q WHERE q.id = :id"),
    @NamedQuery(name = "Question.findByChallenge", query = "SELECT q FROM Question q WHERE q.challenge.id = :challengeId"),
    @NamedQuery(name = "Question.findByCategory", query = "SELECT q FROM Question q WHERE q.category = :category"),
    @NamedQuery(name = "Question.findByCategoryAndActive", query = "SELECT q FROM Question q WHERE q.category = :category AND q.active = true")
})
public class Question {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "challenge_id", nullable = false)
    private Challenge challenge;

    @NotBlank(message = "Le texte de la question est obligatoire")
    @Column(nullable = false, columnDefinition = "TEXT")
    private String questionText;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private QuestionCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Difficulty difficulty = Difficulty.MEDIUM;

    @Column(nullable = false)
    private Integer points = 10;

    @Column(nullable = false)
    private Integer sortOrder = 0;

    @Column(nullable = false)
    private Boolean active = true;

    // Origine du contenu (MANUEL par défaut — les lignes existantes
    // restent MANUEL ; seule la génération IA admin met GENEREE_IA).
    @Enumerated(EnumType.STRING)
    @Column(name = "origine", length = 20)
    private Origine origine = Origine.MANUEL;

    // 4 options de réponse pour le QCM
    @Column(length = 500, nullable = false)
    private String optionA;

    @Column(length = 500, nullable = false)
    private String optionB;

    @Column(length = 500, nullable = false)
    private String optionC;

    @Column(length = 500, nullable = false)
    private String optionD;

    // Réponse correcte (A-D pour le QCM, texte libre pour les énigmes)
    @Column(length = 255, nullable = false)
    private String correctAnswer;

    // Image optionnelle affichée avec l'énoncé (ex. drapeau pour PAYS_DRAPEAUX)
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    // Images des options de réponse (JSON {"A":"url","B":"url",...}) —
    // utilisé par le jeu d'énigmes visuelles (choisir le bon drapeau).
    @Column(name = "option_images", columnDefinition = "TEXT")
    private String optionImages;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Relations (non sérialisées : évite les fuites et le lazy-loading hors tx)
    @jakarta.json.bind.annotation.JsonbTransient
    @OneToMany(mappedBy = "question", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<AttemptAnswer> attemptAnswers = new ArrayList<>();

    // Enum pour les catégories de questions Quiz
    public enum QuestionCategory {
        PROGRAMMATION,
        CULTURE,
        PAYS_DRAPEAUX,
        SCIENCES
    }

    // Enum pour les niveaux de difficulté
    public enum Difficulty {
        EASY,
        MEDIUM,
        HARD
    }

    // Origine du contenu : saisie/seed admin (MANUEL) ou générée par IA
    // puis persistée via l'espace admin (GENEREE_IA). Les questions
    // produites par l'IA en jeu ne sont JAMAIS stockées en BD.
    public enum Origine {
        MANUEL,
        GENEREE_IA
    }

    // Constructeurs
    public Question() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    public Question(Challenge challenge, String questionText, QuestionCategory category, Difficulty difficulty) {
        this();
        this.challenge = challenge;
        this.questionText = questionText;
        this.category = category;
        this.difficulty = difficulty;
    }

    /**
     * Active ou désactive cette question.
     */
    public void setActive(Boolean active) {
        this.active = active;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * Vérifie si la réponse donnée est correcte.
     * @param answer La réponse (A, B, C ou D)
     * @return true si la réponse est correcte
     */
    public boolean isCorrectAnswer(String answer) {
        return correctAnswer != null && correctAnswer.equalsIgnoreCase(answer);
    }

    /**
     * Retourne le texte de l'option correspondant à la lettre.
     * @param option La lettre (A, B, C ou D)
     * @return Le texte de l'option
     */
    public String getOptionText(String option) {
        switch (option.toUpperCase()) {
            case "A": return optionA;
            case "B": return optionB;
            case "C": return optionC;
            case "D": return optionD;
            default: return null;
        }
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

    public Challenge getChallenge() {
        return challenge;
    }

    public void setChallenge(Challenge challenge) {
        this.challenge = challenge;
    }

    public String getQuestionText() {
        return questionText;
    }

    public void setQuestionText(String questionText) {
        this.questionText = questionText;
    }

    public QuestionCategory getCategory() {
        return category;
    }

    public void setCategory(QuestionCategory category) {
        this.category = category;
    }

    public Difficulty getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Difficulty difficulty) {
        this.difficulty = difficulty;
    }

    public Integer getPoints() {
        return points;
    }

    public void setPoints(Integer points) {
        this.points = points;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Boolean getActive() {
        return active;
    }

    public Origine getOrigine() {
        // Les lignes créées avant l'ajout de la colonne ont origine NULL
        // en base → on les considère MANUEL (seed/admin).
        return origine == null ? Origine.MANUEL : origine;
    }

    public void setOrigine(Origine origine) {
        this.origine = origine;
    }

    public String getOptionA() {
        return optionA;
    }

    public void setOptionA(String optionA) {
        this.optionA = optionA;
    }

    public String getOptionB() {
        return optionB;
    }

    public void setOptionB(String optionB) {
        this.optionB = optionB;
    }

    public String getOptionC() {
        return optionC;
    }

    public void setOptionC(String optionC) {
        this.optionC = optionC;
    }

    public String getOptionD() {
        return optionD;
    }

    public void setOptionD(String optionD) {
        this.optionD = optionD;
    }

    public String getCorrectAnswer() {
        return correctAnswer;
    }

    public void setCorrectAnswer(String correctAnswer) {
        this.correctAnswer = correctAnswer;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getOptionImages() {
        return optionImages;
    }

    public void setOptionImages(String optionImages) {
        this.optionImages = optionImages;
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

    public List<AttemptAnswer> getAttemptAnswers() {
        return attemptAnswers;
    }

    public void setAttemptAnswers(List<AttemptAnswer> attemptAnswers) {
        this.attemptAnswers = attemptAnswers;
    }

    @Override
    public String toString() {
        return "Question{" +
                "id=" + id +
                ", questionText='" + questionText + '\'' +
                ", category=" + category +
                ", difficulty=" + difficulty +
                ", points=" + points +
                ", correctAnswer='" + correctAnswer + '\'' +
                '}';
    }
}
