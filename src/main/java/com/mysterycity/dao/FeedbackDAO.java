package com.mysterycity.dao;

import com.mysterycity.entity.Feedback;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class FeedbackDAO extends GenericDAO<Feedback> {

    public FeedbackDAO() {
        super(Feedback.class);
    }

    // Tous les feedbacks
    public List<Feedback> findAll() {
        return em.createQuery(
                "SELECT f FROM Feedback f ORDER BY f.createdAt DESC",
                Feedback.class)
                .setMaxResults(500)
                .getResultList();
    }

    // Feedback par ID
    public Feedback getById(Long id) {
        if (id == null) return null;
        return em.find(Feedback.class, id);
    }

    // Supprime
    public void delete(Long id) {
        Feedback feedback = getById(id);
        if (feedback != null) {
            em.remove(feedback);
        }
    }

    // Note moyenne
    public Double getAverageRating() {
        Double avg = em.createQuery(
                "SELECT AVG(f.rating) FROM Feedback f WHERE f.rating IS NOT NULL",
                Double.class)
                .getSingleResult();
        return avg != null ? avg : 0.0;
    }

    // Note moyenne par mode
    public Double getAverageRatingByGameMode(Feedback.GameMode mode) {
        Double avg = em.createQuery(
                "SELECT AVG(f.rating) FROM Feedback f WHERE f.rating IS NOT NULL AND f.gameMode = :m",
                Double.class)
                .setParameter("m", mode)
                .getSingleResult();
        return avg != null ? avg : 0.0;
    }

    // Feedback existe
    public boolean existsByUserAndSession(Long userId, Long sessionId) {
        Long count = em.createQuery(
                "SELECT COUNT(f) FROM Feedback f WHERE f.user.id = :uid AND f.sessionId = :sid",
                Long.class)
                .setParameter("uid", userId)
                .setParameter("sid", sessionId)
                .getSingleResult();
        return count != null && count > 0;
    }

    // Feedbacks du joueur
    public List<Feedback> findByUser(Long userId) {
        return em.createQuery(
                "SELECT f FROM Feedback f WHERE f.user.id = :uid ORDER BY f.createdAt DESC",
                Feedback.class)
                .setParameter("uid", userId)
                .getResultList();
    }

    // Feedbacks de la partie
    public List<Feedback> findBySession(Long sessionId) {
        return em.createQuery(
                "SELECT f FROM Feedback f WHERE f.sessionId = :sid ORDER BY f.createdAt DESC",
                Feedback.class)
                .setParameter("sid", sessionId)
                .getResultList();
    }

}
