package com.mysterycity.service;

import com.mysterycity.dao.FeedbackDAO;
import com.mysterycity.entity.Feedback;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;

/**
 * FeedbackService — Service pour gérer les feedbacks visiteurs
 */
@ApplicationScoped
public class FeedbackService {

    @Inject
    private FeedbackDAO feedbackDAO;

    /**
     * Enregistre un feedback de visiteur
     */
    @Transactional
    public Feedback submitFeedback(Feedback feedback) {
        return feedbackDAO.create(feedback);
    }

    /**
     * Renvoie tous les feedbacks (pour l'admin)
     */
    public List<Feedback> getAllFeedbacks() {
        return feedbackDAO.findAll();
    }

    /**
     * Renvoie tous les feedbacks (alias pour compatibilité)
     */
    public List<Feedback> findAll() {
        return feedbackDAO.findAll();
    }

    /**
     * Compte le nombre de feedbacks
     */
    public long countFeedbacks() {
        return feedbackDAO.count();
    }

    /**
     * Compte le nombre de feedbacks (alias pour compatibilité)
     */
    public long countAll() {
        return feedbackDAO.count();
    }

    /**
     * Trouve un feedback par ID
     */
    public Feedback findById(Long id) {
        return feedbackDAO.getById(id);
    }

    /**
     * Supprime un feedback
     */
    @Transactional
    public void delete(Long id) {
        feedbackDAO.delete(id);
    }

    /**
     * Calcule la note moyenne des feedbacks
     */
    public Double getAverageRating() {
        return feedbackDAO.getAverageRating();
    }
}
