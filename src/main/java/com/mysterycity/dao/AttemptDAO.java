package com.mysterycity.dao;

import com.mysterycity.entity.Attempt;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour l'entité Attempt.
 * Gère les opérations de persistance pour les tentatives de jeu.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class AttemptDAO extends GenericDAO<Attempt> {

    public AttemptDAO() {
        super(Attempt.class);
    }

    /**
     * Trouve une tentative par son ID.
     * @param id L'ID de la tentative
     * @return Optional contenant la tentative si trouvée
     */
    public Optional<Attempt> findById(Long id) {
        return Optional.ofNullable(em.find(Attempt.class, id));
    }

    /**
     * Trouve toutes les tentatives d'un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @return Liste des tentatives de l'utilisateur
     */
    public List<Attempt> findByUser(Long userId) {
        return em.createNamedQuery("Attempt.findByUser", Attempt.class)
                .setParameter("userId", userId)
                .getResultList();
    }

    /**
     * Trouve toutes les tentatives pour un défi spécifique.
     * @param challengeId L'ID du défi
     * @return Liste des tentatives pour ce défi
     */
    public List<Attempt> findByChallenge(Long challengeId) {
        return em.createNamedQuery("Attempt.findByChallenge", Attempt.class)
                .setParameter("challengeId", challengeId)
                .getResultList();
    }

    /**
     * Trouve les tentatives d'un utilisateur pour un défi spécifique.
     * @param userId L'ID de l'utilisateur
     * @param challengeId L'ID du défi
     * @return Liste des tentatives correspondantes
     */
    public List<Attempt> findByUserAndChallenge(Long userId, Long challengeId) {
        return em.createNamedQuery("Attempt.findByUserAndChallenge", Attempt.class)
                .setParameter("userId", userId)
                .setParameter("challengeId", challengeId)
                .getResultList();
    }

    /**
     * Retourne les tentatives récentes d'un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @param limit Nombre maximum de résultats
     * @return Liste des tentatives récentes
     */
    public List<Attempt> findRecentByUser(Long userId, int limit) {
        return em.createNamedQuery("Attempt.findRecentByUser", Attempt.class)
                .setParameter("userId", userId)
                .setMaxResults(limit)
                .getResultList();
    }

    /**
     * Vérifie si l'utilisateur a au moins une tentative réussie
     * sur un défi actif d'un lieu donné.
     * @param userId L'ID de l'utilisateur
     * @param location Le lieu (Progression.Location)
     * @return true si au moins une tentative réussie existe
     */
    public boolean existsPassedAttemptForLocation(Long userId, com.mysterycity.entity.Progression.Location location) {
        Long count = em.createQuery(
                "SELECT COUNT(a) FROM Attempt a " +
                "WHERE a.user.id = :userId AND a.passed = true " +
                "AND a.challenge.location = :location AND a.challenge.active = true", Long.class)
                .setParameter("userId", userId)
                .setParameter("location", location)
                .getSingleResult();
        return count != null && count > 0;
    }

    /**
     * Compte les tentatives terminées depuis une date (stats admin).
     * @param debut Début de la période
     * @param reussies true = réussies seulement, false = toutes
     * @return Le nombre de tentatives
     */
    public long countCompletedSince(java.time.LocalDateTime debut, boolean reussies) {
        String jpql = "SELECT COUNT(a) FROM Attempt a WHERE a.completed = true " +
                "AND a.completedAt >= :debut" + (reussies ? " AND a.passed = true" : "");
        return em.createQuery(jpql, Long.class)
                .setParameter("debut", debut)
                .getSingleResult();
    }

}
