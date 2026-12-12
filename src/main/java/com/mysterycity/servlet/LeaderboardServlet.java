package com.mysterycity.servlet;

import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.LeaderboardDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.dto.LeaderboardEntry;
import com.mysterycity.entity.User;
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
 * LeaderboardServlet — Classement des joueurs (BF14, SC13).
 * ============================================================================
 * REMARQUE : dans la répartition officielle (cahier §14.1), cette servlet est
 * attribuée au Membre 1. Elle est FOURNIE ICI par le Membre 2 pour rendre le
 * projet démontrable de bout en bout (la LeaderboardDAO est déjà complète).
 *
 * URL : GET /leaderboard
 *
 * Affiche le classement mondial des joueurs, trié par XP décroissants (§13).
 * SC13 : « Le joueur ouvre /leaderboard. Liste triée par XP décroissants ;
 *         sa propre ligne est mise en évidence. »
 *
 * Paramètres optionnels :
 *   ?limit=N — nombre de joueurs à afficher (défaut 20, max 100)
 * ============================================================================
 */
@WebServlet(name = "LeaderboardServlet", urlPatterns = "/leaderboard")
public class LeaderboardServlet extends HttpServlet {

    /** Limite par défaut (top 20 — pour rester lisible). */
    private static final int DEFAULT_LIMIT = 20;
    private static final int MAX_LIMIT = 100;

    @Inject private LeaderboardDAO leaderboardDAO;
    @Inject private ChallengeDAO challengeDAO;
    @Inject private UserDAO userDAO;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        User user = ServletHelper.refreshLoggedUser(request, userDAO);
        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/login?error=auth_required");
            return;
        }

        // (1) Lit le paramètre limit (validé, borné)
        int limit = ServletHelper.getParamAsInt(request, "limit", DEFAULT_LIMIT);
        if (limit < 1)         limit = DEFAULT_LIMIT;
        if (limit > MAX_LIMIT) limit = MAX_LIMIT;

        // (2) Charge le classement (LeaderboardDAO.findTop — §13)
        List<LeaderboardEntry> entries = leaderboardDAO.findTop(limit);

        // (3) Calcule le rang du joueur connecté (pour le mettre en évidence — SC13)
        //     Comme le classement est global, on cherche la position du joueur.
        int myRank = 0;
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).getUserId() != null
                    && entries.get(i).getUserId().equals(user.getId())) {
                myRank = i + 1;
                break;
            }
        }
        // Si le joueur n'est pas dans le top N, on affiche quand même sa ligne en bas.
        boolean iAmInTop = myRank > 0;

        int totalChallenges = Math.max(1, challengeDAO.findAllActive().size());

        // (4) Transmet les attributs à la JSP
        request.setAttribute("user", user);
        request.setAttribute("entries", entries);
        request.setAttribute("myRank", myRank);
        request.setAttribute("iAmInTop", iAmInTop);
        request.setAttribute("totalChallenges", totalChallenges);
        request.setAttribute("pageTitle", "Classement");

        request.getRequestDispatcher("/WEB-INF/views/leaderboard/leaderboard.jsp")
               .forward(request, response);
    }
}
