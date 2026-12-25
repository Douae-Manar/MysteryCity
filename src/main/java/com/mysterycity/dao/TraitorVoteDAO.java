package com.mysterycity.dao;

import com.mysterycity.entity.TraitorVote;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.NoResultException;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour TraitorVote.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class TraitorVoteDAO extends GenericDAO<TraitorVote> {
    public TraitorVoteDAO() {
        super(TraitorVote.class);
    }

    /**
     * Trouve le vote d'un joueur dans un round (un seul vote par joueur et par round).
     * @param roundId ID du round
     * @param voterId ID du SessionPlayer votant
     * @return Optional contenant le vote
     */
    public Optional<TraitorVote> findByRoundAndVoter(Long roundId, Long voterId) {
        try {
            TraitorVote vote = em.createQuery(
                    "SELECT v FROM TraitorVote v WHERE v.traitorRound.id = :roundId " +
                    "AND v.voter.id = :voterId", TraitorVote.class)
                    .setParameter("roundId", roundId)
                    .setParameter("voterId", voterId)
                    .getSingleResult();
            return Optional.of(vote);
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    /**
     * Crée ou met à jour le vote d'un joueur dans un round (dernier vote compte).
     * Si le joueur a déjà voté, sa cible est remplacée.
     * @param vote Le vote à enregistrer
     */
    public void upsertVote(TraitorVote vote) {
        Optional<TraitorVote> existing = findByRoundAndVoter(
            vote.getTraitorRound().getId(),
            vote.getVoter().getId()
        );
        if (existing.isPresent()) {
            TraitorVote existingVote = existing.get();
            existingVote.setTarget(vote.getTarget());
            existingVote.setCastAt(java.time.LocalDateTime.now());
            update(existingVote);
        } else {
            create(vote);
        }
    }
}
