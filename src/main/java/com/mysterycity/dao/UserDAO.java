package com.mysterycity.dao;

import com.mysterycity.entity.User;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.NoResultException;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour l'entité User.
 * Gère les opérations de persistance pour les utilisateurs.
 * Annoté avec @ApplicationScoped pour être une instance unique pour toute l'application.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class UserDAO extends GenericDAO<User> {

    /**
     * Constructeur par défaut requis pour EJB.
     */
    public UserDAO() {
        super(User.class);
    }

    /**
     * Trouve un utilisateur par son nom d'utilisateur.
     * @param username Le nom d'utilisateur
     * @return Optional contenant l'utilisateur si trouvé
     */
    public Optional<User> findByUsername(String username) {
        try {
            User user = em.createNamedQuery("User.findByUsername", User.class)
                    .setParameter("username", username)
                    .getSingleResult();
            return Optional.of(user);
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    /**
     * Trouve un utilisateur par son email.
     * @param email L'email de l'utilisateur
     * @return Optional contenant l'utilisateur si trouvé
     */
    public Optional<User> findByEmail(String email) {
        try {
            User user = em.createNamedQuery("User.findByEmail", User.class)
                    .setParameter("email", email)
                    .getSingleResult();
            return Optional.of(user);
        } catch (NoResultException e) {
            return Optional.empty();
        }
    }

    /**
     * Retourne le classement des utilisateurs par XP (ordre décroissant).
     * @param limit Nombre maximum de résultats
     * @return Liste des utilisateurs classés par XP
     */
    public List<User> findTopByTotalXp(int limit) {
        return em.createNamedQuery("User.findTopByTotalXp", User.class)
                .setMaxResults(limit)
                .getResultList();
    }

    /**
     * Vérifie si un nom d'utilisateur existe déjà.
     * @param username Le nom d'utilisateur à vérifier
     * @return true si le nom d'utilisateur existe
     */
    public boolean existsByUsername(String username) {
        return findByUsername(username).isPresent();
    }

    /**
     * Vérifie si un email existe déjà.
     * @param email L'email à vérifier
     * @return true si l'email existe
     */
    public boolean existsByEmail(String email) {
        return findByEmail(email).isPresent();
    }

    /**
     * Recherche des utilisateurs par début de pseudo (pour l'invitation en room).
     * @param debut Début du pseudo à rechercher
     * @return Liste des utilisateurs correspondants (max 10)
     */
    public List<User> rechercherParPseudo(String debut) {
        return em.createQuery(
                "SELECT u FROM User u WHERE LOWER(u.username) LIKE LOWER(:debut) " +
                "AND u.active = true ORDER BY u.username", User.class)
                .setParameter("debut", debut + "%")
                .setMaxResults(10)
                .getResultList();
    }

    /**
     * Met à jour la date de dernière connexion d'un utilisateur.
     * @param user L'utilisateur à mettre à jour
     */
    public void updateLastLogin(User user) {
        user.setLastLogin(java.time.LocalDateTime.now());
        em.merge(user);
    }
}
