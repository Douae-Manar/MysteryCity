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
        return saved;
    }

    /**
     * Connexion OAuth Google : retrouve le compte par google_id, sinon lie
     * l'identifiant Google au compte existant partageant le meme email,
     * sinon cree un nouveau compte (pseudo derive du nom, sans mot de passe)
     * avec sa premiere progression debloquee. Transactionnel : tout ou rien.
     */
    @Transactional
    public User loginOrRegisterWithGoogle(String googleId, String email, String name) {
        var byGoogle = userDAO.findByGoogleId(googleId);
        if (byGoogle.isPresent()) {
            return byGoogle.get();
        }

        var byEmail = userDAO.findByEmail(email);
        if (byEmail.isPresent()) {
            User u = byEmail.get();
            u.setGoogleId(googleId);
            return userDAO.update(u);
        }

        User u = new User(uniqueUsername(name), email.toLowerCase(), null,
                User.UserRole.USER);
        u.setGoogleId(googleId);
        User saved = userDAO.create(u);
        progressionDAO.unlockFirst(saved);
        return saved;
    }

    /** Pseudo unique a partir du nom Google : 3-30 chars, [A-Za-z0-9_-] */
    private String uniqueUsername(String name) {
        String base = name == null ? "Joueur" : name;
        String clean = base.replaceAll("[^A-Za-z0-9_-]", "").trim();
        if (clean.length() < 3) clean = (clean + "MC").substring(0, Math.max(3, clean.length()));
        if (clean.length() > 24) clean = clean.substring(0, 24);

        String candidate = clean;
        int i = 1;
        while (userDAO.findByUsername(candidate).isPresent()) {
            candidate = clean + i++;
            if (candidate.length() > 30) candidate = candidate.substring(0, 30);
        }
        return candidate;
    }

    /**
     * Connexion OAuth Facebook : meme logique que Google — facebook_id,
     * puis email existant (liaison), sinon creation + premiere progression.
     */
    @Transactional
    public User loginOrRegisterWithFacebook(String facebookId, String email, String name) {
        var byFacebook = userDAO.findByFacebookId(facebookId);
        if (byFacebook.isPresent()) {
            return byFacebook.get();
        }

        var byEmail = userDAO.findByEmail(email);
        if (byEmail.isPresent()) {
            User u = byEmail.get();
            u.setFacebookId(facebookId);
            return userDAO.update(u);
        }

        User u = new User(uniqueUsername(name),
                (email != null ? email : facebookId + "@facebook.mc").toLowerCase(),
                null, User.UserRole.USER);
        u.setFacebookId(facebookId);
        User saved = userDAO.create(u);
        progressionDAO.unlockFirst(saved);
        return saved;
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
        return user.filter(u -> Boolean.TRUE.equals(u.getActive())
                && passwordUtil.verify(motDePasse, u.getPassword()));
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
