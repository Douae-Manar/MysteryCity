package com.mysterycity.dao;

import com.mysterycity.entity.Notification;
import jakarta.enterprise.context.ApplicationScoped;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * NotificationDAO — Accès aux notifications système
 */
@ApplicationScoped
public class NotificationDAO extends AbstractDAO {

    /**
     * Renvoie toutes les notifications actives et non expirées
     */
    public List<Notification> findActive() {
        return em.createQuery(
                "SELECT n FROM Notification n " +
                "WHERE n.active = true " +
                "AND (n.expiresAt IS NULL OR n.expiresAt > :now) " +
                "ORDER BY n.createdAt DESC",
                Notification.class)
                .setParameter("now", LocalDateTime.now())
                .getResultList();
    }

    /**
     * Renvoie une notification par son ID
     */
    public Optional<Notification> findById(Long id) {
        if (id == null) return Optional.empty();
        return Optional.ofNullable(em.find(Notification.class, id));
    }

    /**
     * Crée une nouvelle notification (pour l'admin)
     */
    public Notification create(Notification notification) {
        em.persist(notification);
        em.flush();
        return notification;
    }

    /**
     * Met à jour une notification
     */
    public Notification update(Notification notification) {
        return em.merge(notification);
    }

    /**
     * Supprime une notification
     */
    public void delete(Long id) {
        findById(id).ifPresent(em::remove);
    }

    // Méthodes pour compatibilité avec model/
    public boolean dejaInvitePourRoom(Long userId, String roomName) {
        // TODO: implémenter si nécessaire
        return false;
    }

    public int compterInvitationsRoom(String roomName) {
        // TODO: implémenter si nécessaire
        return 0;
    }
}
