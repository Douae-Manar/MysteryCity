package com.mysterycity.dao;

import com.mysterycity.entity.Feedback;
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

    // Méthodes pour compatibilité avec model/
    public boolean existsByUserAndSession(Long userId, Long sessionId) {
        Long count = em.createQuery(
                "SELECT COUNT(f) FROM Feedback f WHERE f.user.id = :uid AND f.sessionId = :sid",
                Long.class)
                .setParameter("uid", userId)
                .setParameter("sid", sessionId)
                .getSingleResult();
        return count != null && count > 0;
    }

    public List<Feedback> findByUser(Long userId) {
        return em.createQuery(
                "SELECT f FROM Feedback f WHERE f.user.id = :uid ORDER BY f.createdAt DESC",
                Feedback.class)
                .setParameter("uid", userId)
                .getResultList();
    }

    public List<Feedback> findBySession(Long sessionId) {
        return em.createQuery(
                "SELECT f FROM Feedback f WHERE f.sessionId = :sid ORDER BY f.createdAt DESC",
                Feedback.class)
                .setParameter("sid", sessionId)
                .getResultList();
    }

    public void deleteById(Long id) {
        delete(id);
    }
}
