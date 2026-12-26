package com.mysterycity.service;

import com.mysterycity.dao.PasswordResetTokenDAO;
import com.mysterycity.dao.ProgressionDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.PasswordResetToken;
import com.mysterycity.entity.User;
import com.mysterycity.util.PasswordUtil;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Optional;

/**
 * ============================================================================
 * AuthService — Inscription / gestion du compte joueur.
 * ============================================================================
 *
 * Pourquoi un service ici ?
 * -------------------------
 * L'inscription fait DEUX écritures qui doivent réussir ensemble :
 *   1) INSERT dans `users`
 *   2) INSERT de la première progression (premier défi débloqué)
 *
 * Si on les faisait séparément dans le servlet, une panne entre les deux
 * laisserait un utilisateur sans aucune progression. @Transactional garantit
 * l'atomicité (concept ACID du cours : une seule transaction, tout ou rien).
 * ============================================================================
 */
@ApplicationScoped
public class AuthService {

    @Inject
    private UserDAO userDAO;

    @Inject
    private ProgressionDAO progressionDAO;

    @Inject
    private PasswordUtil passwordUtil;

    @Inject
    private PasswordResetTokenDAO resetTokenDAO;

    @Inject
    private UserService userService;

    @Inject
    private NotificationService notificationService;

    /**
     * Inscrit un nouvel utilisateur et débloque son premier défi.
     *
     * @param user Utilisateur déjà préparé par le servlet (username, email,
     *             passwordHash, role=PLAYER). Le service ne refait pas la
     *             validation : c'est le rôle du contrôleur (AuthServlet).
     * @return L'utilisateur persisté (avec son id auto-généré).
     */
    @Transactional
    public User register(User user) {
        User saved = userDAO.create(user);
        // Crée la ligne `progression` du premier défi actif (AVAILABLE).
        progressionDAO.unlockFirst(saved);
        // Notification de bienvenue (persistée + WS)
        notificationService.notifyWelcome(saved);
        return saved;
    }

    /**
     * Connexion OAuth Google — délègue à UserService (point d'entrée unique,
     * gère googleId + providerId + liaison par email + progression initiale).
     * @param emailVerifie issu du claim email_verified du userinfo Google.
     */
    public User loginOrRegisterWithGoogle(String googleId, String email, String name,
                                          boolean emailVerifie) {
        return userService.authentifierOuCreerOAuth(email, googleId, name, "GOOGLE", emailVerifie);
    }

    /**
     * Connexion OAuth Facebook — même point d'entrée unique que Google.
     * Facebook ne fournit pas de statut de vérification d'email : le
     * paramètre reflète la politique choisie pour ce provider.
     */
    public User loginOrRegisterWithFacebook(String facebookId, String email, String name,
                                            boolean emailVerifie) {
        return userService.authentifierOuCreerOAuth(email, facebookId, name, "FACEBOOK", emailVerifie);
    }

    // ==================================================================
    // API REST — login mot de passe, forgot/reset password
    // ==================================================================

    /**
     * Authentifie un compte local par identifiant (email ou pseudo) + mot
     * de passe PBKDF2. Les comptes OAuth (password null) ne passent jamais.
     * @return l'utilisateur si les identifiants sont corrects
     */
    public Optional<User> authentifier(String identifiant, String motDePasse) {
        if (identifiant == null || motDePasse == null) return Optional.empty();
        String id = identifiant.trim();
        Optional<User> user = id.contains("@")
                ? userDAO.findByEmail(id.toLowerCase())
                : userDAO.findByUsername(id);
        if (user.isEmpty()) {
            // Verify factice : même coût PBKDF2 qu'un vrai compte → pas
            // d'énumération des identifiants par mesure du temps de réponse.
            passwordUtil.verify(motDePasse, PasswordUtil.HASH_BOUCHON);
            return Optional.empty();
        }
        User u = user.get();
        // verify() toujours exécuté (compte désactivé inclus) : timing uniforme
        boolean mdpOk = passwordUtil.verify(motDePasse, u.getPassword());
        return Boolean.TRUE.equals(u.getActive()) && mdpOk ? Optional.of(u) : Optional.empty();
    }

    /**
     * Crée un jeton de reset pour un email existant (comptes locaux).
     * Réponse volontairement identique pour email inconnu ou compte OAuth :
     * pas d'énumération des comptes.
     * @return le jeton en clair (à envoyer par email / devResetUrl), ou null
     */
    @Transactional
    public String creerJetonReset(String email) {
        if (email == null || email.isBlank()) return null;
        Optional<User> user = userDAO.findByEmail(email.trim().toLowerCase());
        if (user.isEmpty() || user.get().getPassword() == null) return null;

        resetTokenDAO.invaliderJetonsUtilisateur(user.get().getId());
        String jeton = genererJeton();
        resetTokenDAO.create(new PasswordResetToken(user.get(), sha256(jeton)));
        return jeton;
    }

    /**
     * Rejoue un jeton de reset : usage unique, expire après 30 min.
     * @return true si le mot de passe a été réinitialisé
     */
    @Transactional
    public boolean reinitialiserMotDePasse(String jeton, String nouveauMotDePasse) {
        if (jeton == null || nouveauMotDePasse == null || nouveauMotDePasse.length() < 6) {
            return false;
        }
        Optional<PasswordResetToken> opt = resetTokenDAO.findByTokenHash(sha256(jeton.trim()));
        if (opt.isEmpty() || !opt.get().estValide()) return false;

        PasswordResetToken t = opt.get();
        User u = t.getUser();
        u.setPassword(passwordUtil.hash(nouveauMotDePasse));
        userDAO.update(u);
        t.setUsed(true);
        resetTokenDAO.update(t);
        return true;
    }

    /** Jeton aléatoire 256 bits encodé hex (64 caractères). */
    private String genererJeton() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    /** Hash SHA-256 hex — seule cette forme est stockée en base. */
    private String sha256(String valeur) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256")
                            .digest(valeur.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}
