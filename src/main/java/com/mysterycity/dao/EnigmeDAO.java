package com.mysterycity.dao;

import com.mysterycity.entity.Enigme;
import com.mysterycity.entity.GameSession;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@ApplicationScoped
@jakarta.transaction.Transactional
public class EnigmeDAO extends GenericDAO<Enigme> {

    public EnigmeDAO() {
        super(Enigme.class);
    }

    // Recherche par ID
    public Optional<Enigme> findById(Long id) {
        return Optional.ofNullable(em.find(Enigme.class, id));
    }

    // Énigmes actives
    public List<Enigme> findActives() {
        return em.createQuery(
                "SELECT e FROM Enigme e WHERE e.active = true ORDER BY e.id", Enigme.class)
                .getResultList();
    }

    // Énigmes par statut
    public List<Enigme> findByActive(Boolean active) {
        return em.createQuery(
                "SELECT e FROM Enigme e WHERE e.active = :a ORDER BY e.id DESC", Enigme.class)
                .setParameter("a", active)
                .getResultList();
    }

    // Compte actives
    public long countActives() {
        return em.createQuery(
                "SELECT COUNT(e) FROM Enigme e WHERE e.active = true", Long.class)
                .getSingleResult();
    }

    // Titres récents
    public Set<String> findTitresSessionsRecents(int nbSessions) {
        List<Long> ids = em.createQuery(
                "SELECT s.id FROM GameSession s WHERE s.gameType = :gt " +
                "ORDER BY s.id DESC", Long.class)
                .setParameter("gt", GameSession.GameType.ESCAPE_ROOM)
                .setMaxResults(nbSessions)
                .getResultList();
        if (ids.isEmpty()) return Set.of();
        return new HashSet<>(em.createQuery(
                "SELECT DISTINCT p.title FROM EscapePuzzle p " +
                "WHERE p.gameSession.id IN :ids", String.class)
                .setParameter("ids", ids)
                .getResultList());
    }

    // Active/désactive
    public void setActive(Long id, Boolean active) {
        findById(id).ifPresent(e -> {
            e.setActive(active);
            update(e);
        });
    }
}
