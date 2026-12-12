package com.mysterycity.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * ============================================================================
 * AbstractDAO — Classe de base de tous les DAO du projet.
 * ============================================================================
 * Bonne pratique (cours Partie 5 — CDI + Partie 6 — JAX-RS) :
 *   - On factorise l'accès à l'EntityManager (injection via @PersistenceContext).
 *   - Les DAO concrets héritent de cette classe et ne réécrivent que leurs
 *     méthodes spécifiques.
 *
 * @PersistenceContext : le conteneur (WildFly) injecte un EntityManager géré.
 *   - Type TRANSACTION : lié à la transaction JTA courante.
 *   - Pas besoin de fermer l'EntityManager manuellement : le conteneur s'en charge.
 * ============================================================================
 */
public abstract class AbstractDAO {

    /**
     * EntityManager injecté par le conteneur via JTA (voir persistence.xml).
     * Le nom de l'unité de persistance "mysterycityPU" est défini dans
     * src/main/resources/META-INF/persistence.xml.
     */
    @PersistenceContext(unitName = "mysterycityPU")
    protected EntityManager em;

    /**
     * Accès à l'EntityManager pour les sous-classes (rarement nécessaire car
     * protected em suffit, mais utile pour des requêtes dynamiques).
     */
    protected EntityManager em() {
        return em;
    }
}
