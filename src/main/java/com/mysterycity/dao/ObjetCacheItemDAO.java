package com.mysterycity.dao;

import com.mysterycity.entity.ObjetCacheItem;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class ObjetCacheItemDAO extends GenericDAO<ObjetCacheItem> {

    public ObjetCacheItemDAO() {
        super(ObjetCacheItem.class);
    }

    // Tous les objets
    public List<ObjetCacheItem> findAll() {
        return em.createQuery("SELECT o FROM ObjetCacheItem o ORDER BY o.id", ObjetCacheItem.class)
                .getResultList();
    }

    // Supprime objet
    public void delete(Long id) {
        findById(id).ifPresent(em::remove);
    }
}
