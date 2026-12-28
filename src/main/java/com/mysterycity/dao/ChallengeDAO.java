package com.mysterycity.dao;

import com.mysterycity.entity.Challenge;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class ChallengeDAO extends GenericDAO<Challenge> {

    public ChallengeDAO() {
        super(Challenge.class);
    }

    // Défis actifs
    public List<Challenge> findAllActive() {
        return em.createQuery(
                "SELECT c FROM Challenge c WHERE c.active = true ORDER BY c.sortOrder ASC",
                Challenge.class)
                .getResultList();
    }

    // Recherche tout
    public List<Challenge> findAll() {
        return em.createQuery(
                "SELECT c FROM Challenge c ORDER BY c.sortOrder ASC", Challenge.class)
                .getResultList();
    }

    // Recherche par ID
    @Override
    public Optional<Challenge> findById(Long id) {
        if (id == null) return Optional.empty();
        return super.findById(id);
    }

    // Défi par ordre
    public Optional<Challenge> findBySortOrder(int sortOrder) {
        List<Challenge> list = em.createQuery(
                "SELECT c FROM Challenge c WHERE c.sortOrder = :i AND c.active = true ORDER BY c.id ASC",
                Challenge.class)
                .setParameter("i", sortOrder)
                .setMaxResults(1)
                .getResultList();
        return list.stream().findFirst();
    }

    // Premier défi actif
    public Optional<Challenge> findFirstActive() {
        List<Challenge> list = em.createQuery(
                "SELECT c FROM Challenge c WHERE c.active = true " +
                "ORDER BY c.sortOrder ASC, c.id ASC", Challenge.class)
                .setMaxResults(1)
                .getResultList();
        return list.stream().findFirst();
    }

    // Défi suivant
    public Optional<Challenge> findNext(Challenge current) {
        if (current == null) return Optional.empty();
        return findBySortOrder(current.getSortOrder() + 1);
    }

    // Activation / désactivation (admin)
    public void setActive(Long id, boolean active) {
        findById(id).ifPresent(c -> c.setActive(active));
    }

    // Défis du lieu
    public List<Challenge> findByLocation(com.mysterycity.entity.Progression.Location location) {
        return em.createQuery(
                "SELECT c FROM Challenge c WHERE c.location = :location AND c.active = true ORDER BY c.sortOrder ASC",
                Challenge.class)
                .setParameter("location", location)
                .getResultList();
    }

    // Défis par type
    public List<Challenge> findByType(com.mysterycity.entity.Challenge.ChallengeType type) {
        return em.createQuery(
                "SELECT c FROM Challenge c WHERE c.type = :type AND c.active = true ORDER BY c.sortOrder ASC",
                Challenge.class)
                .setParameter("type", type)
                .getResultList();
    }

    // Défis par lieu/niveau
    public List<Challenge> findByLocationAndLevel(com.mysterycity.entity.Progression.Location location, Integer level) {
        return em.createQuery(
                "SELECT c FROM Challenge c WHERE c.location = :location AND c.level = :level AND c.active = true ORDER BY c.sortOrder ASC",
                Challenge.class)
                .setParameter("location", location)
                .setParameter("level", level)
                .getResultList();
    }

    // Crée défi arène si absent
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

