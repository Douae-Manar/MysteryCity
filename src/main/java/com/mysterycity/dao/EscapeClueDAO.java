package com.mysterycity.dao;

import com.mysterycity.entity.EscapeClue;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
@jakarta.transaction.Transactional
public class EscapeClueDAO extends GenericDAO<EscapeClue> {

    public EscapeClueDAO() {
        super(EscapeClue.class);
    }

    // Recherche par ID
    public Optional<EscapeClue> findById(Long id) {
        return Optional.ofNullable(em.find(EscapeClue.class, id));
    }

    // Indices du puzzle
    public List<EscapeClue> findByPuzzle(Long puzzleId) {
        return em.createNamedQuery("EscapeClue.findByPuzzle", EscapeClue.class)
                .setParameter("puzzleId", puzzleId)
                .getResultList();
    }

    // Indices du joueur
    public List<EscapeClue> findByPuzzleAndPlayer(Long puzzleId, Long playerId) {
        return em.createQuery(
                "SELECT ec FROM EscapeClue ec WHERE ec.escapePuzzle.id = :puzzleId AND ec.player.id = :playerId", EscapeClue.class)
                .setParameter("puzzleId", puzzleId)
                .setParameter("playerId", playerId)
                .getResultList();
    }
}
