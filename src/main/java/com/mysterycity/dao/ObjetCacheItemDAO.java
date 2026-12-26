package com.mysterycity.dao;

import com.mysterycity.entity.ObjetCacheItem;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

/**
 * ObjetCacheItemDAO — catalogue des objets cachés du Laboratoire.
 * Lecture pour le jeu (toutes les lignes), CRUD pour l'admin.
 */
@ApplicationScoped
public class ObjetCacheItemDAO extends GenericDAO<ObjetCacheItem> {

    public ObjetCacheItemDAO() {
        super(ObjetCacheItem.class);
    }

    /** Tout le catalogue (ordre d'insertion). */
    public List<ObjetCacheItem> findAll() {
        return em.createQuery("SELECT o FROM ObjetCacheItem o ORDER BY o.id", ObjetCacheItem.class)
                .getResultList();
    }

    public void delete(Long id) {
        findById(id).ifPresent(em::remove);
    }
}
