package com.mysterycity.servlet;

import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.QuestionDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.enums.ChallengeType;
import com.mysterycity.model.Attempt;
import com.mysterycity.model.Challenge;
import com.mysterycity.model.Question;
import com.mysterycity.model.User;
import com.mysterycity.service.LogicService;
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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ============================================================================
 * LogicServlet — Gère le Laboratoire secret (Objets cachés d'alchimie — BF08).
 * ============================================================================
 * URLs :
 *   GET  /logic?id=X   — affiche la scène interactive du Laboratoire secret.
 *   POST /logic?id=X   — évalue l'investigation (mode=hidden : found, errors,
 *                        time) ou le mode texte de repli, enregistre la
 *                        tentative + XP en transaction, rafraîchit la session.
 * ============================================================================
 */
@WebServlet(name = "LogicServlet", urlPatterns = "/logic")
public class LogicServlet extends HttpServlet {

    @Inject private ChallengeDAO challengeDAO;
    @Inject private QuestionDAO questionDAO;
    @Inject private UserDAO userDAO;
    @Inject private LogicService logicService;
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
        if (challenge.getType() != ChallengeType.LOGIC) {
            response.sendRedirect(request.getContextPath()
                    + ServletHelper.routeForType(challenge.getType()) + "?id=" + challengeId);
            return;
        }

        if (!progressionService.canStart(challengeId, user)) {
            response.sendRedirect(request.getContextPath()
                    + "/challenges?error=locked&cid=" + challengeId);
            return;
        }

        List<Question> questions = questionDAO.findByChallengeId(challengeId);

        request.setAttribute("challenge", challenge);
        request.setAttribute("questions", questions);
        request.setAttribute("user", user);
        request.setAttribute("pageTitle", challenge.getTitle());

        request.getRequestDispatcher("/WEB-INF/views/games/logic.jsp")
               .forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String mode = ServletHelper.getParam(request, "mode");
        boolean isHiddenMode = "hidden".equals(mode) || request.getParameter("found") != null;

        if (isHiddenMode) {
            handleHiddenObjectsPost(request, response);
            return;
        }

        // Repli classique (questions texte si soumis sans JS)
        User user = ServletHelper.getLoggedUser(request);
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
        if (challenge == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Défi introuvable");
            return;
        }

        if (!progressionService.canStart(challengeId, user)) {
            response.sendRedirect(request.getContextPath()
                    + "/challenges?error=locked&cid=" + challengeId);
            return;
        }

        List<Question> questions = questionDAO.findByChallengeId(challengeId);

        Map<Long, String> userAnswers = new HashMap<>();
        for (Question q : questions) {
            String answer = request.getParameter("a_" + q.getId());
            if (answer != null && !answer.isBlank()) {
                userAnswers.put(q.getId(), answer);
            }
        }

        GameResult result = logicService.evaluate(challengeId, userAnswers, questions);
        final Map<Long, String> correctAnswers = progressionService.loadCorrectAnswers(challengeId);

        Attempt attempt = progressionService.recordAttempt(
                user, challenge, result.getScore(), result.isSuccess(),
                userAnswers,
                q -> {
                    String ua = userAnswers.get(q.getId());
                    String expected = correctAnswers.get(q.getId());
                    return LogicService.isAnswerMatching(ua, expected);
                });

        ServletHelper.refreshLoggedUser(request, userDAO);
        response.sendRedirect(request.getContextPath() + "/result?id=" + attempt.getId());
    }

    /**
     * Traite la soumission du mini-jeu Objets Cachés (AJAX JSON ou formulaire).
     */
    private void handleHiddenObjectsPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {

        boolean wantsJson = "json".equals(ServletHelper.getParam(request, "responseType"))
                || (request.getHeader("Accept") != null && request.getHeader("Accept").contains("application/json"));

        User user = ServletHelper.getLoggedUser(request);
        if (user == null) {
            if (wantsJson) {
                sendJsonError(response, HttpServletResponse.SC_UNAUTHORIZED, "unauthorized");
            } else {
                response.sendRedirect(request.getContextPath() + "/login");
            }
            return;
        }

        Long challengeId = ServletHelper.getParamAsLong(request, "id");
        if (challengeId == null) {
            if (wantsJson) {
                sendJsonError(response, HttpServletResponse.SC_BAD_REQUEST, "missing_id");
            } else {
                response.sendRedirect(request.getContextPath() + "/challenges");
            }
            return;
        }

        Challenge challenge = challengeDAO.findById(challengeId).orElse(null);
        if (challenge == null || !challenge.isActive()) {
            if (wantsJson) {
                sendJsonError(response, HttpServletResponse.SC_NOT_FOUND, "not_found");
            } else {
                response.sendError(HttpServletResponse.SC_NOT_FOUND, "Défi introuvable");
            }
            return;
        }

        if (!progressionService.canStart(challengeId, user)) {
            if (wantsJson) {
                sendJsonError(response, HttpServletResponse.SC_FORBIDDEN, "locked");
            } else {
                response.sendRedirect(request.getContextPath() + "/challenges?error=locked&cid=" + challengeId);
            }
            return;
        }

        try {
            int foundCount   = ServletHelper.getParamAsInt(request, "found", 0);
            int wrongClicks  = ServletHelper.getParamAsInt(request, "errors", 0);
            long timeSeconds = ServletHelper.getParamAsInt(request, "time", 0);

            GameResult result = logicService.evaluateHiddenObjects(foundCount, wrongClicks, timeSeconds);

            Attempt attempt = progressionService.recordAttemptSimple(
                    user, challenge, result.getScore(), result.isSuccess());

            ServletHelper.refreshLoggedUser(request, userDAO);

            if (wantsJson) {
                response.setContentType("application/json");
                response.setCharacterEncoding("UTF-8");
                PrintWriter out = response.getWriter();
                out.print("{\"id\":" + attempt.getId()
                        + ",\"score\":" + result.getScore()
                        + ",\"success\":" + result.isSuccess()
                        + ",\"xpEarned\":" + attempt.getXpEarned()
                        + ",\"message\":\"" + ServletHelper.escapeJson(result.getMessage()) + "\"}");
            } else {
                response.sendRedirect(request.getContextPath() + "/result?id=" + attempt.getId());
            }
        } catch (Exception e) {
            getServletContext().log("Erreur LogicServlet.handleHiddenObjectsPost", e);
            if (wantsJson) {
                sendJsonError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "server_error");
            } else {
                response.sendRedirect(request.getContextPath() + "/challenges");
            }
        }
    }

    private void sendJsonError(HttpServletResponse response, int status, String code) throws IOException {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setStatus(status);
        response.getWriter().print("{\"error\":\"" + code + "\"}");
    }
}
