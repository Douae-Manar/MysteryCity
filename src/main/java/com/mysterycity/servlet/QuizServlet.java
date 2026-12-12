package com.mysterycity.servlet;

import com.mysterycity.dao.ChallengeDAO;
import com.mysterycity.dao.QuestionDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.enums.ChallengeType;
import com.mysterycity.model.Attempt;
import com.mysterycity.model.Challenge;
import com.mysterycity.model.Question;
import com.mysterycity.model.User;
import com.mysterycity.service.ProgressionService;
import com.mysterycity.service.QuizService;
import com.mysterycity.util.GameResult;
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
 * QuizServlet — Gère le Quiz de la Bibliothèque (BF06).
 * ============================================================================
 * URLs :
 *   GET  /quiz?id=X      — charge les questions et affiche le quiz.
 *   POST /quiz?id=X      — corrige les réponses, enregistre la tentative,
 *                          redirige vers /result.
 *
 * Architecture MVC (cours Partie 1, 2, 3) :
 *   - GET  : QuizServlet -> request.setAttribute("questions", ...) -> quiz.jsp
 *   - POST : QuizServlet -> QuizService.evaluate(...) ->
 *            ProgressionService.recordAttempt(...) (transaction @Transactional)
 *            -> response.sendRedirect("/result?id=Y")
 *
 * Sécurité (RG02, SC08) :
 *   - Les questions sont chargées SANS la bonne réponse (QuestionDAO).
 *   - On vérifie que l'étape est débloquée avant de lancer la partie
 *     (ProgressionService.canStart).
 * ============================================================================
 */
@WebServlet(name = "QuizServlet", urlPatterns = "/quiz")
public class QuizServlet extends HttpServlet {

    @Inject private ChallengeDAO challengeDAO;
    @Inject private QuestionDAO questionDAO;
    @Inject private UserDAO userDAO;
    @Inject private QuizService quizService;
    @Inject private ProgressionService progressionService;

    /**
     * GET /quiz?id=X — affiche les questions (sans la bonne réponse).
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

        // Vérifie que le défi existe et est actif
        Challenge challenge = challengeDAO.findById(challengeId).orElse(null);
        if (challenge == null || !challenge.isActive()) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND, "Défi introuvable");
            return;
        }
        if (challenge.getType() != ChallengeType.QUIZ) {
            response.sendRedirect(request.getContextPath()
                    + ServletHelper.routeForType(challenge.getType()) + "?id=" + challengeId);
            return;
        }

        // SC08 : vérifie que l'étape est débloquée pour le joueur
        if (!progressionService.canStart(challengeId, user)) {
            // Redirige avec un message d'erreur
            response.sendRedirect(request.getContextPath() +
                    "/challenges?error=locked&cid=" + challengeId);
            return;
        }

        // Charge les questions SANS la bonne réponse (RG02)
        List<Question> questions = questionDAO.findByChallengeId(challengeId);

        // Transmet à la JSP
        request.setAttribute("challenge", challenge);
        request.setAttribute("questions", questions);
        request.setAttribute("user", user);

        request.getRequestDispatcher("/WEB-INF/views/games/quiz.jsp")
               .forward(request, response);
    }

    /**
     * POST /quiz?id=X — corrige les réponses et enregistre la tentative.
     */
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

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

        // Re-vérification côté serveur (sécurité : ne jamais faire confiance au GET)
        if (!progressionService.canStart(challengeId, user)) {
            response.sendRedirect(request.getContextPath() +
                    "/challenges?error=locked&cid=" + challengeId);
            return;
        }

        // (1) Récupère les questions (sans la bonne réponse côté vue)
        List<Question> questions = questionDAO.findByChallengeId(challengeId);

        // (2) Construit la map des réponses du joueur.
        //     Le formulaire envoie : <input name="q_<idQuestion>" value="A|B|C|D">
        Map<Long, String> userAnswers = new HashMap<>();
        for (Question q : questions) {
            String param = "q_" + q.getId();
            String answer = ServletHelper.getParam(request, param);
            if (answer != null) {
                userAnswers.put(q.getId(), answer);
            }
        }

        // (3) Correction (QuizService) — score calculé côté serveur (RG02)
        GameResult result = quizService.evaluate(challengeId, userAnswers, questions);

        // (3.5) Charge une seule fois la map des bonnes réponses (évite N+1
        //       requêtes dans la lambda ci-dessous — un appel par question).
        final Map<Long, String> correctAnswers =
                progressionService.loadCorrectAnswers(challengeId);

        // (4) Enregistrement transactionnel de la tentative
        //     (ProgressionService.recordAttempt est @Transactional)
        //     La fonction scoreFn est passée en lambda : pour chaque question,
        //     elle dit si le joueur a bien répondu (pour attempt_answers).
        Attempt attempt = progressionService.recordAttempt(
                user, challenge, result.getScore(), result.isSuccess(),
                userAnswers,
                // scoreFn : pour chaque Question q, on regarde userAnswers
                // et la réponse attendue (chargée UNE fois ci-dessus).
                q -> {
                    String ua = userAnswers.get(q.getId());
                    String expected = correctAnswers.get(q.getId());
                    return ua != null && expected != null
                            && ua.trim().equalsIgnoreCase(expected.trim());
                });

        // Rafraîchit la session utilisateur avec le nouvel XP / niveau
        ServletHelper.refreshLoggedUser(request, userDAO);

        // (5) Redirige vers la page de résultat (PRG pattern : Post-Redirect-Get)
        response.sendRedirect(request.getContextPath() +
                "/result?id=" + attempt.getId());
    }
}
