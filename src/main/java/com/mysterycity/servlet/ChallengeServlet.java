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
 * ChallengeServlet — Liste les défis actifs et leur état pour le joueur.
 * ============================================================================
 * URL : /challenges  (cahier des charges §12.2 et conventions §14.3)
 *
 * Rôle (MVC — cours Partie 1, 2 et 3) :
 *   1) Reçoit la requête HTTP GET.
 *   2) Appelle le service (ChallengeDAO + ProgressionService).
 *   3) Stocke les données dans request.setAttribute().
 *   4) Fait un forward vers la JSP /WEB-INF/views/games/challenges.jsp.
 *
 * Cette Servlet est en GET uniquement (lecture de la liste). Le joueur clique
 * sur "Jouer" pour aller vers /quiz, /memory ou /logic selon le type de défi.
 * ============================================================================
 */
@WebServlet(name = "ChallengeServlet", urlPatterns = "/challenges")
public class ChallengeServlet extends HttpServlet {

    /** Injection CDI des DAO (cours Partie 5 — @Inject) */
    @Inject private ChallengeDAO challengeDAO;
    @Inject private UserDAO userDAO;
    @Inject private ProgressionService progressionService;

    /**
     * GET /challenges — affiche la liste des étapes avec leur état.
     */
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        // (1) Récupère l'utilisateur connecté (rafraîchi depuis la base)
        User user = ServletHelper.refreshLoggedUser(request, userDAO);
        if (user == null) {
            // Sécurité défensive : AuthFilter devrait déjà avoir redirigé
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        // (2) Charge tous les défis actifs, triés par ordre de la ville
        List<Challenge> challenges = challengeDAO.findAllActive();

        // (3) getProgressions() renvoie désormais une VUE pour CHAQUE défi actif
        //     (même sans ligne en base) : la JSP affiche ainsi les 3 défis,
        //     pas seulement ceux déjà persistés. Aucune écriture n'est faite ici.
        List<Progression> progressions = progressionService.getProgressions(user);

        // (4) Place les données dans la requête pour la JSP
        //     (cours Partie 3 — Communication Servlet→JSP : forward + setAttribute)
        request.setAttribute("challenges", challenges);
        request.setAttribute("progressions", progressions);
        request.setAttribute("user", user);

        // (5) Forward vers la vue JSP. L'URL du navigateur ne change pas.
        request.getRequestDispatcher("/WEB-INF/views/games/challenges.jsp")
               .forward(request, response);
    }
}
