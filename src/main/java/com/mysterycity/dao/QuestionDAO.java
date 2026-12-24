package com.mysterycity.dao;

import com.mysterycity.entity.Question;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * ============================================================================
 * QuestionDAO — Accès aux questions des défis.
 * ============================================================================
 * RESPONSABILITÉ (document de répartition, section 3.3 — tâche 1) :
 *   - Le Membre 2 (moi) écrit les LECTURES :
 *       * findByChallengeId         : pour afficher les questions au joueur
 *                                     SANS la bonne réponse (RG02).
 *       * findCorrectOptions        : pour que le serveur corrige (jamais
 *                                     envoyé au navigateur).
 *   - Le Membre 1 ajoutera les ÉCRITURES (create, update, delete) pour l'admin.
 *
 * SÉCURITÉ — RG02 (cahier des charges) :
 *   On expose DEUX méthodes distinctes :
 *     1) findByChallengeId     → ne sélectionne QUE les colonnes publiques
 *        (id, text, options). On utilise un SELECT NEW DTO ou un constructeur
 *        partiel pour ne jamais charger correctOption dans la vue.
 *     2) findCorrectOptions    → charge correctOption, mais utilisée
 *        UNIQUEMENT dans le service côté serveur pour la correction.
 *
 *   En JPQL, faire "SELECT q FROM Question q WHERE q.challenge.id = :cid"
 *   chargerait aussi correctOption. On utilise donc un SELECT NEW
 *   com.mysterycity.entity.Question(...) partiel via un constructeur qui ne
 *   fixe PAS correctOption.
 * ============================================================================
 */
@ApplicationScoped
public class QuestionDAO extends GenericDAO<Question> {

    public QuestionDAO() {
        super(Question.class);
    }

    /**
     * Constructeur partiel : on utilise un SELECT NEW pour ne charger que
     * les colonnes publiques. La classe Question a un constructeur 4-args
     * (text, optionA..D) qu'on va invoquer ici.
     *
     * Remarque : JPQL "SELECT NEW" exige un constructeur correspondant. On
     * l'a ajouté à la classe Question.
     */
    /**
     * Renvoie les questions d'un défi, SANS la bonne réponse.
     * Utilisé par QuizServlet/LogicServlet pour afficher les questions.
     *
     * Approche : on charge les entités complètes puis on construit des copies
     * détachées (new Question) SANS copier correctOption. Ainsi :
     *   - RG02 respectée (la JSP ne voit jamais la bonne réponse),
     *   - aucune entité managée n'est modifiée (pas de risque d'UPDATE parasite).
     */
    public List<Question> findByChallengeId(Long challengeId) {
        List<Question> managed = em.createQuery(
                "SELECT q FROM Question q WHERE q.challenge.id = :cid AND q.active = true ORDER BY q.id ASC",
                Question.class)
                .setParameter("cid", challengeId)
                .getResultList();

        // IMPORTANT — on ne modifie JAMAIS les entités managées renvoyées par JPA.
        // Faire q.setCorrectOption(null) sur un objet attaché risquerait de
        // déclencher un UPDATE en base au prochain flush (Hibernate Dirty
        // Checking). À la place, on construit des copies "vue" détachées dont
        // correctOption reste null par construction : RG02 est respectée sans
        // aucun risque d'effet de bord sur la persistance.
        List<Question> views = new ArrayList<>(managed.size());
        for (Question q : managed) {
            Question v = new Question();
            v.setId(q.getId());
            // On ne copie PAS correctOption (volontairement).
            v.setQuestionText(q.getQuestionText());
            v.setOptionA(q.getOptionA());
            v.setOptionB(q.getOptionB());
            v.setOptionC(q.getOptionC());
            v.setOptionD(q.getOptionD());
            v.setPoints(q.getPoints());
            views.add(v);
        }
        return views;
    }

    /**
     * Renvoie une MAP {id_question -> correct_option} pour un défi.
     * Utilisé UNIQUEMENT par les services de correction (QuizService,
     * LogicService), côté serveur. Jamais envoyé au navigateur.
     *
     * On renvoie une List au lieu d'un Map car JPQL renvoie des tuples.
     */
    public List<Object[]> findCorrectOptions(Long challengeId) {
        return em.createQuery(
                "SELECT q.id, q.correctAnswer, q.points FROM Question q " +
                "WHERE q.challenge.id = :cid ORDER BY q.id ASC", Object[].class)
                .setParameter("cid", challengeId)
                .getResultList();
    }

