package com.mysterycity.servlet;

import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.Challenge;
import com.mysterycity.entity.Progression;
import com.mysterycity.entity.User;
import com.mysterycity.service.ProgressionService;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * ============================================================================
 * HomeServlet — Tableau de bord du joueur (BF04).
 * ============================================================================
 * REMARQUE : dans la répartition officielle (cahier §14.1), cette servlet est
 * attribuée au Membre 1. Elle est FOURNIE ICI par le Membre 2 pour rendre le
 * projet démontrable de bout en bout.
 *
 * URL : GET /home
 *
 * Affiche :
 *   - Le profil résumé du joueur (pseudo, niveau, XP total, étapes terminées)
 *   - La carte de la ville avec l'état de chaque défi (LOCKED / AVAILABLE / COMPLETED)
 *   - Un message d'accueil + raccourcis vers les défis disponibles
 *
 * Données chargées :
 *   - user (depuis la session, déjà déposé par AuthFilter)
 *   - progressions du joueur (ProgressionService.getProgressions)
 *   - tous les défis actifs (ChallengeDAO.findAllActive)
 * ============================================================================
 */
@WebServlet(name = "HomeServlet", urlPatterns = "/home")
public class HomeServlet extends HttpServlet {

    @Inject private ChallengeDAO challengeDAO;
    @Inject private UserDAO userDAO;
    @Inject private ProgressionService progressionService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        User user = ServletHelper.refreshLoggedUser(request, userDAO);
        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=auth_required");
            return;
        }

        // (1) Charge tous les défis actifs (RG04 : seuls les défis actifs sont visibles)
        List<Challenge> challenges = challengeDAO.findAllActive();

        // (2) Charge l'état de progression du joueur pour chaque défi
        List<Progression> progressions = progressionService.getProgressions(user);

        // (3) Compte les étapes terminées (pour l'en-tête du dashboard)
        int completed = progressionService.countCompletedStages(user);

        // (4) Identifie le prochain défi disponible (pour le bouton "Continuer
        //     l'aventure"). On réutilise la liste déjà chargée : aucun appel DAO
        //     supplémentaire, donc pas de N+1 et aucune écriture possible.
        Challenge nextAvailable = progressions.stream()
                .filter(p -> "AVAILABLE".equals(p.getStatus().name()))
                .map(Progression::getChallenge)
                .findFirst()
                .orElse(null);

        // (5) Transmet les attributs à la JSP
        request.setAttribute("user", user);
        request.setAttribute("challenges", challenges);
        request.setAttribute("progressions", progressions);
        request.setAttribute("completedCount", completed);
        request.setAttribute("totalChallenges", challenges.size());
        request.setAttribute("nextAvailable", nextAvailable);
        request.setAttribute("pageTitle", "Tableau de bord");

        // (6) Message d'accueil après inscription
        String info = ServletHelper.getParam(request, "info");
        if (info != null) {
            request.setAttribute("infoMessage",
                    "welcome".equals(info) ? "Bienvenue dans Mystery City ! Votre aventure commence." : null);
        }

        request.getRequestDispatcher("/WEB-INF/views/home/home.jsp")
               .forward(request, response);
    }
}
