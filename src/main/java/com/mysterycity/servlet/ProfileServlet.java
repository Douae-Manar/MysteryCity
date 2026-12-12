package com.mysterycity.servlet;

import com.mysterycity.dao.AttemptDAO;
import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.Attempt;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ============================================================================
 * ProfileServlet — Profil joueur et historique des tentatives (BF04, BF13).
 * ============================================================================
 * REMARQUE : dans la répartition officielle (cahier §14.1), cette servlet est
 * attribuée au Membre 1. Elle est FOURNIE ICI par le Membre 2 pour rendre le
 * projet démontrable de bout en bout.
 *
 * URL : GET /profile
 *
 * Affiche :
 *   - Les informations du joueur (pseudo, email, niveau, XP total)
 *   - L'historique des tentatives (AttemptDAO.findByUser — BF13)
 *   - L'état de progression sur chaque défi (LOCKED / AVAILABLE / COMPLETED)
 *   - Des statistiques : nb de tentatives, nb de réussites, meilleur score
 *
 * Données chargées :
 *   - user (session)
 *   - attempts (historique — AttemptDAO.findByUser, limit 50)
 *   - progressions par défi (ProgressionService.getProgressions)
 * ============================================================================
 */
@WebServlet(name = "ProfileServlet", urlPatterns = "/profile")
public class ProfileServlet extends HttpServlet {

    @Inject private AttemptDAO attemptDAO;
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

        // (1) Historique des tentatives du joueur (50 max — BF13)
        List<Attempt> attempts = attemptDAO.findByUser(user.getId());

        // (2) Tous les défis actifs
        List<Challenge> challenges = challengeDAO.findAllActive();

        // (3) Progression du joueur sur chaque défi
        List<Progression> progressions = progressionService.getProgressions(user);

        // (4) Statistiques dérivées (calculées côté serveur, jamais trustées du client)
        long totalAttempts   = attempts.size();
        long successCount    = attempts.stream().filter(a -> Boolean.TRUE.equals(a.getPassed())).count();
        int  completedStages = progressionService.countCompletedStages(user);
        int  bestScoreOverall = attempts.stream().mapToInt(Attempt::getScore).max().orElse(0);

        // (5) Map id_challenge -> Progression pour la JSP (accès direct O(1))
        Map<Long, Progression> progressionByChallenge = new HashMap<>();
        for (Progression p : progressions) {
            progressionByChallenge.put(p.getChallenge().getId(), p);
        }

        // (6) Transmet les attributs à la JSP
        request.setAttribute("user", user);
        request.setAttribute("attempts", attempts);
        request.setAttribute("challenges", challenges);
        request.setAttribute("progressionByChallenge", progressionByChallenge);
        request.setAttribute("totalAttempts", totalAttempts);
        request.setAttribute("successCount", successCount);
        request.setAttribute("completedStages", completedStages);
        request.setAttribute("bestScoreOverall", bestScoreOverall);
        request.setAttribute("pageTitle", "Mon profil");

        request.getRequestDispatcher("/WEB-INF/views/profile/profile.jsp")
               .forward(request, response);
    }
}
