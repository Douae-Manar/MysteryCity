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

    @Transactional
    public User register(User user) {
        User saved = userDAO.create(user);
        progressionDAO.unlockFirst(saved);
        return saved;
    }

    public User loginOrRegisterWithGoogle(String googleId, String email, String name,
                                          boolean emailVerifie) {
        return userService.authentifierOuCreerOAuth(email, googleId, name, "GOOGLE", emailVerifie);
    }

    public User loginOrRegisterWithFacebook(String facebookId, String email, String name,
                                            boolean emailVerifie) {
        return userService.authentifierOuCreerOAuth(email, facebookId, name, "FACEBOOK", emailVerifie);
    }

    public Optional<User> authentifier(String identifiant, String motDePasse) {
        if (identifiant == null || motDePasse == null) return Optional.empty();
        String id = identifiant.trim();
        if (id.isEmpty()) return Optional.empty();

        Optional<User> user = id.contains("@")
                ? userDAO.findByEmail(id.toLowerCase())
                : userDAO.findByUsername(id)
                .or(() -> userDAO.findByUsername(id.toLowerCase()));

        if (user.isEmpty()) {
            passwordUtil.verify(motDePasse, PasswordUtil.HASH_BOUCHON);
            return Optional.empty();
        }

        User u = user.get();
        boolean mdpOk = passwordUtil.verify(motDePasse, u.getPassword());
        return Boolean.TRUE.equals(u.getActive()) && mdpOk ? Optional.of(u) : Optional.empty();
    }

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

    private String genererJeton() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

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