    /**
     * Compte le nombre de questions d'un défi (utile pour vérifier qu'un
     * défi a bien 5 questions avant de le lancer).
     */
    public long countByChallenge(Long challengeId) {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.challenge.id = :cid", Long.class)
                .setParameter("cid", challengeId)
                .getSingleResult();
    }

    // ==================================================================
    // ÉCRITURES (CRUD admin) — create/update/findById hérités de GenericDAO.
    // ==================================================================
    public void delete(Long id) { findById(id).ifPresent(em::remove); }

    /** Soft delete admin : désactive sans effacer l'historique des attempts. */
    public void setActive(Long id, boolean active) {
        findById(id).ifPresent(q -> { q.setActive(active); update(q); });
    }

    /** Liste filtrée pour l'admin (catégorie et/ou actif). */
    public List<Question> findByFilters(Question.QuestionCategory category, Boolean active) {
        StringBuilder jpql = new StringBuilder("SELECT q FROM Question q WHERE 1=1");
        if (category != null) jpql.append(" AND q.category = :cat");
        if (active != null) jpql.append(" AND q.active = :act");
        jpql.append(" ORDER BY q.id DESC");
        var query = em.createQuery(jpql.toString(), Question.class);
        if (category != null) query.setParameter("cat", category);
        if (active != null) query.setParameter("act", active);
        return query.getResultList();
    }

    /** Toutes les questions d'un défi, triées par ordre. */
    public List<Question> findByChallenge(Long challengeId) {
        return em.createQuery(
                "SELECT q FROM Question q WHERE q.challenge.id = :cid AND q.active = true ORDER BY q.sortOrder ASC",
                Question.class)
                .setParameter("cid", challengeId)
                .getResultList();
    }

    public List<String> findQuestionTextsAlreadySeenInChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT DISTINCT q.questionText FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.challenge.id = :challengeId",
                String.class)
                .setParameter("userId", userId)
                .setParameter("challengeId", challengeId)
                .getResultList();
    }

    public List<Long> findQuestionIdsAlreadySeenInChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT DISTINCT q.id FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.challenge.id = :challengeId",
                Long.class)
                .setParameter("userId", userId)
                .setParameter("challengeId", challengeId)
                .getResultList();
    }

    public List<Question> findShuffledByChallengeExcluding(Long challengeId, List<Long> excludeIds) {
        return em.createQuery(
                "SELECT q FROM Question q WHERE q.challenge.id = :cid AND q.active = true AND q.id NOT IN :excludeIds ORDER BY RANDOM()",
                Question.class)
                .setParameter("cid", challengeId)
                .setParameter("excludeIds", excludeIds)
                .getResultList();
    }

    public List<String> findQuestionTextsAlreadySeen(Long userId, com.mysterycity.entity.Question.QuestionCategory category) {
        return em.createQuery(
                "SELECT DISTINCT q.questionText FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.category = :category",
                String.class)
                .setParameter("userId", userId)
                .setParameter("category", category)
                .getResultList();
    }

    public List<Long> findQuestionIdsAlreadySeen(Long userId, com.mysterycity.entity.Question.QuestionCategory category) {
        return em.createQuery(
                "SELECT DISTINCT q.id FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.category = :category",
                Long.class)
                .setParameter("userId", userId)
                .setParameter("category", category)
                .getResultList();
    }

    public List<Question> findRandomByCategoryExcluding(com.mysterycity.entity.Question.QuestionCategory category, Long userId, List<Long> excludeIds) {
        return em.createQuery(
                "SELECT q FROM Question q WHERE q.category = :category AND q.active = true AND q.id NOT IN :excludeIds ORDER BY RANDOM()",
                Question.class)
                .setParameter("category", category)
                .setParameter("excludeIds", excludeIds)
                .setMaxResults(10)
                .getResultList();
    }

    public List<Question> findByCategoryAndActive(com.mysterycity.entity.Question.QuestionCategory category) {
        return em.createQuery(
                "SELECT q FROM Question q WHERE q.category = :category AND q.active = true ORDER BY q.sortOrder ASC",
                Question.class)
                .setParameter("category", category)
                .getResultList();
    }
}
