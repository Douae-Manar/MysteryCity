package com.mysterycity.dao;

import com.mysterycity.entity.TraitorRound;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;

/**
 * DAO pour TraitorRound.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class TraitorRoundDAO extends GenericDAO<TraitorRound> {
    public TraitorRoundDAO() {
        super(TraitorRound.class);
    }

    public List<TraitorRound> findBySession(Long sessionId) {
        return em.createQuery("SELECT r FROM TraitorRound r WHERE r.gameSession.id = :sessionId", TraitorRound.class)
                .setParameter("sessionId", sessionId)
                .getResultList();
    }
}
