package com.mysterycity.service;

import com.mysterycity.dao.ProgressionDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.model.User;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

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
                com.mysterycity.enums.UserRole.PLAYER);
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
                null, com.mysterycity.enums.UserRole.PLAYER);
        u.setFacebookId(facebookId);
        User saved = userDAO.create(u);
        progressionDAO.unlockFirst(saved);
        return saved;
    }
}
