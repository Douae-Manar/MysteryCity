package com.mysterycity.dao;

import com.mysterycity.entity.User;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Optional;

/**
 * ============================================================================
 * UserDAO — Accès aux données de l'entité User.
 * ============================================================================
 * RESPONSABILITÉ : cette classe est PRINCIPALEMENT gérée par le Membre 1
 * (authentification, inscription, admin). Le Membre 2 ne l'utilise qu'en
 * LECTURE pour :
 *   - findById      : récupérer le joueur connecté (depuis l'ID en session)
 *   - updateXp      : incrémenter les XP après une réussite (RG07, BF10)
 *
 * Annotation CDI (cours Partie 5) :
 *   @ApplicationScoped = une seule instance partagée par toute l'application.
 *   Sans état (stateless) car EntityManager est déjà thread-safe et géré par
 *   le conteneur. Cela évite d'instancier un nouveau DAO à chaque requête.
 * ============================================================================
 */
@ApplicationScoped
public class UserDAO extends AbstractDAO {

    /**
     * Recherche un utilisateur par son email (pour login).
     * Utilisée par AuthService (Membre 1).
     */
    public Optional<User> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        try {
            User u = em.createQuery(
                    "SELECT u FROM User u WHERE u.email = :email", User.class)
                    .setParameter("email", email.trim().toLowerCase())
                    .getSingleResult();
            return Optional.of(u);
        } catch (jakarta.persistence.NoResultException e) {
            return Optional.empty();
        }
    }

    /**
     * Recherche un utilisateur par son pseudo (pour vérifier l'unicité
     * du username à l'inscription — méthode fournie par Membre 2 pour que
     * le projet soit testable de bout en bout).
     */
    public Optional<User> findByUsername(String username) {
        if (username == null || username.isBlank()) {
            return Optional.empty();
        }
        try {
            User u = em.createQuery(
                    "SELECT u FROM User u WHERE LOWER(u.username) = :name", User.class)
                    .setParameter("name", username.trim().toLowerCase())
                    .getSingleResult();
            return Optional.of(u);
        } catch (jakarta.persistence.NoResultException e) {
            return Optional.empty();
        }
    }

    /**
     * Recherche un utilisateur par son identifiant Google (connexion OAuth).
     */
    public Optional<User> findByGoogleId(String googleId) {
        if (googleId == null || googleId.isBlank()) {
            return Optional.empty();
        }
        try {
            User u = em.createQuery(
                    "SELECT u FROM User u WHERE u.googleId = :gid", User.class)
                    .setParameter("gid", googleId)
                    .getSingleResult();
            return Optional.of(u);
        } catch (jakarta.persistence.NoResultException e) {
            return Optional.empty();
        }
    }

    /**
     * Recherche un utilisateur par son identifiant Facebook (connexion OAuth).
     */
    public Optional<User> findByFacebookId(String facebookId) {
        if (facebookId == null || facebookId.isBlank()) {
            return Optional.empty();
        }
        try {
            User u = em.createQuery(
                    "SELECT u FROM User u WHERE u.facebookId = :fid", User.class)
                    .setParameter("fid", facebookId)
                    .getSingleResult();
            return Optional.of(u);
        } catch (jakarta.persistence.NoResultException e) {
            return Optional.empty();
        }
    }

    /**
     * Recherche un utilisateur par son ID (utilisé pour recharger le joueur
     * connecté depuis la session — Membre 2).
     */
    public Optional<User> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(em.find(User.class, id));
    }

    /**
     * Persiste un nouvel utilisateur (inscription — Membre 1).
     */
    public User create(User u) {
        em.persist(u);
        // flush() force l'INSERT immédiatement : avec GenerationType.IDENTITY,
        // l'id auto-généré est nécessaire tout de suite (ex : unlockFirst).
        em.flush();
        return u;
    }

    /**
     * Met à jour un utilisateur existant.
     */
    public User update(User u) {
        return em.merge(u);
    }

    /**
     * Persiste un nouvel utilisateur (utilisé pour créer les bots IA).
     */
    public User save(User user) {
        em.persist(user);
        em.flush();
        return user;
    }

    /**
     * Incrémente les XP du joueur (après une réussite — utilisé par le
     * ProgressionService du Membre 2 dans la transaction @Transactional).
     *
     * On modifie l'entité managée et le conteneur flush automatiquement en
     * fin de transaction. Méthode plus simple et plus sûre qu'un UPDATE JPQL.
     */
    public void addXp(Long userId, int xp) {
        findById(userId).ifPresent(u -> u.addXp(xp));
    }

    /**
     * Récupère le total d'XP d'un utilisateur (utilisé pour le classement).
     */
    public int findTotalXp(Long userId) {
        return findById(userId)
                .map(User::getTotalXp)
                .orElse(0);
    }

    /**
     * Vérifie si un utilisateur existe par son pseudo.
     */
    public boolean existsByUsername(String username) {
        return findByUsername(username).isPresent();
    }

    /**
     * Vérifie si un utilisateur existe par son email.
     */
    public boolean existsByEmail(String email) {
        return findByEmail(email).isPresent();
    }

    /**
     * Met à jour la date de dernière connexion.
     */
    public void updateLastLogin(User user) {
        if (user != null) {
            user.setLastLogin(java.time.LocalDateTime.now());
            update(user);
        }
    }

    /**
     * Récupère les N utilisateurs avec le plus d'XP.
     */
    public java.util.List<User> findTopByTotalXp(int limit) {
        return em.createQuery(
                "SELECT u FROM User u ORDER BY u.totalXp DESC", User.class)
                .setMaxResults(limit)
                .getResultList();
    }

    /**
     * Recherche un utilisateur par son pseudo (ancien nom pour compatibilité).
     */
    public Optional<User> rechercherParPseudo(String username) {
        return findByUsername(username);
    }

    /**
     * Recherche des utilisateurs par début de pseudo (pour invitation en room).
     */
    public java.util.List<User> rechercherParPseudoDebut(String debut) {
        if (debut == null || debut.length() < 3) {
            return java.util.Collections.emptyList();
        }
        return em.createQuery(
                "SELECT u FROM User u WHERE LOWER(u.username) LIKE :debut AND u.active = true ORDER BY u.username",
                User.class)
                .setParameter("debut", debut.toLowerCase() + "%")
                .setMaxResults(10)
                .getResultList();
    }

    /**
     * Récupère tous les utilisateurs.
     */
    public java.util.List<User> findAll() {
        return em.createQuery("SELECT u FROM User u", User.class).getResultList();
    }

    /**
     * Supprime un utilisateur par son ID.
     */
    public void deleteById(Long id) {
        findById(id).ifPresent(em::remove);
    }
}
