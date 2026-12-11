package com.mysterycity.dao;

import com.mysterycity.entity.Progression;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.NoResultException;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour l'entité Progression.
 * Gère les opérations de persistance pour la progression des utilisateurs.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class ProgressionDAO extends GenericDAO<Progression> {

    public ProgressionDAO() {
        super(Progression.class);
    }

    /**
     * Trouve la progression d'un utilisateur pour un lieu spécifique.
     * @param userId L'ID de l'utilisateur
     * @param location Le lieu
     * @return Optional contenant la progression si trouvée
     */
    public Optional<Progression> findByUserAndLocation(Long userId, Progression.Location location) {
        try {
            Progression progression = em.createNamedQuery("Progression.findByUserAndLocation", Progression.class)
                    .setParameter("userId", userId)
                    .setParameter("location", location)
                    .getSingleResult();
            return Optional.of(progression);
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    /**
     * Trouve toutes les progressions d'un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @return Liste des progressions de l'utilisateur
     */
    public List<Progression> findByUser(Long userId) {
        return em.createNamedQuery("Progression.findByUser", Progression.class)
                .setParameter("userId", userId)
                .getResultList();
    }

    /**
     * Trouve toutes les progressions pour un lieu spécifique.
     * @param location Le lieu
     * @return Liste des progressions pour ce lieu
     */
    public List<Progression> findByLocation(Progression.Location location) {
        return em.createNamedQuery("Progression.findByLocation", Progression.class)
                .setParameter("location", location)
                .getResultList();
    }

    /**
     * Crée ou met à jour la progression d'un utilisateur pour un lieu.
     * @param progression La progression à créer ou mettre à jour
     * @return La progression sauvegardée
     */
    public Progression saveOrUpdate(Progression progression) {
        Optional<Progression> existing = findByUserAndLocation(
                progression.getUser().getId(),
                progression.getLocation()
        );
        if (existing.isPresent()) {
            progression.setId(existing.get().getId());
            return update(progression);
        }
        return create(progression);
    }
}
