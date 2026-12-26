package com.mysterycity.dao;

import com.mysterycity.entity.Attempt;
import com.mysterycity.entity.AttemptAnswer;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class AttemptDAO extends GenericDAO<Attempt> {

    public AttemptDAO() {
        super(Attempt.class);
    }

    // Sauvegarde réponse
    public AttemptAnswer saveAnswer(AttemptAnswer ans) {
        em.persist(ans);
        return ans;
    }

    // Sauvegarde réponses
    public void saveAnswers(Attempt attempt, List<AttemptAnswer> answers) {
        for (AttemptAnswer ans : answers) {
            ans.setAttempt(attempt);
            em.persist(ans);
        }
        em.flush();
    }

    // Recherche par ID
    public Optional<Attempt> findById(Long id) {
        if (id == null) return Optional.empty();
        try {
            Attempt a = em.createQuery(
                    "SELECT DISTINCT a FROM Attempt a " +
                    "LEFT JOIN FETCH a.user " +
                    "LEFT JOIN FETCH a.challenge " +
                    "WHERE a.id = :id", Attempt.class)
                    .setParameter("id", id)
                    .getSingleResult();
            return Optional.of(a);
        } catch (jakarta.persistence.NoResultException e) {
            return Optional.empty();
        }
    }

    // Recherche par utilisateur
    public List<Attempt> findByUser(Long userId) {
        return em.createQuery(
                "SELECT a FROM Attempt a " +
                "JOIN FETCH a.challenge " +
                "WHERE a.user.id = :uid " +
                "ORDER BY a.completedAt DESC", Attempt.class)
                .setParameter("uid", userId)
                .setMaxResults(50)
                .getResultList();
    }

    // Meilleur score
    public int findBestScore(Long userId, Long challengeId) {
        Integer best = em.createQuery(
                "SELECT MAX(a.score) FROM Attempt a " +
                "WHERE a.user.id = :uid AND a.challenge.id = :cid", Integer.class)
                .setParameter("uid", userId)
                .setParameter("cid", challengeId)
                .getSingleResult();
        return best != null ? best : 0;
    }

    // Nombre de tentatives
    public long countByUserAndChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT COUNT(a) FROM Attempt a " +
                "WHERE a.user.id = :uid AND a.challenge.id = :cid", Long.class)
                .setParameter("uid", userId)
                .setParameter("cid", challengeId)
                .getSingleResult();
    }

    // Tentatives récentes
    public List<Attempt> findRecentByUser(Long userId, int limit) {
        return em.createQuery(
                "SELECT a FROM Attempt a WHERE a.user.id = :uid ORDER BY a.startedAt DESC",
                Attempt.class)
                .setParameter("uid", userId)
                .setMaxResults(limit)
                .getResultList();
    }

    // Tentatives du défi
    public List<Attempt> findByUserAndChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT a FROM Attempt a WHERE a.user.id = :uid AND a.challenge.id = :cid ORDER BY a.startedAt DESC",
                Attempt.class)
                .setParameter("uid", userId)
                .setParameter("cid", challengeId)
                .getResultList();
    }

    // Tentatives depuis date
    public long countCreatedSince(java.time.LocalDateTime debut) {
        return em.createQuery(
                "SELECT COUNT(a) FROM Attempt a WHERE a.startedAt >= :d", Long.class)
                .setParameter("d", debut).getSingleResult();
    }

    // Réussites depuis date
    public long countPassedSince(java.time.LocalDateTime debut) {
        return em.createQuery(
                "SELECT COUNT(a) FROM Attempt a WHERE a.startedAt >= :d AND a.passed = true", Long.class)
                .setParameter("d", debut).getSingleResult();
    }

    // Stats par type
    public List<Object[]> statsGroupByTypeDepuis(java.time.LocalDateTime debut) {
        return em.createQuery(
                "SELECT c.type, COUNT(a), " +
                "SUM(CASE WHEN a.passed = true THEN 1 ELSE 0 END) " +
                "FROM Attempt a JOIN a.challenge c WHERE a.startedAt >= :d GROUP BY c.type",
                Object[].class)
                .setParameter("d", debut).getResultList();
    }

    // Réussite sur lieu
    public boolean existsPassedAttemptForLocation(Long userId, com.mysterycity.entity.Progression.Location location) {
        Long count = em.createQuery(
                "SELECT COUNT(a) FROM Attempt a WHERE a.user.id = :uid AND a.challenge.location = :loc AND a.passed = true",
                Long.class)
                .setParameter("uid", userId)
                .setParameter("loc", location)
                .getSingleResult();
        return count != null && count > 0;
    }
}
