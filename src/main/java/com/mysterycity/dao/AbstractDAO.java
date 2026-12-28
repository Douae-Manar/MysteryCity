package com.mysterycity.dao;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

public abstract class AbstractDAO {

    @PersistenceContext(unitName = "mysterycityPU")
    protected EntityManager em;

    // Em
    protected EntityManager em() {
        return em;
    }
}
