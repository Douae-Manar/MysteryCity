package com.mysterycity.dao;

import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Optional;

public abstract class GenericDAO<T> extends AbstractDAO {

    private final Class<T> entityClass;

    public GenericDAO(Class<T> entityClass) {
        this.entityClass = entityClass;
    }

    // Create
    @Transactional
    public T create(T entity) {
        em.persist(entity);
        em.flush();
        return entity;
    }

    // Update
    @Transactional
    public T update(T entity) {
        return em.merge(entity);
    }

    // Supprime
    @Transactional
    public void delete(T entity) {
        em.remove(em.contains(entity) ? entity : em.merge(entity));
    }

    // Supprime par ID
    public void deleteById(Long id) {
        T entity = findById(id).orElse(null);
        if (entity != null) {
            delete(entity);
        }
    }

    // Recherche par ID
    public Optional<T> findById(Long id) {
        return Optional.ofNullable(em.find(entityClass, id));
    }

    // Recherche tout
    public List<T> findAll() {
        CriteriaQuery<T> cq = em.getCriteriaBuilder().createQuery(entityClass);
        cq.select(cq.from(entityClass));
        return em.createQuery(cq).getResultList();
    }

    // Compte
    public long count() {
        CriteriaQuery<Long> cq = em.getCriteriaBuilder().createQuery(Long.class);
        cq.select(em.getCriteriaBuilder().count(cq.from(entityClass)));
        return em.createQuery(cq).getSingleResult();
    }

}
