package com.mysterycity.dao;

import com.mysterycity.entity.Feedback;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour l'entité Feedback.
 * Gère les opérations de persistance pour les feedbacks des utilisateurs.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class FeedbackDAO extends GenericDAO<Feedback> {

    public FeedbackDAO() {
        super(Feedback.class);
    }

    /**
     * Trouve un feedback par son ID.
     * @param id L'ID du feedback
     * @return Optional contenant le feedback si trouvé
     */
    public Optional<Feedback> findById(Long id) {
        return Optional.ofNullable(em.find(Feedback.class, id));
    }

    /**
     * Trouve tous les feedbacks d'un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @return Liste des feedbacks de l'utilisateur
     */
    public List<Feedback> findByUser(Long userId) {
        return em.createNamedQuery("Feedback.findByUser", Feedback.class)
                .setParameter("userId", userId)
                .getResultList();
    }

    /**
     * Trouve tous les feedbacks d'un type spécifique.
     * @param feedbackType Le type de feedback
     * @return Liste des feedbacks de ce type
     */
    public List<Feedback> findByType(Feedback.FeedbackType feedbackType) {
        return em.createNamedQuery("Feedback.findByType", Feedback.class)
                .setParameter("feedbackType", feedbackType)
                .getResultList();
    }

    /**
     * Vérifie si un utilisateur a déjà donné un avis sur une partie — BK-18.
     * @param userId L'ID de l'utilisateur
     * @param sessionId L'ID de la session de jeu
     * @return true si un feedback existe déjà
     */
    public boolean existsByUserAndSession(Long userId, Long sessionId) {
        Long count = em.createQuery(
                "SELECT COUNT(f) FROM Feedback f WHERE f.user.id = :userId AND f.sessionId = :sessionId",
                Long.class)
                .setParameter("userId", userId)
                .setParameter("sessionId", sessionId)
                .getSingleResult();
        return count != null && count > 0;
    }

    /**
     * Trouve les feedbacks liés à une session de jeu.
     * @param sessionId L'ID de la session
     * @return Liste des feedbacks de la partie
     */
    public List<Feedback> findBySession(Long sessionId) {
        return em.createQuery(
                "SELECT f FROM Feedback f WHERE f.sessionId = :sessionId ORDER BY f.createdAt DESC",
                Feedback.class)
                .setParameter("sessionId", sessionId)
                .getResultList();
    }

    /**
     * Calcule la note moyenne pour un mode de jeu.
     * @param gameMode Le mode de jeu
     * @return La note moyenne
     */
    public double getAverageRating(Feedback.GameMode gameMode) {
        Double avg = em.createQuery(
                "SELECT AVG(f.rating) FROM Feedback f WHERE f.gameMode = :gameMode", Double.class)
                .setParameter("gameMode", gameMode)
                .getSingleResult();
        return avg != null ? avg : 0.0;
    }
}
