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

/**
 * Service CDI pour la gestion des utilisateurs.
 * Contient la logique métier liée aux utilisateurs (authentification, XP, niveau, etc.).
 * Annoté avec @ApplicationScoped pour être une instance unique pour toute l'application.
 */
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

    /**
     * Point d'entrée UNIQUE pour la connexion OAuth (Google, Facebook).
     * Ordre de recherche : id spécifique (googleId/facebookId) → couple
     * provider/providerId → email (liaison du compte existant) → création.
     * Le compte créé reçoit les DEUX schémas d'identifiants pour rester
     * compatible avec les flux servlet (googleId) et REST (providerId).
     * @param email    Email du provider (peut être null pour Facebook)
     * @param providerId Identifiant stable chez le provider ("sub" Google, id FB)
     * @param nom      Nom affiché (sert à dériver le pseudo)
     * @param provider "GOOGLE" ou "FACEBOOK"
     * @param emailVerifie Le provider atteste-t-il que l'email est vérifié ?
     *        Sans cette attestation, l'email n'est JAMAIS utilisé pour lier
     *        un compte existant ni stocké tel quel (audit m28 — sinon un
     *        compte OAuth à email non vérifié pourrait prendre le compte
     *        local d'un autre utilisateur).
     * @return L'utilisateur connecté ou créé
     */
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

        // 2) Sinon, compte existant avec le même email → on le lie,
        //    UNIQUEMENT si le provider atteste l'email vérifié.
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

        // 3) Création : pseudo dérivé du nom, mdp aléatoire inutilisable,
        //    provider + id spécifique remplis, première progression débloquée.
        //    Email non vérifié → adresse synthétique : on ne stocke pas un
        //    email que le provider n'a pas confirmé (il pourrait appartenir
        //    à quelqu'un d'autre et bloquerait sa future inscription locale).
        String emailFinal = (emailVerifie && email != null && !email.isBlank())
                ? email.trim().toLowerCase()
                : providerId + "@" + providerUpper.toLowerCase() + ".mc";
        User user = new User(pseudoUnique(nom, emailFinal), emailFinal,
                passwordUtil.hash(java.util.UUID.randomUUID().toString()),
                User.UserRole.USER);
        lierProvider(user, providerUpper, providerId);
        User saved = userDAO.create(user);
        progressionDAO.unlockFirst(saved);
        // Notification de bienvenue pour les comptes OAuth (Google/Facebook)
        notificationService.notifyWelcome(saved);
        return saved;
    }

    /** Remplit provider/providerId et la colonne spécifique (googleId/facebookId). */
    private void lierProvider(User u, String provider, String providerId) {
        u.setProvider(provider);
        u.setProviderId(providerId);
        if ("GOOGLE".equals(provider)) {
            u.setGoogleId(providerId);
        } else {
            u.setFacebookId(providerId);
        }
    }

    /** Pseudo unique [A-Za-z0-9_-], 3-30 caractères, dérivé du nom ou de l'email. */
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

    /**
     * Ajoute de l'XP à un utilisateur et met à jour son niveau si nécessaire.
     * @param userId L'ID de l'utilisateur
     * @param xp L'XP à ajouter
     * @return true si le niveau a augmenté
     */
    @Transactional
    public boolean addXp(Long userId, int xp) {
        Optional<User> user = userDAO.findById(userId);
        if (user.isPresent()) {
            boolean leveledUp = user.get().addXp(xp);
            userDAO.update(user.get());
            // Notifications automatiques : XP gagné + niveau (si-up)
            notificationService.notifyXpGained(userId, xp);
            if (leveledUp) {
                notificationService.notifyLevelUp(userId, user.get().getLevel());
            }
            // BK-16 : diffusion du classement à chaque gain d'XP
            LeaderboardWebSocket.diffuserClassement(userDAO.findTopByTotalXp(10));
            return leveledUp;
        }
        return false;
    }

    /**
     * Retourne un utilisateur par son ID.
     * @param userId L'ID de l'utilisateur
     * @return Optional contenant l'utilisateur si trouvé
     */
    public Optional<User> getUserById(Long userId) {
        return userDAO.findById(userId);
    }

    /**
     * Recherche des joueurs par début de pseudo (invitation en room, D.10).
     * @param debut Début du pseudo (3 lettres minimum)
     * @return Liste des utilisateurs correspondants
     */
    public List<User> rechercherJoueurs(String debut) {
        return userDAO.rechercherParPseudoDebut(debut);
    }

    /**
     * Met à jour les informations d'un utilisateur.
     * @param user L'utilisateur à mettre à jour
     * @return L'utilisateur mis à jour
     */
    @Transactional
    public User updateUser(User user) {
        return userDAO.update(user);
    }

    /**
     * Vrai si le mot de passe fourni correspond au hash du compte.
     * Utilisé pour les actions sensibles (suppression de compte).
     */
    public boolean verifierMotDePasse(Long userId, String password) {
        return userDAO.findById(userId)
                .map(u -> password != null && passwordUtil.verify(password, u.getPassword()))
                .orElse(false);
    }

    /**
     * Change le mot de passe après vérification de l'ancien.
     * @return true si le changement a réussi, false si l'ancien mdp est incorrect
     */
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

    /**
     * Suppression DÉFINITIVE du compte (admin) : efface la ligne `users`
     * et toutes ses données — parties solo, sessions multijoueur créées
     * (avec votes, énigmes, indices et chat), participations dans les
     * sessions des autres joueurs, notifications, blocages admin, etc.
     *
     * Ordre imposé par les clés étrangères :
     *  - sessions CRÉÉES par l'utilisateur : supprimées entièrement
     *    (creator_id est NOT NULL — impossible de les conserver) ;
     *  - sessions où l'utilisateur était simple JOUEUR : sa participation
     *    est retirée (votes le concernant puis sa ligne session_players),
     *    la session survit pour les autres joueurs ;
     *  - puis toutes les tables filles directes de `users`.
     */
    @Transactional
    public void supprimerDefinitivement(Long userId) {
        // 1) Sessions créées par l'utilisateur → suppression complète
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

        // 2) Participations dans les sessions des autres joueurs :
        // d'abord les votes où il est électeur ou cible, puis sa ligne.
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

    /** Supprime tout le contenu d'une session multijoueur (ordre FK, JPQL). */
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
        // Indices d'évasion → énigmes → rounds → joueurs → session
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

    /**
     * Désactive un compte (soft delete) : l'historique de jeu est préservé
     * et l'utilisateur ne peut plus se connecter.
     * @param userId L'ID de l'utilisateur
     */
    @Transactional
    public void deleteUser(Long userId) {
        userDAO.findById(userId).ifPresent(u -> {
            u.setActive(false);
            userDAO.update(u);
        });
    }

    /**
     * Anonymise le compte d'un utilisateur (suppression RG — BK-19) :
     * pseudo/email remplacés, mot de passe effacé, compte désactivé.
     * Les données de jeu (XP, parties) sont conservées de façon anonyme.
     * @param userId L'ID de l'utilisateur
     */
    @Transactional
    public void anonymiserCompte(Long userId) {
        userDAO.findById(userId).ifPresent(u -> {
            u.setUsername("deleted_" + u.getId());
            u.setEmail("deleted_" + u.getId() + "@deleted.local");
            // Hash aléatoire inutilisable : la colonne est NOT NULL et le compte
            // ne pourra plus jamais être connecté (RG — anonymisation BK-19)
            u.setPassword(passwordUtil.hash(java.util.UUID.randomUUID().toString()));
            u.setActive(false);
            userDAO.update(u);
        });
    }
}
