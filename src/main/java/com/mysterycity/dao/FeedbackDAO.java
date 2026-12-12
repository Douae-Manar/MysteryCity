package com.mysterycity.dao;

import com.mysterycity.model.Feedback;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

/**
 * FeedbackDAO — Accès aux feedbacks visiteurs
 */
@ApplicationScoped
public class FeedbackDAO extends AbstractDAO {

    /**
     * Renvoie tous les feedbacks, triés par date décroissante
     */
    public List<Feedback> findAll() {
        return em.createQuery(
                "SELECT f FROM Feedback f ORDER BY f.createdAt DESC",
                Feedback.class)
                .getResultList();
    }

    /**
     * Renvoie un feedback par son ID (version Optional - legacy)
     */
    public Optional<Feedback> findById(Long id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(em.find(Feedback.class, id));
    }

    /**
     * Renvoie un feedback par son ID (version directe pour service REST)
     */
    public Feedback getById(Long id) {
        if (id == null) return null;
        return em.find(Feedback.class, id);
    }

    /**
     * Crée un nouveau feedback
     */
    public Feedback create(Feedback feedback) {
        em.persist(feedback);
        em.flush();
        return feedback;
    }

    /**
     * Supprime un feedback
     */
    public void delete(Long id) {
        Feedback feedback = getById(id);
        if (feedback != null) {
            em.remove(feedback);
        }
    }

    /**
     * Compte le nombre de feedbacks
     */
    public long count() {
        return em.createQuery("SELECT COUNT(f) FROM Feedback f", Long.class)
                .getSingleResult();
    }

    /**
     * Calcule la note moyenne des feedbacks
     */
    public Double getAverageRating() {
        Double avg = em.createQuery(
                "SELECT AVG(f.rating) FROM Feedback f WHERE f.rating IS NOT NULL",
                Double.class)
                .getSingleResult();
        return avg != null ? avg : 0.0;
    }
}
