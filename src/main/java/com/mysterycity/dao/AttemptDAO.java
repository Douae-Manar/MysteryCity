package com.mysterycity.dao;

import com.mysterycity.entity.Attempt;
import com.mysterycity.entity.AttemptAnswer;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

/**
 * ============================================================================
 * AttemptDAO — Accès aux tentatives des joueurs.
 * ============================================================================
 * RESPONSABILITÉ (document de répartition, section 3.3 — tâche 3) :
 *   - create      : insère une nouvelle tentative (à chaque partie terminée).
 *   - saveAnswer  : enregistre le détail des réponses (attempt_answers).
 *   - findById    : charge une tentative (page de résultat).
 *   - findByUser  : historique d'un joueur (BF13 — utilisé par Membre 1
 *                   dans la page profile.jsp).
 *
 * CDI : @ApplicationScoped (stateless, EntityManager géré par le conteneur).
 * ============================================================================
 */
@ApplicationScoped
public class AttemptDAO extends GenericDAO<Attempt> {

    public AttemptDAO() {
        super(Attempt.class);
    }

    /**
     * Persiste une réponse donnée à une question (ligne attempt_answers).
     * Utilisé dans une boucle après chaque question du quiz/logic.
     */
    public AttemptAnswer saveAnswer(AttemptAnswer ans) {
        em.persist(ans);
        return ans;
    }

    /**
     * Persiste en une fois toutes les réponses d'une tentative.
     * Plus performant que saveAnswer en boucle : un seul flush.
     */
    public void saveAnswers(Attempt attempt, List<AttemptAnswer> answers) {
        for (AttemptAnswer ans : answers) {
            ans.setAttempt(attempt);
            em.persist(ans);
        }
        em.flush();
    }

    /**
     * Recherche une tentative par son ID, avec ses réponses détaillées
     * (pour la page de résultat). Utilise LEFT JOIN FETCH pour tout charger
     * en une seule requête (optimisation, voir cours Partie 5 sur le lazy
     * loading et le N+1 problem).
     */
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

    /**
     * Récupère l'historique des tentatives d'un joueur, trié du plus récent
     * au plus ancien. Utilisé par ProfileServlet (Membre 1) et la page
     * profile.jsp.
     *
     * On limite à 50 résultats pour la performance (Cahier §8).
     */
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

    /**
     * Renvoie le MEILLEUR score d'un joueur sur un défi (pour best_score
     * dans la progression). Utilisé par ProgressionService.markCompleted.
     */
    public int findBestScore(Long userId, Long challengeId) {
        Integer best = em.createQuery(
                "SELECT MAX(a.score) FROM Attempt a " +
                "WHERE a.user.id = :uid AND a.challenge.id = :cid", Integer.class)
                .setParameter("uid", userId)
                .setParameter("cid", challengeId)
                .getSingleResult();
        return best != null ? best : 0;
    }

    /**
     * Compte le nombre total de tentatives d'un joueur sur un défi (info
     * statistique pour l'admin, BF18).
     */
    public long countByUserAndChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT COUNT(a) FROM Attempt a " +
                "WHERE a.user.id = :uid AND a.challenge.id = :cid", Long.class)
                .setParameter("uid", userId)
                .setParameter("cid", challengeId)
                .getSingleResult();
    }

    /** Tentatives récentes d'un joueur, triées par date décroissante. */
    public List<Attempt> findRecentByUser(Long userId, int limit) {
        return em.createQuery(
                "SELECT a FROM Attempt a WHERE a.user.id = :uid ORDER BY a.startedAt DESC",
                Attempt.class)
                .setParameter("uid", userId)
                .setMaxResults(limit)
                .getResultList();
    }

    /** Historique des tentatives d'un joueur sur un défi donné. */
    public List<Attempt> findByUserAndChallenge(Long userId, Long challengeId) {
        return em.createQuery(
                "SELECT a FROM Attempt a WHERE a.user.id = :uid AND a.challenge.id = :cid ORDER BY a.startedAt DESC",
                Attempt.class)
                .setParameter("uid", userId)
                .setParameter("cid", challengeId)
                .getResultList();
    }

    /** Nombre de tentatives commencées depuis une date (stats admin). */
    public long countCreatedSince(java.time.LocalDateTime debut) {
        return em.createQuery(
                "SELECT COUNT(a) FROM Attempt a WHERE a.startedAt >= :d", Long.class)
                .setParameter("d", debut).getSingleResult();
    }

    /** Tentatives réussies (passed=true) depuis une date (stats admin). */
    public long countPassedSince(java.time.LocalDateTime debut) {
        return em.createQuery(
                "SELECT COUNT(a) FROM Attempt a WHERE a.startedAt >= :d AND a.passed = true", Long.class)
                .setParameter("d", debut).getSingleResult();
    }

    /** Stats du jour groupées par type de défi (admin) : [type, total, reussis]. */
    public List<Object[]> statsGroupByTypeDepuis(java.time.LocalDateTime debut) {
        return em.createQuery(
                "SELECT c.type, COUNT(a), " +
                "SUM(CASE WHEN a.passed = true THEN 1 ELSE 0 END) " +
                "FROM Attempt a JOIN a.challenge c WHERE a.startedAt >= :d GROUP BY c.type",
                Object[].class)
                .setParameter("d", debut).getResultList();
    }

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
