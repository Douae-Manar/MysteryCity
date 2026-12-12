package com.mysterycity.service;

import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.User;
import com.mysterycity.util.PasswordUtil;
import com.mysterycity.websocket.LeaderboardWebSocket;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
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

    /**
     * Connexion OAuth Google : retrouve l'utilisateur par email, sinon le crée.
     * Le mot de passe est un hash aléatoire inutilisable (pas de login classique).
     * @param email Email vérifié du compte Google
     * @param providerId "sub" Google (identifiant stable du compte)
     * @return L'utilisateur connecté ou créé
     */
    @Transactional
    public User authentifierOuCreerOAuth(String email, String providerId) {
        Optional<User> existant = userDAO.findByEmail(email);
        if (existant.isPresent()) {
            User u = existant.get();
            if (!Boolean.TRUE.equals(u.getActive())) {
                throw new IllegalStateException("compte_desactive");
            }
            u.setProvider("GOOGLE");
            u.setProviderId(providerId);
            return userDAO.update(u);
        }

        // Username dérivé de l'email, rendu unique si nécessaire
        String base = email.contains("@") ? email.substring(0, email.indexOf('@')) : "joueur";
        base = base.replaceAll("[^a-zA-Z0-9_]", "").toLowerCase();
        if (base.isBlank()) base = "joueur";
        String username = base;
        int suffixe = 1;
        while (userDAO.existsByUsername(username)) {
            username = base + (++suffixe);
        }

        User user = new User(username, email, passwordUtil.hash(java.util.UUID.randomUUID().toString()));
        user.setProvider("GOOGLE");
        user.setProviderId(providerId);
        return userDAO.create(user);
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
