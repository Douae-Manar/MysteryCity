package com.mysterycity.dao;

import com.mysterycity.entity.Challenge;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

/**
 * ============================================================================
 * ChallengeDAO — Accès aux défis (étapes de la ville).
 * ============================================================================
 * RESPONSABILITÉ (répartition des tâches, section 3.3 du document de
 * répartition) :
 *   - Le Membre 2 (moi) écrit les LECTURES : findAllActive, findById,
 *     findByOrderIndex, findNext.
 *   - Le Membre 1 ajoutera les ÉCRITURES (create, update, delete, setActive)
 *     après la première fusion des branches.
 *
 * CDI : @ApplicationScoped — un seul DAO partagé, sans état.
 * ============================================================================
 */
@ApplicationScoped
public class ChallengeDAO extends AbstractDAO {

    /**
     * Liste tous les défis ACTIFS, triés par ordre de la ville (RG04).
     * Utilisé par ChallengeServlet pour afficher la page games/challenges.jsp.
     *
     * JPQL : on filtre is_active = true car un défi désactivé n'est pas
     * visible par les joueurs (RG04).
     */
    public List<Challenge> findAllActive() {
        return em.createQuery(
                "SELECT c FROM Challenge c WHERE c.active = true ORDER BY c.orderIndex ASC",
                Challenge.class)
                .getResultList();
    }

    /**
     * Liste TOUS les défis (actifs et inactifs), triés par ordre.
     * Utilisé par l'admin (Membre 1).
     */
    public List<Challenge> findAll() {
        return em.createQuery(
                "SELECT c FROM Challenge c ORDER BY c.orderIndex ASC", Challenge.class)
                .getResultList();
    }

    /**
     * Recherche un défi par son ID.
     */
    public Optional<Challenge> findById(Long id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(em.find(Challenge.class, id));
    }

    /**
     * Recherche un défi par son numéro d'ordre dans la ville (1, 2, 3, 4).
     * Utilisé pour trouver la "première étape" et la "suivante" dans la
     * logique de progression (ProgressionService).
     */
    public Optional<Challenge> findByOrderIndex(int orderIndex) {
        List<Challenge> list = em.createQuery(
                "SELECT c FROM Challenge c WHERE c.orderIndex = :i AND c.active = true ORDER BY c.id ASC",
                Challenge.class)
                .setParameter("i", orderIndex)
                .setMaxResults(1)
                .getResultList();
        return list.stream().findFirst();
    }

    /**
     * Recherche le PREMIER défi actif (ordre le plus petit).
     * Utilisé à l'inscription (Membre 1) pour débloquer la première étape.
     */
    public Optional<Challenge> findFirstActive() {
        List<Challenge> list = em.createQuery(
                "SELECT c FROM Challenge c WHERE c.active = true " +
                "ORDER BY c.orderIndex ASC, c.id ASC", Challenge.class)
                .setMaxResults(1)
                .getResultList();
        return list.stream().findFirst();
    }

    /**
     * Recherche le défi SUIVANT (order_index + 1). Utilisé pour débloquer
     * l'étape suivante quand le joueur réussit (ProgressionService.unlockNext).
     */
    public Optional<Challenge> findNext(Challenge current) {
        if (current == null) return Optional.empty();
        return findByOrderIndex(current.getOrderIndex() + 1);
    }

    // ==================================================================
    // ÉCRITURES (CRUD admin) — écrites par le Membre 1 après fusion.
    // ==================================================================
    public Challenge create(Challenge c) { em.persist(c); return c; }
    public Challenge update(Challenge c) { return em.merge(c); }
    public void setActive(Long id, boolean active) {
        Challenge c = em.find(Challenge.class, id);
        if (c != null) c.setActive(active);
    }
    public boolean delete(Long id) {
        Challenge c = em.find(Challenge.class, id);
        if (c == null) return false;
        em.remove(c);
        return true;
    }

    // Méthodes pour compatibilité avec model/
    public List<Challenge> findByLocation(com.mysterycity.entity.Progression.Location location) {
        return em.createQuery(
                "SELECT c FROM Challenge c WHERE c.location = :location AND c.active = true ORDER BY c.sortOrder ASC",
                Challenge.class)
                .setParameter("location", location)
                .getResultList();
    }

    public List<Challenge> findByType(com.mysterycity.entity.Challenge.ChallengeType type) {
        return em.createQuery(
                "SELECT c FROM Challenge c WHERE c.type = :type AND c.active = true ORDER BY c.sortOrder ASC",
                Challenge.class)
                .setParameter("type", type)
                .getResultList();
    }

    public List<Challenge> findByLocationAndLevel(com.mysterycity.entity.Progression.Location location, Integer level) {
        return em.createQuery(
                "SELECT c FROM Challenge c WHERE c.location = :location AND c.level = :level AND c.active = true ORDER BY c.sortOrder ASC",
                Challenge.class)
                .setParameter("location", location)
                .setParameter("level", level)
                .getResultList();
    }
}
