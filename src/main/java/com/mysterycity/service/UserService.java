package com.mysterycity.service;

import com.mysterycity.dao.ProgressionDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.User;
import com.mysterycity.util.PasswordUtil;
import com.mysterycity.websocket.LeaderboardWebSocket;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class UserService {

    @Inject
    private UserDAO userDAO;

    @Inject
    private PasswordUtil passwordUtil;

    @Inject
    private ProgressionDAO progressionDAO;

    @Inject
    private NotificationService notificationService;

    @PersistenceContext
    private EntityManager em;

    // Auth ou crée via OAuth
    @Transactional
    public User authentifierOuCreerOAuth(String email, String providerId, String nom,
                                         String provider, boolean emailVerifie) {
        boolean google = "GOOGLE".equalsIgnoreCase(provider);
        String providerUpper = google ? "GOOGLE" : "FACEBOOK";

        // 1) Compte déjà lié à cet identifiant provider
        Optional<User> parIdSpecifique = google
                ? userDAO.findByGoogleId(providerId)
                : userDAO.findByFacebookId(providerId);
        Optional<User> parGenérique = userDAO.findByProviderAndProviderId(providerUpper, providerId);
        Optional<User> existant = parIdSpecifique.isPresent() ? parIdSpecifique : parGenérique;

        if (existant.isEmpty() && emailVerifie && email != null && !email.isBlank()) {
            existant = userDAO.findByEmail(email.trim().toLowerCase());
        }

        if (existant.isPresent()) {
            User u = existant.get();
            if (!Boolean.TRUE.equals(u.getActive())) {
                throw new IllegalStateException("compte_desactive");
            }
            lierProvider(u, providerUpper, providerId);
            return userDAO.update(u);
        }

        String emailFinal = (emailVerifie && email != null && !email.isBlank())
                ? email.trim().toLowerCase()
                : providerId + "@" + providerUpper.toLowerCase() + ".mc";
        User user = new User(pseudoUnique(nom, emailFinal), emailFinal,
                passwordUtil.hash(java.util.UUID.randomUUID().toString()),
                User.UserRole.USER);
        lierProvider(user, providerUpper, providerId);
        User saved = userDAO.create(user);
        progressionDAO.unlockFirst(saved);
        // Notification bienvenue OAuth
        notificationService.notifyWelcome(saved);
        return saved;
    }

    // Lie le fournisseur OAuth
    private void lierProvider(User u, String provider, String providerId) {
        u.setProvider(provider);
        u.setProviderId(providerId);
        if ("GOOGLE".equals(provider)) {
            u.setGoogleId(providerId);
        } else {
            u.setFacebookId(providerId);
        }
    }

    // Génère pseudo unique
    private String pseudoUnique(String nom, String email) {
        String base = nom != null && !nom.isBlank() ? nom : email;
        String clean = base.replaceAll("[^A-Za-z0-9_-]", "").trim();
        if (clean.length() < 3) clean = (clean + "MC").substring(0, Math.max(3, clean.length()));
        if (clean.length() > 24) clean = clean.substring(0, 24);
        String candidate = clean;
        int i = 1;
        while (userDAO.existsByUsername(candidate)) {
            candidate = (clean + i++);
            if (candidate.length() > 30) candidate = candidate.substring(0, 30);
        }
        return candidate;
    }

    // Ajoute de l'XP
    @Transactional
    public boolean addXp(Long userId, int xp) {
        Optional<User> user = userDAO.findById(userId);
        if (user.isPresent()) {
            boolean leveledUp = user.get().addXp(xp);
            userDAO.update(user.get());
            // Notifications XP/niveau
            notificationService.notifyXpGained(userId, xp);
            if (leveledUp) {
                notificationService.notifyLevelUp(userId, user.get().getLevel());
            }
            // Diffuse le classement
            LeaderboardWebSocket.diffuserClassement(userDAO.findTopByTotalXp(10));
            return leveledUp;
        }
        return false;
    }

    // Retourne utilisateur par ID
    public Optional<User> getUserById(Long userId) {
        return userDAO.findById(userId);
    }

    // Recherche joueurs
    public List<User> rechercherJoueurs(String debut) {
        return userDAO.rechercherParPseudoDebut(debut);
    }

    // Met à jour utilisateur
    @Transactional
    public User updateUser(User user) {
        return userDAO.update(user);
    }

    // Vérifie mot de passe
    public boolean verifierMotDePasse(Long userId, String password) {
        return userDAO.findById(userId)
                .map(u -> password != null && passwordUtil.verify(password, u.getPassword()))
                .orElse(false);
    }

    // Change mot de passe
    @Transactional
    public boolean changerMotDePasse(Long userId, String ancien, String nouveau) {
        Optional<User> opt = userDAO.findById(userId);
        if (opt.isEmpty() || ancien == null || nouveau == null || nouveau.length() < 6) {
            return false;
        }
        User u = opt.get();
        if (!passwordUtil.verify(ancien, u.getPassword())) {
            return false;
        }
        u.setPassword(passwordUtil.hash(nouveau));
        userDAO.update(u);
        return true;
    }

    // Supprime définitivement
    @Transactional
    public void supprimerDefinitivement(Long userId) {
        // 1) Sessions de l'utilisateur
        List<Long> creees = em.createQuery(
                        "SELECT s.id FROM GameSession s WHERE s.creator.id = :uid",
                        Long.class)
                .setParameter("uid", userId).getResultList();
        for (Long sid : creees) {
            String code = em.createQuery(
                            "SELECT s.sessionCode FROM GameSession s WHERE s.id = :sid",
                            String.class)
                    .setParameter("sid", sid).getSingleResult();
            supprimerSousArbreSession(sid);
            em.createQuery("DELETE FROM ChatMessage m WHERE m.sessionCode = :code")
                    .setParameter("code", code).executeUpdate();
        }

        em.createQuery(
                        "DELETE FROM TraitorVote v WHERE v.voter.player.id = :uid "
                        + "OR v.target.player.id = :uid")
                .setParameter("uid", userId).executeUpdate();
        em.createQuery("DELETE FROM SessionPlayer sp WHERE sp.player.id = :uid")
                .setParameter("uid", userId).executeUpdate();

        // 3) Tables filles directes de `users` (ordre FK)
        em.createQuery("DELETE FROM AttemptAnswer aa WHERE aa.attempt.user.id = :uid")
                .setParameter("uid", userId).executeUpdate();
        em.createQuery("DELETE FROM Attempt a WHERE a.user.id = :uid")
                .setParameter("uid", userId).executeUpdate();
        em.createQuery("DELETE FROM EscapeClue c WHERE c.player.id = :uid")
                .setParameter("uid", userId).executeUpdate();
        em.createQuery("DELETE FROM Progression p WHERE p.user.id = :uid")
                .setParameter("uid", userId).executeUpdate();
        em.createQuery("DELETE FROM Notification n WHERE n.user.id = :uid")
                .setParameter("uid", userId).executeUpdate();
        em.createQuery("DELETE FROM Feedback f WHERE f.user.id = :uid")
                .setParameter("uid", userId).executeUpdate();
        em.createQuery("DELETE FROM BlocageAdmin b WHERE b.user.id = :uid")
                .setParameter("uid", userId).executeUpdate();
        em.createQuery("DELETE FROM DeblocageAdmin d WHERE d.user.id = :uid")
                .setParameter("uid", userId).executeUpdate();
        em.createQuery("DELETE FROM PasswordResetToken t WHERE t.user.id = :uid")
                .setParameter("uid", userId).executeUpdate();
        em.createQuery("DELETE FROM ChatMessage m WHERE m.userId = :uid")
                .setParameter("uid", userId).executeUpdate();

        // 4) L'utilisateur lui-même
        em.createQuery("DELETE FROM User u WHERE u.id = :uid")
                .setParameter("uid", userId).executeUpdate();
    }

    // Supprime sessions du compte
    private void supprimerSousArbreSession(Long sessionId) {
        // Votes rattachés aux rounds de la session
        em.createQuery(
                        "DELETE FROM TraitorVote v WHERE v.traitorRound.gameSession.id = :sid")
                .setParameter("sid", sessionId).executeUpdate();
        // Votes des joueurs de la session (filet de sécurité)
        em.createQuery(
                        "DELETE FROM TraitorVote v WHERE v.voter.gameSession.id = :sid "
                        + "OR v.target.gameSession.id = :sid")
                .setParameter("sid", sessionId).executeUpdate();
        // Ordre de suppression
        em.createQuery(
                        "DELETE FROM EscapeClue c WHERE c.escapePuzzle.gameSession.id = :sid")
                .setParameter("sid", sessionId).executeUpdate();
        em.createQuery("DELETE FROM EscapePuzzle p WHERE p.gameSession.id = :sid")
                .setParameter("sid", sessionId).executeUpdate();
        em.createQuery("DELETE FROM TraitorRound r WHERE r.gameSession.id = :sid")
                .setParameter("sid", sessionId).executeUpdate();
        em.createQuery("DELETE FROM SessionPlayer sp WHERE sp.gameSession.id = :sid")
                .setParameter("sid", sessionId).executeUpdate();
        em.createQuery("DELETE FROM GameSession s WHERE s.id = :sid")
                .setParameter("sid", sessionId).executeUpdate();
    }

    // Supprime l'utilisateur
    @Transactional
    public void deleteUser(Long userId) {
        userDAO.findById(userId).ifPresent(u -> {
            u.setActive(false);
            userDAO.update(u);
        });
    }

    // Anonymise le compte
    @Transactional
    public void anonymiserCompte(Long userId) {
        userDAO.findById(userId).ifPresent(u -> {
            u.setUsername("deleted_" + u.getId());
            u.setEmail("deleted_" + u.getId() + "@deleted.local");
            u.setPassword(passwordUtil.hash(java.util.UUID.randomUUID().toString()));
            u.setActive(false);
            userDAO.update(u);
        });
    }
}

