package com.mysterycity.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaQuery;
import java.util.List;
import java.util.Optional;

/**
 * DAO générique implémentant les opérations CRUD de base pour toutes les entités.
 * Utilise l'injection de l'EntityManager via @PersistenceContext (EJB/JPA pattern).
 * @param <T> Le type de l'entité
 */
public abstract class GenericDAO<T> {

    @PersistenceContext
    protected EntityManager em;

    private final Class<T> entityClass;

    /**
     * Constructeur avec la classe de l'entité.
     * @param entityClass La classe de l'entité
     */
    public GenericDAO(Class<T> entityClass) {
        this.entityClass = entityClass;
    }

    /**
     * Crée une nouvelle entité dans la base de données.
     * @param entity L'entité à créer
     * @return L'entité créée avec son ID généré
     */
    public T create(T entity) {
        em.persist(entity);
        em.flush();
        return entity;
    }

    /**
     * Met à jour une entité existante.
     * @param entity L'entité à mettre à jour
     * @return L'entité mise à jour
     */
    public T update(T entity) {
        return em.merge(entity);
    }

    /**
     * Supprime une entité de la base de données.
     * @param entity L'entité à supprimer
     */
    public void delete(T entity) {
        em.remove(em.contains(entity) ? entity : em.merge(entity));
    }

    /**
     * Supprime une entité par son ID.
     * @param id L'ID de l'entité à supprimer
     */
    public void deleteById(Long id) {
        T entity = findById(id).orElse(null);
        if (entity != null) {
            delete(entity);
        }
    }

    /**
     * Trouve une entité par son ID.
     * @param id L'ID de l'entité
     * @return Optional contenant l'entité si trouvée
     */
    public Optional<T> findById(Long id) {
        return Optional.ofNullable(em.find(entityClass, id));
    }

    /**
     * Retourne toutes les entités de ce type.
     * @return Liste de toutes les entités
     */
    public List<T> findAll() {
        CriteriaQuery<T> cq = em.getCriteriaBuilder().createQuery(entityClass);
        cq.select(cq.from(entityClass));
        return em.createQuery(cq).getResultList();
    }

    /**
     * Compte le nombre total d'entités de ce type.
     * @return Le nombre d'entités
     */
    public long count() {
        CriteriaQuery<Long> cq = em.getCriteriaBuilder().createQuery(Long.class);
        cq.select(em.getCriteriaBuilder().count(cq.from(entityClass)));
        return em.createQuery(cq).getSingleResult();
    }

}
