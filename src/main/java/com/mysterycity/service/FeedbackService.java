package com.mysterycity.service;

import com.mysterycity.dao.FeedbackDAO;
import com.mysterycity.entity.Feedback;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;

@ApplicationScoped
public class FeedbackService {

    @Inject
    private FeedbackDAO feedbackDAO;

    // Soumet un feedback
    @Transactional
    public Feedback submitFeedback(Feedback feedback) {
        return feedbackDAO.create(feedback);
    }

    // Recherche tout
    public List<Feedback> findAll() {
        return feedbackDAO.findAll();
    }

    // Compte
    public long count() {
        return feedbackDAO.count();
    }

    // Recherche par ID
    public Feedback findById(Long id) {
        return feedbackDAO.getById(id);
    }

    // Supprime
    @Transactional
    public void delete(Long id) {
        feedbackDAO.delete(id);
    }

    // Note moyenne
    public Double getAverageRating() {
        return feedbackDAO.getAverageRating();
    }
}
