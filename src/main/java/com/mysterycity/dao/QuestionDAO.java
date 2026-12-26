package com.mysterycity.dao;

import com.mysterycity.entity.Question;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class QuestionDAO extends GenericDAO<Question> {

    public QuestionDAO() {
        super(Question.class);
    }

    // Recherche par défi ID
    public List<Question> findByChallengeId(Long challengeId) {
        List<Question> managed = em.createQuery(
                "SELECT q FROM Question q WHERE q.challenge.id = :cid AND q.active = true ORDER BY q.id ASC",
                Question.class)
                .setParameter("cid", challengeId)
                .getResultList();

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

    // Bonnes réponses du défi
    public List<Object[]> findCorrectOptions(Long challengeId) {
        return em.createQuery(
                "SELECT q.id, q.correctOption, q.points FROM Question q " +
                "WHERE q.challenge.id = :cid ORDER BY q.id ASC", Object[].class)
                .setParameter("cid", challengeId)
                .getResultList();
    }

    // Compte par défi
    public long countByChallenge(Long challengeId) {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.challenge.id = :cid", Long.class)
                .setParameter("cid", challengeId)
                .getSingleResult();
    }

    // Compte actifs par défi
    public long countActiveByChallenge(Long challengeId) {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.challenge.id = :cid AND q.active = true", Long.class)
                .setParameter("cid", challengeId)
                .getSingleResult();
    }

    // Écritures CRUD admin
    public void delete(Long id) { findById(id).ifPresent(em::remove); }

    // Définit actifs
    public void setActive(Long id, boolean active) {
        findById(id).ifPresent(q -> { q.setActive(active); update(q); });
    }

    // Compte actives
    public long countActives() {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.active = true", Long.class)
                .getSingleResult();
    }

    // Compte inactives
    public long countInactives() {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.active = false", Long.class)
                .getSingleResult();
    }

    // Compte en attente modération
    public long countEnAttenteModeration() {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.active = false "
                + "AND q.origine = :o AND q.id NOT IN "
                + "(SELECT aa.question.id FROM AttemptAnswer aa)", Long.class)
                .setParameter("o", Question.Origine.GENEREE_IA)
                .getSingleResult();
    }

    // Compte générées IA
    public long countGenereesIA() {
        return em.createQuery(
                "SELECT COUNT(q) FROM Question q WHERE q.origine = :o",
                Long.class)
                .setParameter("o", Question.Origine.GENEREE_IA)
                .getSingleResult();
    }

    // Compte questions de réserve
    public long compterReserve(Long challengeId, Question.QuestionCategory cat) {
        StringBuilder jpql = new StringBuilder(
                "SELECT COUNT(q) FROM Question q WHERE q.challenge.id = :cid "
                + "AND (q.active = true OR q.id NOT IN "
                + "(SELECT aa.question.id FROM AttemptAnswer aa))");
        if (cat != null) jpql.append(" AND q.category = :cat");
        var query = em.createQuery(jpql.toString(), Long.class)
                .setParameter("cid", challengeId);
        if (cat != null) query.setParameter("cat", cat);
        return query.getSingleResult();
    }

    // Question référencée
    public boolean estReferencee(Long questionId) {
        Long n = em.createQuery(
                "SELECT COUNT(aa) FROM AttemptAnswer aa WHERE aa.question.id = :qid", Long.class)
                .setParameter("qid", questionId)
                .getSingleResult();
        return n != null && n > 0;
    }

    // Purge questions orphelines
    public int purgerInactivesNonReferencees() {
        return em.createQuery(
                "DELETE FROM Question q WHERE q.active = false " +
                "AND q.id NOT IN (SELECT aa.question.id FROM AttemptAnswer aa)")
                .executeUpdate();
    }

    // Purge anciennes inactives
    public int purgerAnciennesInactives(Long challengeId, int max) {
        return purgerAnciennesInactives(challengeId, null, max);
    }

    // Purge anciennes inactives
    public int purgerAnciennesInactives(Long challengeId,
                                        Question.QuestionCategory cat, int max) {
        String filtreCat = cat != null ? " AND q.category = :cat" : "";
        var select = em.createQuery(
                "SELECT q.id FROM Question q WHERE q.challenge.id = :cid " +
                "AND q.active = false " + filtreCat + " " +
                "AND q.id NOT IN (SELECT aa.question.id FROM AttemptAnswer aa) " +
                "ORDER BY q.id DESC", Long.class)
                .setParameter("cid", challengeId);
        if (cat != null) select.setParameter("cat", cat);
        List<Long> aConserver = select.setMaxResults(max).getResultList();
        String jpql = "DELETE FROM Question q WHERE q.challenge.id = :cid " +
                "AND q.active = false " + filtreCat + " " +
                "AND q.id NOT IN (SELECT aa.question.id FROM AttemptAnswer aa)" +
                (aConserver.isEmpty() ? "" : " AND q.id NOT IN :ids");
        var delete = em.createQuery(jpql).setParameter("cid", challengeId);
        if (cat != null) delete.setParameter("cat", cat);
        if (!aConserver.isEmpty()) delete.setParameter("ids", aConserver);
        return delete.executeUpdate();
    }

    // Filtre les questions
    public List<Question> findByFilters(Question.QuestionCategory category, Boolean active,
                                        Boolean enAttente) {
        StringBuilder jpql = new StringBuilder("SELECT q FROM Question q WHERE 1=1");
        if (category != null) jpql.append(" AND q.category = :cat");
        if (Boolean.TRUE.equals(enAttente)) {
            jpql.append(" AND q.active = false AND q.origine = :orig "
                    + "AND q.id NOT IN (SELECT aa.question.id FROM AttemptAnswer aa)");
        } else if (active != null) {
            jpql.append(" AND q.active = :act");
        }
        jpql.append(" ORDER BY q.id DESC");
        var query = em.createQuery(jpql.toString(), Question.class);
        if (category != null) query.setParameter("cat", category);
        if (Boolean.TRUE.equals(enAttente)) {
            query.setParameter("orig", Question.Origine.GENEREE_IA);
        } else if (active != null) {
            query.setParameter("act", active);
        }
        return query.getResultList();
    }

    // Recherche par défi
    public List<Question> findByChallenge(Long challengeId) {
        return em.createQuery(
                "SELECT q FROM Question q WHERE q.challenge.id = :cid AND q.active = true ORDER BY q.sortOrder ASC",
                Question.class)
                .setParameter("cid", challengeId)
                .getResultList();
    }

    // Textes déjà vus
    public List<String> findQuestionTextsAlreadySeenInChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT DISTINCT q.questionText FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.challenge.id = :challengeId",
                String.class)
                .setParameter("userId", userId)
                .setParameter("challengeId", challengeId)
                .getResultList();
    }

    // IDs déjà vus
    public List<Long> findQuestionIdsAlreadySeenInChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT DISTINCT q.id FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.challenge.id = :challengeId",
                Long.class)
                .setParameter("userId", userId)
                .setParameter("challengeId", challengeId)
                .getResultList();
    }

    // Tirage sans répétition
    public List<Question> findShuffledByChallengeExcluding(Long challengeId, List<Long> excludeIds) {
        List<Question> questions = em.createQuery(
                "SELECT q FROM Question q WHERE q.challenge.id = :cid AND q.active = true AND q.id NOT IN :excludeIds",
                Question.class)
                .setParameter("cid", challengeId)
                .setParameter("excludeIds", excludeIds)
                .getResultList();
        java.util.Collections.shuffle(questions);
        return questions;
    }

    // Textes déjà vus
    public List<String> findQuestionTextsAlreadySeen(Long userId, com.mysterycity.entity.Question.QuestionCategory category) {
        return em.createQuery(
                "SELECT DISTINCT q.questionText FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.category = :category",
                String.class)
                .setParameter("userId", userId)
                .setParameter("category", category)
                .getResultList();
    }

    // IDs déjà vus
    public List<Long> findQuestionIdsAlreadySeen(Long userId, com.mysterycity.entity.Question.QuestionCategory category) {
        return em.createQuery(
                "SELECT DISTINCT q.id FROM Question q, AttemptAnswer aa, Attempt a " +
                "WHERE aa.question = q AND aa.attempt = a AND a.user.id = :userId AND q.category = :category",
                Long.class)
                .setParameter("userId", userId)
                .setParameter("category", category)
                .getResultList();
    }

    // Tirage aléatoire hors vus
    public List<Question> findRandomByCategoryExcluding(com.mysterycity.entity.Question.QuestionCategory category, Long userId, List<Long> excludeIds) {
        return findRandomByCategoryExcluding(category, userId, excludeIds, null);
    }

    // Tirage aléatoire hors vus
    public List<Question> findRandomByCategoryExcluding(com.mysterycity.entity.Question.QuestionCategory category, Long userId, List<Long> excludeIds, Long challengeId) {
        String requete = "SELECT q FROM Question q WHERE q.category = :category AND q.active = true " +
                "AND q.id NOT IN :excludeIds " +
                "AND (q.optionA <> '-' OR q.optionB <> '-' OR q.optionC <> '-' OR q.optionD <> '-')" +
                (challengeId != null ? " AND q.challenge.id = :challengeId" : "");
        var query = em.createQuery(requete, Question.class)
                .setParameter("category", category)
                .setParameter("excludeIds", excludeIds);
        if (challengeId != null) query.setParameter("challengeId", challengeId);
        List<Question> questions = query.getResultList();
        java.util.Collections.shuffle(questions);
        return questions.size() > 10 ? questions.subList(0, 10) : questions;
    }

    // Questions par catégorie
    public List<Question> findByCategoryAndActive(com.mysterycity.entity.Question.QuestionCategory category) {
        return findByCategoryAndActive(category, null);
    }

    // Questions par catégorie
    public List<Question> findByCategoryAndActive(com.mysterycity.entity.Question.QuestionCategory category, Long challengeId) {
        String requete = "SELECT q FROM Question q WHERE q.category = :category AND q.active = true " +
                "AND (q.optionA <> '-' OR q.optionB <> '-' OR q.optionC <> '-' OR q.optionD <> '-')" +
                (challengeId != null ? " AND q.challenge.id = :challengeId" : "") +
                " ORDER BY q.sortOrder ASC";
        var query = em.createQuery(requete, Question.class)
                .setParameter("category", category);
        if (challengeId != null) query.setParameter("challengeId", challengeId);
        return query.getResultList();
    }
}

