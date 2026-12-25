package com.mysterycity.dao;

import com.mysterycity.entity.EscapePuzzle;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour l'entité EscapePuzzle.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class EscapePuzzleDAO extends GenericDAO<EscapePuzzle> {

    public EscapePuzzleDAO() {
        super(EscapePuzzle.class);
    }

    public Optional<EscapePuzzle> findById(Long id) {
        return Optional.ofNullable(em.find(EscapePuzzle.class, id));
    }

    public List<EscapePuzzle> findBySession(Long sessionId) {
        return em.createNamedQuery("EscapePuzzle.findBySession", EscapePuzzle.class)
                .setParameter("sessionId", sessionId)
                .getResultList();
    }

    public List<EscapePuzzle> findBySessionAndOrder(Long sessionId, Integer order) {
        return em.createNamedQuery("EscapePuzzle.findBySessionAndOrder", EscapePuzzle.class)
                .setParameter("sessionId", sessionId)
                .setParameter("puzzleOrder", order)
                .getResultList();
    }
}
