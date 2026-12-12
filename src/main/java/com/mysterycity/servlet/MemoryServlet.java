package com.mysterycity.servlet;

import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.enums.ChallengeType;
import com.mysterycity.model.Attempt;
import com.mysterycity.model.Challenge;
import com.mysterycity.model.User;
import com.mysterycity.service.MemoryService;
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
 * MemoryServlet — Gère le Memory de la Forêt mystérieuse (BF07).
 * ============================================================================
 * URLs :
 *   GET  /memory?id=X   — affiche la grille (le JS construit les cartes).
 *   POST /memory?id=X   — reçoit le résultat JSON (tentatives, temps, paires).
 *
 * SPÉCIFICITÉ (cahier des charges §6.3, SC09) :
 *   Le jeu se joue côté navigateur (memory.js). Le serveur ne fait QUE
 *   contrôler la cohérence du résultat envoyé par le client avant
 *   d'enregistrer le score et les XP.
 *
 *   On accepte le POST soit en formulaire classique (paramètres), soit en JSON
 *   (si le JS envoie fetch avec Content-Type application/json). Ici on gère
 *   le formulaire classique (plus simple à lire en JSP/Servlet).
 * ============================================================================
 */
@WebServlet(name = "MemoryServlet", urlPatterns = "/memory")
public class MemoryServlet extends HttpServlet {

    @Inject private ChallengeDAO challengeDAO;
    @Inject private UserDAO userDAO;
    @Inject private MemoryService memoryService;
    @Inject private ProgressionService progressionService;

    /**
     * GET /memory?id=X — affiche la page de jeu.
     */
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
        if (challenge.getType() != ChallengeType.MEMORY) {
            response.sendRedirect(request.getContextPath()
                    + ServletHelper.routeForType(challenge.getType()) + "?id=" + challengeId);
            return;
        }

        if (!progressionService.canStart(challengeId, user)) {
            response.sendRedirect(request.getContextPath() +
                    "/challenges?error=locked&cid=" + challengeId);
            return;
        }

        request.setAttribute("challenge", challenge);
        request.setAttribute("user", user);

        request.getRequestDispatcher("/WEB-INF/views/games/memory.jsp")
               .forward(request, response);
    }

    /**
     * POST /memory?id=X — reçoit le résultat du Memory et l'enregistre.
     *
     * Paramètres attendus :
     *   - attempts : nombre de tentatives (paires retournées)
     *   - time     : temps écoulé en secondes
     *   - pairs    : nombre de paires trouvées (devrait être 6)
     *
     * Réponse : JSON simple { "id": <idAttempt> } ou erreur.
     */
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
        if (challenge == null) {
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
            // Récupère les 3 métriques envoyées par memory.js
            int  attemptsCount = ServletHelper.getParamAsInt(request, "attempts", 0);
            long timeSeconds   = ServletHelper.getParamAsInt(request, "time", 0);
            int  pairsFound     = ServletHelper.getParamAsInt(request, "pairs", 0);

            // Évaluation côté serveur (contrôle de cohérence SC09)
            GameResult result = memoryService.evaluate(attemptsCount, timeSeconds, pairsFound);

            // Enregistrement transactionnel (sans détail de réponses car le
            // Memory n'a pas de questions — on utilise recordAttemptSimple)
            Attempt attempt = progressionService.recordAttemptSimple(
                    user, challenge, result.getScore(), result.isSuccess());

            ServletHelper.refreshLoggedUser(request, userDAO);

            // Réponse JSON minimaliste : le JS fera la redirection vers /result?id=...
            out.print("{\"id\":" + attempt.getId()
                    + ",\"score\":" + result.getScore()
                    + ",\"success\":" + result.isSuccess()
                    + ",\"xpEarned\":" + attempt.getXpEarned()
                    + ",\"message\":\"" + escape(result.getMessage()) + "\"}");
        } catch (Exception e) {
            getServletContext().log("Erreur MemoryServlet.doPost", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            out.print("{\"error\":\"server_error\",\"message\":\"Impossible d'enregistrer la tentative\"}");
        }
    }

    /** Échappe les guillemets pour JSON (sans bibliothèque externe) */
    private String escape(String s) {
        if (s == null) return "";
        return s.replace("\"", "'");
    }
}
