package com.mysterycity.servlet;

import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.Attempt;
import com.mysterycity.entity.Challenge;
import com.mysterycity.entity.User;
import com.mysterycity.service.ArenaService;
import com.mysterycity.service.ProgressionService;
import com.mysterycity.util.GameResult;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.PrintWriter;

/**
 * ============================================================================
 * ArenaServlet — Contrôleur de L'Arène chronométrée (réflexes 30 s).
 * ============================================================================
 * URLs :
 *   GET  /arena?id=X — affiche le colisée et initialise le défi d'arène.
 *   POST /arena?id=X — reçoit les cibles touchées (shields, crystals, traps,
 *                      time), calcule le score autoritaire côté serveur,
 *                      persiste la tentative + XP, rafraîchit la session
 *                      et renvoie un JSON { id, score, success, message }.
 *
 * Architecture MVC stricte Jakarta EE 10 (Servlets + CDI + JPA).
 * ============================================================================
 */
@WebServlet(name = "ArenaServlet", urlPatterns = "/arena")
public class ArenaServlet extends HttpServlet {

    @Inject private ChallengeDAO challengeDAO;
    @Inject private UserDAO userDAO;
    @Inject private ArenaService arenaService;
    @Inject private ProgressionService progressionService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        User user = ServletHelper.refreshLoggedUser(request, userDAO);
        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        Long challengeId = ServletHelper.getParamAsLong(request, "id");
        if (challengeId == null) {
            response.sendRedirect(request.getContextPath() + "/challenges");
            return;
        }

        Challenge challenge = challengeDAO.findById(challengeId).orElse(null);
        if (challenge == null || !challenge.isActive()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Défi introuvable");
            return;
        }
        if (challenge.getType() != Challenge.ChallengeType.ESCAPE_ROOM && challenge.getType() != Challenge.ChallengeType.TRAITOR) {
            response.sendRedirect(request.getContextPath()
                    + ServletHelper.routeForType(challenge.getType()) + "?id=" + challengeId);
            return;
        }

        if (!progressionService.canStart(challengeId, user)) {
            response.sendRedirect(request.getContextPath()
                    + "/challenges?error=locked&cid=" + challengeId);
            return;
        }

        request.setAttribute("challenge", challenge);
        request.setAttribute("user", user);
        request.setAttribute("pageTitle", challenge.getTitle());

        request.getRequestDispatcher("/WEB-INF/views/games/arena.jsp")
               .forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        PrintWriter out = response.getWriter();

        User user = ServletHelper.getLoggedUser(request);
        if (user == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            out.print("{\"error\":\"unauthorized\"}");
            return;
        }

        Long challengeId = ServletHelper.getParamAsLong(request, "id");
        if (challengeId == null) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            out.print("{\"error\":\"missing_id\"}");
            return;
        }

        Challenge challenge = challengeDAO.findById(challengeId).orElse(null);
        if (challenge == null || !challenge.isActive()) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            out.print("{\"error\":\"not_found\"}");
            return;
        }

        if (!progressionService.canStart(challengeId, user)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            out.print("{\"error\":\"locked\"}");
            return;
        }

        try {
            int shieldsHit  = ServletHelper.getParamAsInt(request, "shields", 0);
            int crystalsHit = ServletHelper.getParamAsInt(request, "crystals", 0);
            int trapsHit    = ServletHelper.getParamAsInt(request, "traps", 0);
            long timeSec    = ServletHelper.getParamAsInt(request, "time", ArenaService.OFFICIAL_DURATION);

            GameResult result = arenaService.evaluate(shieldsHit, crystalsHit, trapsHit, timeSec);

            Attempt attempt = progressionService.recordAttemptSimple(
                    user, challenge, result.getScore(), result.isSuccess());

            ServletHelper.refreshLoggedUser(request, userDAO);

            out.print("{\"id\":" + attempt.getId()
                    + ",\"score\":" + result.getScore()
                    + ",\"success\":" + result.isSuccess()
                    + ",\"xpEarned\":" + attempt.getXpEarned()
                    + ",\"message\":\"" + ServletHelper.escapeJson(result.getMessage()) + "\"}");
        } catch (Exception e) {
            getServletContext().log("Erreur ArenaServlet.doPost", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"error\":\"server_error\",\"message\":\"Impossible d'enregistrer la tentative\"}");
        }
    }
}
