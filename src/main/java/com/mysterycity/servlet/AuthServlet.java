package com.mysterycity.servlet;

import com.mysterycity.bean.SessionUser;
import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.filter.AuthFilter;
import com.mysterycity.security.LoginThrottle;
import com.mysterycity.security.WsAuth;
import com.mysterycity.entity.User;
import com.mysterycity.service.AuthService;
import com.mysterycity.util.PasswordUtil;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * ============================================================================
 * AuthServlet — Authentification (BF01 inscription, BF02 connexion, BF03 déconnexion).
 * ============================================================================
 * REMARQUE : dans la répartition officielle (cahier §14.1), cette servlet est
 * attribuée au Membre 1. Elle est FOURNIE ICI par le Membre 2 pour rendre le
 * projet démontrable de bout en bout sans dépendre d'un autre livrable.
 *
 * URLs gérées (cahier §12.2, §14.3 — URLs figées) :
 *   GET  /login       — affiche le formulaire de connexion
 *   POST /login       — vérifie les identifiants, crée la session, redirige /home
 *   GET  /register    — affiche le formulaire d'inscription
 *   POST /register    — crée le compte (PBKDF2), connecte, redirige /home
 *   GET  /logout      — invalide la session, redirige /login
 *
 * Sécurité (cahier §8, §11, RG11) :
 *   - Mot de passe JAMAIS stocké en clair : PBKDF2-HMAC-SHA256, 65 536 itérations.
 *   - Email unique en base (RG11).
 *   - Vérification en temps constant (PasswordUtil.slowEquals) anti timing-attack.
 *   - Pas de message différencié "email inconnu" vs "mauvais mot de passe"
 *     (anti énumération d'utilisateurs).
 *
 * Session : l'attribut "loggedUser" est posé (convention §14.3, AuthFilter).
 * Durée : 30 min (web.xml session-config).
 * ============================================================================
 */
@WebServlet(name = "AuthServlet", urlPatterns = {"/login", "/register", "/logout"})
public class AuthServlet extends HttpServlet {

    @Inject private UserDAO userDAO;
    @Inject private AuthService authService;
    @Inject private PasswordUtil passwordUtil;
    @Inject private UtilisateurSession utilisateurSession;
    @Inject private LoginThrottle loginThrottle;

    // Regex de validation (RG11 + conventions RGPD-like)
    private static final Pattern EMAIL_RE =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final Pattern USERNAME_RE =
            Pattern.compile("^[A-Za-z0-9_-]{3,30}$");
    private static final int MIN_PASSWORD_LENGTH = 6;

    // ==================================================================
    // GET
    // ==================================================================
    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String path = pathOf(request);

        // /logout : on déconnecte quoi qu'il arrive
        if ("/logout".equals(path)) {
            doLogout(request, response);
            return;
        }

        // Si déjà connecté, on renvoie vers /home (sauf s'il a ?force=1)
        User current = ServletHelper.getLoggedUser(request);
        if (current != null && !"1".equals(request.getParameter("force"))) {
            response.sendRedirect(request.getContextPath() + "/home");
            return;
        }

        // Transmet un éventuel message d'erreur / info depuis l'URL
        String error = ServletHelper.getParam(request, "error");
        if (error != null) {
            request.setAttribute("errorMessage", mapErrorMessage(error));
        }
        String info = ServletHelper.getParam(request, "info");
        if (info != null) {
            request.setAttribute("infoMessage", mapInfoMessage(info));
        }

        // Conserve l'email saisi pour pré-remplir en cas d'erreur
        request.setAttribute("ctx", request.getContextPath());
        request.setAttribute("pageTitle", "/login".equals(path) ? "Connexion" : "Inscription");

        String view = "/login".equals(path)
                ? "/WEB-INF/views/auth/login.jsp"
                : "/WEB-INF/views/auth/register.jsp";
        request.getRequestDispatcher(view).forward(request, response);
    }

    // ==================================================================
    // POST
    // ==================================================================
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String path = pathOf(request);

        if ("/login".equals(path)) {
            doLogin(request, response);
        } else if ("/register".equals(path)) {
            doRegister(request, response);
        } else {
            // POST sur /logout n'est pas prévu
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }

    // ==================================================================
    // Connexion
    // ==================================================================
    private void doLogin(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String email = ServletHelper.getParam(request, "email");
        String password = request.getParameter("password");  // ne pas trim un mot de passe

        // Validation basique
        if (email == null || password == null || password.isEmpty()) {
            forwardWithError(request, response, "/WEB-INF/views/auth/login.jsp",
                    "Connexion", "Veuillez renseindre votre email et votre mot de passe.");
            return;
        }

        // Anti brute-force : trop d'échecs depuis cette IP ou sur ce compte
        String ip = request.getRemoteAddr();
        if (loginThrottle.estBloque(ip, email)) {
            forwardWithError(request, response, "/WEB-INF/views/auth/login.jsp",
                    "Connexion", "Trop de tentatives. Réessayez dans quelques minutes.");
            return;
        }

        // Recherche l'utilisateur par email (insensible à la casse côté DAO)
        Optional<User> opt = userDAO.findByEmail(email);
        if (opt.isEmpty()) {
            loginThrottle.enregistrerEchec(ip, email);
            // Verify factice : même coût PBKDF2 → pas d'énumération par timing
            passwordUtil.verify(password, PasswordUtil.HASH_BOUCHON);
            // Message volontairement générique : anti énumération d'utilisateurs
            forwardWithError(request, response, "/WEB-INF/views/auth/login.jsp",
                    "Connexion", "Identifiants incorrects.");
            return;
        }

        User user = opt.get();
        // verify() toujours exécuté (compte désactivé inclus) : timing uniforme
        boolean mdpOk = passwordUtil.verify(password, user.getPassword());
        if (!Boolean.TRUE.equals(user.getActive()) || !mdpOk) {
            loginThrottle.enregistrerEchec(ip, email);
            forwardWithError(request, response, "/WEB-INF/views/auth/login.jsp",
                    "Connexion", "Identifiants incorrects.");
            return;
        }
        loginThrottle.reinitialiser(ip, email);

        // Succès : on crée la session et on y dépose l'utilisateur
        HttpSession session = request.getSession(true);
        // Anti session-fixation : nouvel ID de session après login réussi
        request.changeSessionId();
        session.setAttribute(AuthFilter.SESSION_USER, SessionUser.from(user));
        // Même session partagée avec l'API REST (bean CDI @SessionScoped)
        utilisateurSession.connecter(user);
        // Enregistrement pour l'authentification des WebSockets (/ws/*)
        WsAuth.connecter(session, user);

        // Redirige vers /home (PRG pattern)
        String next = ServletHelper.getParam(request, "next");
        // Chemin interne uniquement : "/" oui, "//hote" non (open redirect)
        if (next == null || !next.startsWith("/") || next.startsWith("//")) next = "/home";
        response.sendRedirect(request.getContextPath() + next);
    }

    // ==================================================================
    // Inscription
    // ==================================================================
    private void doRegister(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String username = ServletHelper.getParam(request, "username");
        String email    = ServletHelper.getParam(request, "email");
        String password = request.getParameter("password");
        String confirm  = request.getParameter("confirm");

        // (1) Validation : tous les champs requis
        if (username == null || email == null || password == null || confirm == null) {
            forwardWithError(request, response, "/WEB-INF/views/auth/register.jsp",
                    "Inscription", "Tous les champs sont obligatoires.");
            return;
        }

        // (2) Validation : format pseudo
        if (!USERNAME_RE.matcher(username).matches()) {
            forwardWithError(request, response, "/WEB-INF/views/auth/register.jsp",
                    "Inscription",
                    "Le pseudo doit contenir entre 3 et 30 caractères alphanumériques, _ ou -.");
            return;
        }

        // (3) Validation : format email
        if (!EMAIL_RE.matcher(email).matches()) {
            forwardWithError(request, response, "/WEB-INF/views/auth/register.jsp",
                    "Inscription", "L'adresse email n'est pas valide.");
            return;
        }

        // (4) Validation : longueur du mot de passe
        if (password.length() < MIN_PASSWORD_LENGTH) {
            forwardWithError(request, response, "/WEB-INF/views/auth/register.jsp",
                    "Inscription",
                    "Le mot de passe doit contenir au moins " + MIN_PASSWORD_LENGTH + " caractères.");
            return;
        }

        // (5) Validation : confirmation
        if (!password.equals(confirm)) {
            forwardWithError(request, response, "/WEB-INF/views/auth/register.jsp",
                    "Inscription", "Les deux mots de passe ne correspondent pas.");
            return;
        }

        // (6) Unicité email (RG11)
        if (userDAO.findByEmail(email).isPresent()) {
            forwardWithError(request, response, "/WEB-INF/views/auth/register.jsp",
                    "Inscription", "Un compte existe déjà avec cette adresse email.");
            return;
        }

        // (7) Unicité pseudo (pas dans le cahier, mais évite la confusion)
        if (userDAO.findByUsername(username).isPresent()) {
            forwardWithError(request, response, "/WEB-INF/views/auth/register.jsp",
                    "Inscription", "Ce pseudo est déjà pris. Choisissez-en un autre.");
            return;
        }

        // (8) Hash PBKDF2 (jamais stocker en clair — RG11)
        String hash = passwordUtil.hash(password);

        // (9) Crée l'utilisateur + sa première progression dans UNE transaction.
        //     AuthService.register() est @Transactional : si le INSERT users ou
        //     l'INSERT progression échoue, les deux sont annulés ensemble.
        User user = new User(username, email.trim().toLowerCase(), hash, User.UserRole.USER);
        authService.register(user);

        // (10) Connecte immédiatement l'utilisateur (pages + API REST)
        HttpSession session = request.getSession(true);
        // Anti session-fixation : nouvel ID de session après inscription
        request.changeSessionId();
        session.setAttribute(AuthFilter.SESSION_USER, SessionUser.from(user));
        utilisateurSession.connecter(user);
        // Enregistrement pour l'authentification des WebSockets (/ws/*)
        WsAuth.connecter(session, user);

        response.sendRedirect(request.getContextPath() + "/home?info=welcome");
    }

    // ==================================================================
    // Déconnexion
    // ==================================================================
    private void doLogout(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            utilisateurSession.deconnecter();
            session.invalidate();
        }
        response.sendRedirect(request.getContextPath() + "/login?info=logged_out");
    }

    // ==================================================================
    // Helpers
    // ==================================================================
    private String pathOf(HttpServletRequest request) {
        String uri = request.getRequestURI();
        String ctx = request.getContextPath();
        return uri.substring(ctx.length());
    }

    private void forwardWithError(HttpServletRequest request, HttpServletResponse response,
                                  String view, String pageTitle, String error)
            throws ServletException, IOException {
        request.setAttribute("pageTitle", pageTitle);
        request.setAttribute("errorMessage", error);
        // Conserve l'email/pseudo saisis pour pré-remplir
        request.setAttribute("lastEmail", request.getParameter("email"));
        request.setAttribute("lastUsername", request.getParameter("username"));
        request.getRequestDispatcher(view).forward(request, response);
    }

    private String mapErrorMessage(String code) {
        return switch (code) {
            case "auth_required"  -> "Vous devez être connecté pour accéder à cette page.";
            case "session_expired" -> "Votre session a expiré. Veuillez vous reconnecter.";
            case "locked"          -> "Cette étape est encore verrouillée.";
            default                -> "Une erreur est survenue.";
        };
    }

    private String mapInfoMessage(String code) {
        return switch (code) {
            case "logged_out" -> "Vous avez été déconnecté avec succès.";
            case "welcome"    -> "Bienvenue dans Mystery City ! Votre aventure commence.";
            default            -> null;
        };
    }
}
