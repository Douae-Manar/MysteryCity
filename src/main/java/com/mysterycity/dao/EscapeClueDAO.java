package com.mysterycity.dao;

import com.mysterycity.entity.EscapeClue;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour l'entité EscapeClue.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class EscapeClueDAO extends GenericDAO<EscapeClue> {

    public EscapeClueDAO() {
        super(EscapeClue.class);
    }

    public Optional<EscapeClue> findById(Long id) {
        return Optional.ofNullable(em.find(EscapeClue.class, id));
    }

    /** Tous les indices d'une énigme (tous joueurs). */
    public List<EscapeClue> findByPuzzle(Long puzzleId) {
        return em.createNamedQuery("EscapeClue.findByPuzzle", EscapeClue.class)
                .setParameter("puzzleId", puzzleId)
                .getResultList();
    }

    public List<EscapeClue> findByPuzzleAndPlayer(Long puzzleId, Long playerId) {
        return em.createQuery(
                "SELECT ec FROM EscapeClue ec WHERE ec.escapePuzzle.id = :puzzleId AND ec.player.id = :playerId", EscapeClue.class)
                .setParameter("puzzleId", puzzleId)
                .setParameter("playerId", playerId)
                .getResultList();
    }
}
