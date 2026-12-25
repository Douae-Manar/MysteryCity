package com.mysterycity.dao;

import com.mysterycity.entity.Challenge;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * ============================================================================
 * ChallengeDAO — Accès aux défis (étapes de la ville).
 * ============================================================================
 * RESPONSABILITÉ (répartition des tâches, section 3.3 du document de
 * répartition) :
 *   - Le Membre 2 (moi) écrit les LECTURES : findAllActive, findById,
 *     findBySortOrder, findNext.
 *   - Le Membre 1 ajoutera les ÉCRITURES (create, update, delete, setActive)
 *     après la première fusion des branches.
 *
 * CDI : @ApplicationScoped — un seul DAO partagé, sans état.
 * ============================================================================
 */
@ApplicationScoped
public class ChallengeDAO extends GenericDAO<Challenge> {

    public ChallengeDAO() {
        super(Challenge.class);
    }

    /**
     * Liste tous les défis ACTIFS, triés par ordre de la ville (RG04).
     * Utilisé par ChallengeServlet pour afficher la page games/challenges.jsp.
     *
     * JPQL : on filtre is_active = true car un défi désactivé n'est pas
     * visible par les joueurs (RG04).
     */
    public List<Challenge> findAllActive() {
        return em.createQuery(
                "SELECT c FROM Challenge c WHERE c.active = true ORDER BY c.sortOrder ASC",
                Challenge.class)
                .getResultList();
    }

    /**
     * Liste TOUS les défis (actifs et inactifs), triés par ordre.
     * Utilisé par l'admin (Membre 1).
     */
    public List<Challenge> findAll() {
        return em.createQuery(
                "SELECT c FROM Challenge c ORDER BY c.sortOrder ASC", Challenge.class)
                .getResultList();
    }

    /**
     * Recherche un défi par son ID (null-safe).
     */
    @Override
    public Optional<Challenge> findById(Long id) {
        if (id == null) return Optional.empty();
        return super.findById(id);
    }

    /**
     * Recherche un défi par son numéro d'ordre dans la ville (1, 2, 3, 4).
     * Utilisé pour trouver la "première étape" et la "suivante" dans la
     * logique de progression (ProgressionService).
     */
    public Optional<Challenge> findBySortOrder(int sortOrder) {
        List<Challenge> list = em.createQuery(
                "SELECT c FROM Challenge c WHERE c.sortOrder = :i AND c.active = true ORDER BY c.id ASC",
                Challenge.class)
                .setParameter("i", sortOrder)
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
                "ORDER BY c.sortOrder ASC, c.id ASC", Challenge.class)
                .setMaxResults(1)
                .getResultList();
        return list.stream().findFirst();
    }

    /**
     * Recherche le défi SUIVANT (sortOrder + 1). Utilisé pour débloquer
     * l'étape suivante quand le joueur réussit (ProgressionService.unlockNext).
     */
    public Optional<Challenge> findNext(Challenge current) {
        if (current == null) return Optional.empty();
        return findBySortOrder(current.getSortOrder() + 1);
    }

    // ==================================================================
    // Activation / désactivation (admin)
    // ==================================================================
    public void setActive(Long id, boolean active) {
        findById(id).ifPresent(c -> c.setActive(active));
    }

    /** Défis actifs d'un lieu donné (ex. toutes les énigmes du laboratoire). */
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

    /**
     * Migration idempotente : la colonne challenges.type est un ENUM MySQL
     * que ddl-auto=update ne modifie pas — on ajoute 'ARENA' (jeu de
     * réflexes de l'Arène, distinct du quiz). Exécutée à chaque boot par
     * PlanificateurSalles ; sans effet si déjà migrée.
     */
    @Transactional
    public void ajouterArenaALenumType() {
        em.createNativeQuery("ALTER TABLE challenges MODIFY COLUMN `type` "
                + "ENUM('ENIGME','ESCAPE_ROOM','MEMORY','QUIZ','TRAITOR','ARENA') NOT NULL")
                .executeUpdate();
    }

    /**
     * Seed idempotent : crée le défi ARENE (localisation Arène) si absent —
     * nécessaire pour enregistrer les scores du jeu de réflexes.
     * @return true si un défi a été créé
     */
    @Transactional
    public boolean creerDefiAreneSiAbsent(int xpReward, int passingScore, int timeLimit) {
        boolean existe = findByType(Challenge.ChallengeType.ARENA).stream()
                .anyMatch(c -> c.getLocation() == com.mysterycity.entity.Progression.Location.ARENE
                        && Boolean.TRUE.equals(c.getActive()));
        if (existe) return false;
        Challenge c = new Challenge("Arène — Réflexes", Challenge.ChallengeType.ARENA,
                com.mysterycity.entity.Progression.Location.ARENE, 1);
        c.setDescription("Jeu de réflexes chronométré : touchez les boucliers et "
                + "cristaux, évitez les pièges en 30 secondes.");
        c.setXpReward(xpReward);
        c.setPassingScore(passingScore);
        c.setTimeLimit(timeLimit);
        c.setMinPlayers(1);
        c.setMaxPlayers(1);
        c.setSortOrder(4);
        create(c);
        return true;
    }
}
