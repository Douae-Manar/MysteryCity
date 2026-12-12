package com.mysterycity.model;

import com.mysterycity.enums.ChallengeDifficulty;
import com.mysterycity.enums.ChallengeType;
import jakarta.persistence.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * ============================================================================
 * Challenge — Entité JPA représentant une étape / un défi de la ville.
 * ============================================================================
 * Référence cahier des charges §13 (table challenges) et §12.2.
 *
 * Une étape a :
 *   - un type (QUIZ, MEMORY, LOGIC) qui détermine quel Service gère la logique
 *   - un order_index (1, 2, 3, 4) qui fixe l'ordre dans la ville
 *   - une récompense XP (50, 70, 100, 120) attribuée à la première réussite
 *   - un drapeau is_active : si false, le défi est invisible pour les joueurs
 *     (RG04).
 *
 * Le Membre 2 LIT cette table (ChallengeDAO.findAllActive / findById) pour
 * afficher la liste des défis et lancer un mini-jeu.
 *
 * Relation @OneToMany vers Question : un défi possède plusieurs questions.
 * L'attribut mappedBy="challenge" indique que la relation est bidirectionnelle
 * et que Question.challenge est le propriétaire (propriétaire = côté qui a la
 * FK en base).
 * ============================================================================
 */
@Entity
@Table(name = "challenges")
public class Challenge implements Serializable {

    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_challenge")
    private Long id;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ChallengeType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ChallengeDifficulty difficulty = ChallengeDifficulty.FACILE;

    @Column(name = "order_index", nullable = false, unique = true)
    private int orderIndex;

    @Column(name = "xp_reward", nullable = false)
    private int xpReward;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    /**
     * Relation un-défi-plusieurs-questions.
     * fetch = LAZY par défaut : les questions ne sont chargées que si on y
     * accède (bonne pratique perf — voir cours Partie 5).
     * cascade + orphanRemoval : supprimer un défi supprime ses questions.
     */
    @OneToMany(mappedBy = "challenge", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<Question> questions = new ArrayList<>();

    // ------------------------------------------------------------------
    // Constructeurs
    // ------------------------------------------------------------------
    public Challenge() { }

    public Challenge(String title, ChallengeType type, int orderIndex, int xpReward) {
        this.title = title;
        this.type = type;
        this.orderIndex = orderIndex;
        this.xpReward = xpReward;
    }

    // ------------------------------------------------------------------
    // Méthodes utilitaires
    // ------------------------------------------------------------------

    /** Ajoute une question au défi en fixant le lien bidirectionnel */
    public void addQuestion(Question q) {
        questions.add(q);
        q.setChallenge(this);
    }

    // ------------------------------------------------------------------
    // Getters / Setters
    // ------------------------------------------------------------------
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public ChallengeType getType() { return type; }
    public void setType(ChallengeType type) { this.type = type; }

    public ChallengeDifficulty getDifficulty() { return difficulty; }
    public void setDifficulty(ChallengeDifficulty difficulty) { this.difficulty = difficulty; }

    public int getOrderIndex() { return orderIndex; }
    public void setOrderIndex(int orderIndex) { this.orderIndex = orderIndex; }

    public int getXpReward() { return xpReward; }
    public void setXpReward(int xpReward) { this.xpReward = xpReward; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    public List<Question> getQuestions() { return questions; }
    public void setQuestions(List<Question> questions) { this.questions = questions; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Challenge c)) return false;
        return id != null && id.equals(c.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Challenge{id=" + id + ", title='" + title + "', type=" + type +
               ", order=" + orderIndex + ", xp=" + xpReward + "}";
    }
}
