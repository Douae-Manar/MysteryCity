package com.mysterycity.servlet;

import com.mysterycity.service.FeedbackService;
import com.mysterycity.enums.FeedbackCategory;
import com.mysterycity.entity.Feedback;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * FeedbackServlet — Gère le feedback des visiteurs (mode visiteur)
 * URLs : GET /feedback (affiche formulaire), POST /feedback (soumet feedback)
 */
@WebServlet(name = "FeedbackServlet", urlPatterns = "/feedback")
public class FeedbackServlet extends HttpServlet {

    @Inject
    private FeedbackService feedbackService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setAttribute("pageTitle", "Feedback");
        request.getRequestDispatcher("/WEB-INF/views/feedback/feedback.jsp")
                .forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String visitorName = tronquer(ServletHelper.getParam(request, "visitorName"), 100);
        String visitorEmail = tronquer(ServletHelper.getParam(request, "visitorEmail"), 100);
        String categoryStr = ServletHelper.getParam(request, "category");
        String ratingStr = ServletHelper.getParam(request, "rating");
        String message = tronquer(ServletHelper.getParam(request, "message"), 2000);

        // Validation
        if (categoryStr == null || categoryStr.isEmpty()) {
            request.setAttribute("errorMessage", "La catégorie est obligatoire");
            request.setAttribute("pageTitle", "Feedback");
            request.getRequestDispatcher("/WEB-INF/views/feedback/feedback.jsp")
                    .forward(request, response);
            return;
        }

        if (message == null || message.trim().isEmpty()) {
            request.setAttribute("errorMessage", "Le message est obligatoire");
            request.setAttribute("pageTitle", "Feedback");
            request.getRequestDispatcher("/WEB-INF/views/feedback/feedback.jsp")
                    .forward(request, response);
            return;
        }

        // Créer le feedback visiteur (pas de compte requis)
        Feedback feedback = new Feedback();
        Feedback.FeedbackType type;
        try {
            type = switch (FeedbackCategory.valueOf(categoryStr)) {
                case BUG -> Feedback.FeedbackType.BUG_REPORT;
                case SUGGESTION -> Feedback.FeedbackType.SUGGESTION;
                case GENERAL -> Feedback.FeedbackType.GENERAL;
            };
        } catch (IllegalArgumentException e) {
            request.setAttribute("errorMessage", "Catégorie invalide");
            request.setAttribute("pageTitle", "Feedback");
            request.getRequestDispatcher("/WEB-INF/views/feedback/feedback.jsp")
                    .forward(request, response);
            return;
        }
        feedback.setFeedbackType(type);

        if (ratingStr != null && !ratingStr.isEmpty()) {
            try {
                int rating = Integer.parseInt(ratingStr);
                if (rating < 1 || rating > 5) {
                    request.setAttribute("errorMessage", "La note doit être entre 1 et 5");
                    request.setAttribute("pageTitle", "Feedback");
                    request.getRequestDispatcher("/WEB-INF/views/feedback/feedback.jsp")
                            .forward(request, response);
                    return;
                }
                feedback.setRating(rating);
            } catch (NumberFormatException e) {
                // Ignorer si note invalide
            }
        }

        // L'entité ne stocke ni nom ni email visiteur : on les préfixe au message
        String prefix = "";
        if (visitorName != null && !visitorName.isBlank()) {
            prefix += "[Visiteur : " + visitorName.trim();
            if (visitorEmail != null && !visitorEmail.isBlank()) {
                prefix += " <" + visitorEmail.trim() + ">";
            }
            prefix += "]\n";
        }
        feedback.setMessage(prefix + message);

        feedbackService.submitFeedback(feedback);

        // Message de succès
        request.setAttribute("successMessage", "Merci pour votre feedback !");
        request.setAttribute("pageTitle", "Feedback");
        request.getRequestDispatcher("/WEB-INF/views/feedback/feedback.jsp")
                .forward(request, response);
    }

    /** Plafonne une saisie libre (anti spam / débordement de colonne). */
    private static String tronquer(String s, int max) {
        return s != null && s.length() > max ? s.substring(0, max) : s;
    }
}
