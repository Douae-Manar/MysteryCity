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
import java.util.List;

/**
 * ============================================================================
 * ResultServlet — Affiche le résultat d'une tentative (BF12).
 * ============================================================================
 * URL : GET /result?id=<idAttempt>
 *
 * Rôle : après chaque partie (quiz, logique, memory), le joueur est redirigé
 * ici avec l'ID de la tentative créée. La Servlet charge cette tentative et
 * affiche :
 *   - le score sur 100
 *   - les XP gagnés
 *   - la réussite ou l'échec
 *   - des boutons : Rejouer, Étape suivante, Tableau de bord
 *
 * Sécurité :
 *   - La tentative doit appartenir au joueur connecté (sinon 403 — un joueur
 *     ne peut pas voir le résultat d'un autre joueur).
 * ============================================================================
 */
@WebServlet(name = "ResultServlet", urlPatterns = "/result")
public class ResultServlet extends HttpServlet {

    @Inject private AttemptDAO attemptDAO;
    @Inject private ChallengeDAO challengeDAO;
    @Inject private UserDAO userDAO;
    @Inject private ProgressionService progressionService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        User user = ServletHelper.refreshLoggedUser(request, userDAO);
        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        Long attemptId = ServletHelper.getParamAsLong(request, "id");
        if (attemptId == null) {
            response.sendRedirect(request.getContextPath() + "/challenges");
            return;
        }

        // (1) Charge la tentative (avec user et challenge en jointure)
        Attempt attempt = attemptDAO.findById(attemptId).orElse(null);
        if (attempt == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Tentative introuvable");
            return;
        }

        // (2) Sécurité : la tentative doit appartenir au joueur connecté
        if (attempt.getUser() == null || !attempt.getUser().getId().equals(user.getId())) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN,
                    "Cette tentative ne vous appartient pas");
            return;
        }

        Challenge challenge = attempt.getChallenge();
        if (challenge == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Défi associé introuvable");
            return;
        }

        // (3) Charge l'état de progression du joueur sur ce défi SANS écriture
        //     (lecture seule : getOrCreate() créerait une ligne même sur un GET).
        Progression progression = progressionService.getProgressionView(user, challenge);

        // (4) Cherche le défi suivant (pour afficher le bouton "Étape suivante"
        //     si l'étape actuelle est réussie et qu'il y a une suite).
        Challenge nextChallenge = null;
        if (progression != null && progression.isCompleted()) {
            nextChallenge = challengeDAO.findByOrderIndex(challenge.getOrderIndex() + 1)
                                        .orElse(null);
        }

        // (5) Place les données dans la requête
        request.setAttribute("attempt", attempt);
        request.setAttribute("challenge", challenge);
        request.setAttribute("progression", progression);
        request.setAttribute("nextChallenge", nextChallenge);
        request.setAttribute("user", user);

        // (6) Forward vers la vue résultat
        request.getRequestDispatcher("/WEB-INF/views/results/result.jsp")
               .forward(request, response);
    }
}
