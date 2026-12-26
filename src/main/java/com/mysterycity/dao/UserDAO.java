package com.mysterycity.dao;

import com.mysterycity.entity.User;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.Optional;

@ApplicationScoped
public class UserDAO extends GenericDAO<User> {

    public UserDAO() {
        super(User.class);
    }

    // Recherche par email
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

    // Recherche par pseudo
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

    // Recherche par Google ID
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

    // Recherche par Facebook ID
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

    // Recherche par fournisseur et fournisseur ID
    public Optional<User> findByProviderAndProviderId(String provider, String providerId) {
        if (provider == null || providerId == null || providerId.isBlank()) {
            return Optional.empty();
        }
        try {
            User u = em.createQuery(
                    "SELECT u FROM User u WHERE u.provider = :p AND u.providerId = :pid", User.class)
                    .setParameter("p", provider)
                    .setParameter("pid", providerId)
                    .getSingleResult();
            return Optional.of(u);
        } catch (jakarta.persistence.NoResultException e) {
            return Optional.empty();
        }
    }

    // Ajoute de l'XP
    public void addXp(Long userId, int xp) {
        findById(userId).ifPresent(u -> u.addXp(xp));
    }

    // XP total
    public int findTotalXp(Long userId) {
        return findById(userId)
                .map(User::getTotalXp)
                .orElse(0);
    }

    // Vérifie existence de pseudo
    public boolean existsByUsername(String username) {
        return findByUsername(username).isPresent();
    }

    // Vérifie existence de email
    public boolean existsByEmail(String email) {
        return findByEmail(email).isPresent();
    }

    // Met à jour dernière connexion
    public void updateLastLogin(User user) {
        if (user != null) {
            user.setLastLogin(java.time.LocalDateTime.now());
            update(user);
        }
    }

    // Utilisateurs actifs
    public long countActifs() {
        return em.createQuery(
                "SELECT COUNT(u) FROM User u WHERE u.active = true", Long.class)
                .getSingleResult();
    }

    // Liste des actifs
    public java.util.List<User> findAllActifs() {
        return em.createQuery(
                "SELECT u FROM User u WHERE u.active = :act ORDER BY u.id", User.class)
                .setParameter("act", true)
                .getResultList();
    }

    // Admins actifs
    public long countAdminsActifs() {
        return em.createQuery(
                "SELECT COUNT(u) FROM User u WHERE u.role = :role AND u.active = true", Long.class)
                .setParameter("role", User.UserRole.ADMIN)
                .getSingleResult();
    }

    // Top joueurs XP
    public java.util.List<User> findTopByTotalXp(int limit) {
        return em.createQuery(
                "SELECT u FROM User u WHERE u.active = true ORDER BY u.totalXp DESC", User.class)
                .setMaxResults(limit)
                .getResultList();
    }

    // Recherche par pseudo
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

}
