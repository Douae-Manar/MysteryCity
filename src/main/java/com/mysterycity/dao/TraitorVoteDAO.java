package com.mysterycity.dao;

import com.mysterycity.entity.TraitorVote;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.NoResultException;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
@jakarta.transaction.Transactional
public class TraitorVoteDAO extends GenericDAO<TraitorVote> {
    public TraitorVoteDAO() {
        super(TraitorVote.class);
    }

    // Vote du joueur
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

    // Crée ou met à jour vote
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
