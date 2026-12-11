package com.mysterycity.dao;

import com.mysterycity.entity.Question;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour l'entité Question.
 * Gère les opérations de persistance pour les questions.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class QuestionDAO extends GenericDAO<Question> {

    public QuestionDAO() {
        super(Question.class);
    }

    /**
     * Trouve une question par son ID.
     * @param id L'ID de la question
     * @return Optional contenant la question si trouvée
     */
    public Optional<Question> findById(Long id) {
        return Optional.ofNullable(em.find(Question.class, id));
    }

    /**
     * Trouve toutes les questions d'un défi.
     * @param challengeId L'ID du défi
     * @return Liste des questions du défi
     */
    public List<Question> findByChallenge(Long challengeId) {
        return em.createNamedQuery("Question.findByChallenge", Question.class)
                .setParameter("challengeId", challengeId)
                .getResultList();
    }

    /**
     * Trouve toutes les questions d'une catégorie.
     * @param category La catégorie
     * @return Liste des questions de cette catégorie
     */
    public List<Question> findByCategory(Question.QuestionCategory category) {
        return em.createNamedQuery("Question.findByCategory", Question.class)
                .setParameter("category", category)
                .getResultList();
    }

    /**
     * Trouve toutes les questions actives d'une catégorie.
     * @param category La catégorie
     * @return Liste des questions actives de cette catégorie
     */
    public List<Question> findByCategoryAndActive(Question.QuestionCategory category) {
        return em.createNamedQuery("Question.findByCategoryAndActive", Question.class)
                .setParameter("category", category)
                .getResultList();
    }

    /**
     * Trouve 5 questions aléatoires d'une catégorie en excluant celles déjà vues par l'utilisateur.
     * BK-06: Quiz par catégorie avec exclusion des questions déjà vues
     * @param category La catégorie
     * @param userId L'ID de l'utilisateur
     * @param questionIdsToExclude IDs des questions à exclure (déjà vues)
     * @return Liste de 5 questions mélangées
     */
    public List<Question> findRandomByCategoryExcluding(Question.QuestionCategory category, 
                                                       Long userId, 
                                                       List<Long> questionIdsToExclude) {
        String jpql = "SELECT q FROM Question q WHERE q.category = :category AND q.active = true";
        
        if (questionIdsToExclude != null && !questionIdsToExclude.isEmpty()) {
            jpql += " AND q.id NOT IN :excludedIds";
        }
        
        jakarta.persistence.TypedQuery<Question> query = em.createQuery(jpql, Question.class)
                .setParameter("category", category);
        
        if (questionIdsToExclude != null && !questionIdsToExclude.isEmpty()) {
            query.setParameter("excludedIds", questionIdsToExclude);
        }
        
        List<Question> allQuestions = query.getResultList();
        
        // Mélanger les questions et prendre les 5 premières
        java.util.Collections.shuffle(allQuestions);
        return allQuestions.stream().limit(5).toList();
    }

    /**
     * Mélange les questions actives d'un défi en excluant celles déjà répondues.
     * Utilisé pour le tirage aléatoire des énigmes (réserve ≥15, 5 par tentative).
     * @param challengeId L'ID du défi
     * @param questionIdsToExclude IDs des questions déjà vues
     * @return Questions mélangées (non limitées — l'appelant choisit le nombre)
     */
    public List<Question> findShuffledByChallengeExcluding(Long challengeId,
                                                           List<Long> questionIdsToExclude) {
        boolean exclure = questionIdsToExclude != null && !questionIdsToExclude.isEmpty();
        String jpql = "SELECT q FROM Question q WHERE q.challenge.id = :challengeId AND q.active = true"
                + (exclure ? " AND q.id NOT IN :excludedIds" : "");
        jakarta.persistence.TypedQuery<Question> query = em.createQuery(jpql, Question.class)
                .setParameter("challengeId", challengeId);
        if (exclure) {
            query.setParameter("excludedIds", questionIdsToExclude);
        }
        List<Question> questions = query.getResultList();
        java.util.Collections.shuffle(questions);
        return questions;
    }

    /**
     * Textes des questions déjà répondues par l'utilisateur dans une catégorie.
     * Utilisé pour interdire leur re-proposition au générateur IA.
     * @param userId L'ID de l'utilisateur
     * @param category La catégorie
     * @return Textes distincts déjà vus
     */
    public List<String> findQuestionTextsAlreadySeen(Long userId, Question.QuestionCategory category) {
        return em.createQuery(
                "SELECT DISTINCT aa.question.questionText FROM AttemptAnswer aa "
                        + "WHERE aa.attempt.user.id = :userId AND aa.question.category = :category",
                String.class)
                .setParameter("userId", userId)
                .setParameter("category", category)
                .getResultList();
    }

    /**
     * Textes des questions d'un défi déjà répondues par l'utilisateur.
     * Utilisé pour interdire leur re-proposition au générateur IA (énigmes).
     */
    public List<String> findQuestionTextsAlreadySeenInChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT DISTINCT aa.question.questionText FROM AttemptAnswer aa "
                        + "JOIN aa.attempt a WHERE a.user.id = :userId AND a.challenge.id = :challengeId",
                String.class)
                .setParameter("userId", userId)
                .setParameter("challengeId", challengeId)
                .getResultList();
    }

    /**
     * IDs des questions d'un défi déjà répondues par l'utilisateur.
     * @param userId L'ID de l'utilisateur
     * @param challengeId L'ID du défi
     * @return Liste des IDs déjà vues dans ce défi
     */
    public List<Long> findQuestionIdsAlreadySeenInChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT DISTINCT aa.question.id FROM AttemptAnswer aa "
                        + "JOIN aa.attempt a WHERE a.user.id = :userId AND a.challenge.id = :challengeId",
                Long.class)
                .setParameter("userId", userId)
                .setParameter("challengeId", challengeId)
                .getResultList();
    }

    /**
     * Récupère les IDs des questions déjà posées à un utilisateur dans une catégorie.
     * BK-06: Exclusion des questions déjà vues
     * @param userId L'ID de l'utilisateur
     * @param category La catégorie
     * @return Liste des IDs des questions déjà vues
     */
    public List<Long> findQuestionIdsAlreadySeen(Long userId, Question.QuestionCategory category) {
        String jpql = "SELECT DISTINCT aa.question.id FROM AttemptAnswer aa " +
                       "WHERE aa.attempt.user.id = :userId AND aa.question.category = :category";
        
        jakarta.persistence.TypedQuery<Long> query = em.createQuery(jpql, Long.class)
                .setParameter("userId", userId)
                .setParameter("category", category);
        
        return query.getResultList();
    }

    /**
     * Active ou désactive une question.
     * @param questionId L'ID de la question
     * @param active Le nouvel état
     */
    public void setActive(Long questionId, Boolean active) {
        Optional<Question> question = findById(questionId);
        question.ifPresent(q -> {
            q.setActive(active);
            update(q);
        });
    }
}
