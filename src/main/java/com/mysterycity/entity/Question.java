package com.mysterycity.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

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

    // Réponse correcte
    @Column(length = 255, nullable = false)
    private String correctAnswer;

    // Image optionnelle
    @Column(name = "image_url", length = 500)
    private String imageUrl;

    @Column(name = "option_images", columnDefinition = "TEXT")
    private String optionImages;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    // Relations non sérialisées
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

    // Définit actifs
    public void setActive(Boolean active) {
        this.active = active;
        this.updatedAt = LocalDateTime.now();
    }

    // Indique si bonnes réponse
    public boolean isCorrectAnswer(String answer) {
        return correctAnswer != null && correctAnswer.equalsIgnoreCase(answer);
    }

    // Retourne option texte
    public String getOptionText(String option) {
        switch (option.toUpperCase()) {
            case "A": return optionA;
            case "B": return optionB;
            case "C": return optionC;
            case "D": return optionD;
            default: return null;
        }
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

    // Retourne défi
    public Challenge getChallenge() {
        return challenge;
    }

    // Définit défi
    public void setChallenge(Challenge challenge) {
        this.challenge = challenge;
    }

    // Retourne question texte
    public String getQuestionText() {
        return questionText;
    }

    // Définit question texte
    public void setQuestionText(String questionText) {
        this.questionText = questionText;
    }

    // Retourne catégorie
    public QuestionCategory getCategory() {
        return category;
    }

    // Définit catégorie
    public void setCategory(QuestionCategory category) {
        this.category = category;
    }

    // Retourne difficulté
    public Difficulty getDifficulty() {
        return difficulty;
    }

    // Définit difficulté
    public void setDifficulty(Difficulty difficulty) {
        this.difficulty = difficulty;
    }

    // Retourne points
    public Integer getPoints() {
        return points;
    }

    // Définit points
    public void setPoints(Integer points) {
        this.points = points;
    }

    // Retourne tri ordre
    public Integer getSortOrder() {
        return sortOrder;
    }

    // Définit tri ordre
    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    // Retourne actifs
    public Boolean getActive() {
        return active;
    }

    // Retourne origine
    public Origine getOrigine() {
        return origine == null ? Origine.MANUEL : origine;
    }

    // Définit origine
    public void setOrigine(Origine origine) {
        this.origine = origine;
    }

    // Retourne option a
    public String getOptionA() {
        return optionA;
    }

    // Définit option a
    public void setOptionA(String optionA) {
        this.optionA = optionA;
    }

    // Retourne option b
    public String getOptionB() {
        return optionB;
    }

    // Définit option b
    public void setOptionB(String optionB) {
        this.optionB = optionB;
    }

    // Retourne option c
    public String getOptionC() {
        return optionC;
    }

    // Définit option c
    public void setOptionC(String optionC) {
        this.optionC = optionC;
    }

    // Retourne option d
    public String getOptionD() {
        return optionD;
    }

    // Définit option d
    public void setOptionD(String optionD) {
        this.optionD = optionD;
    }

    // Retourne bonnes réponse
    public String getCorrectAnswer() {
        return correctAnswer;
    }

    // Définit bonnes réponse
    public void setCorrectAnswer(String correctAnswer) {
        this.correctAnswer = correctAnswer;
    }

    // Retourne image URL
    public String getImageUrl() {
        return imageUrl;
    }

    // Définit image URL
    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    // Retourne option images
    public String getOptionImages() {
        return optionImages;
    }

    // Définit option images
    public void setOptionImages(String optionImages) {
        this.optionImages = optionImages;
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

    // Retourne tentative réponses
    public List<AttemptAnswer> getAttemptAnswers() {
        return attemptAnswers;
    }

    // Définit tentative réponses
    public void setAttemptAnswers(List<AttemptAnswer> attemptAnswers) {
        this.attemptAnswers = attemptAnswers;
    }

    // Représentation texte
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

