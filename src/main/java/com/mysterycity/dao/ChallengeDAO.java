package com.mysterycity.dao;

import com.mysterycity.entity.Challenge;
import com.mysterycity.entity.Progression;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour l'entité Challenge.
 * Gère les opérations de persistance pour les défis/mini-jeux.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class ChallengeDAO extends GenericDAO<Challenge> {

    public ChallengeDAO() {
        super(Challenge.class);
    }

    /**
     * Trouve un défi par son ID.
     * @param id L'ID du défi
     * @return Optional contenant le défi si trouvé
     */
    public Optional<Challenge> findById(Long id) {
        return Optional.ofNullable(em.find(Challenge.class, id));
    }

    /**
     * Trouve tous les défis pour un lieu spécifique.
     * @param location Le lieu
     * @return Liste des défis pour ce lieu
     */
    public List<Challenge> findByLocation(Progression.Location location) {
        return em.createNamedQuery("Challenge.findByLocation", Challenge.class)
                .setParameter("location", location)
                .getResultList();
    }

    /**
     * Trouve tous les défis d'un type spécifique.
     * @param type Le type de défi
     * @return Liste des défis de ce type
     */
    public List<Challenge> findByType(Challenge.ChallengeType type) {
        return em.createNamedQuery("Challenge.findByType", Challenge.class)
                .setParameter("type", type)
                .getResultList();
    }

    /**
     * Trouve tous les défis pour un lieu et un niveau spécifiques.
     * @param location Le lieu
     * @param level Le niveau
     * @return Liste des défis correspondants
     */
    public List<Challenge> findByLocationAndLevel(Progression.Location location, Integer level) {
        return em.createNamedQuery("Challenge.findByLocationAndLevel", Challenge.class)
                .setParameter("location", location)
                .setParameter("level", level)
                .getResultList();
    }

    /**
     * Active ou désactive un défi.
     * @param challengeId L'ID du défi
     * @param active Le nouvel état
     */
    public void setActive(Long challengeId, Boolean active) {
        Optional<Challenge> challenge = findById(challengeId);
        challenge.ifPresent(c -> {
            c.setActive(active);
            update(c);
        });
    }
}
