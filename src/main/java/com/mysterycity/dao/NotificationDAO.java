package com.mysterycity.dao;

import com.mysterycity.entity.Notification;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

/**
 * NotificationDAO — Accès aux notifications système
 */
@ApplicationScoped
public class NotificationDAO extends GenericDAO<Notification> {

    public NotificationDAO() {
        super(Notification.class);
    }

    /**
     * Renvoie les notifications les plus récentes (page admin /notifications).
     */
    public List<Notification> findActive() {
        return em.createQuery(
                "SELECT n FROM Notification n ORDER BY n.createdAt DESC",
                Notification.class)
                .setMaxResults(100)
                .getResultList();
    }

    /**
     * Supprime une notification
     */
    public void delete(Long id) {
        findById(id).ifPresent(em::remove);
    }

    /** Notifications non lues d'un utilisateur (cloche du frontend). */
    public List<Notification> findUnreadByUser(Long userId) {
        return em.createQuery(
                "SELECT n FROM Notification n WHERE n.user.id = :uid AND n.isRead = false " +
                "ORDER BY n.createdAt DESC", Notification.class)
                .setParameter("uid", userId)
                .setMaxResults(100) // m16 : borne mémoire
                .getResultList();
    }

    /** Marque toutes les notifications d'un utilisateur comme lues. */
    public int markAllRead(Long userId) {
        List<Notification> nonLues = findUnreadByUser(userId);
        nonLues.forEach(Notification::markAsRead);
        return nonLues.size();
    }

    /** Vrai si une invitation GAME_INVITATION existe déjà pour cette salle. */
    public boolean dejaInvitePourRoom(Long userId, String roomName) {
        Long count = em.createQuery(
                "SELECT COUNT(n) FROM Notification n " +
                "WHERE n.user.id = :uid AND n.type = :type AND n.actionUrl = :url",
                Long.class)
                .setParameter("uid", userId)
                .setParameter("type", Notification.NotificationType.GAME_INVITATION)
                .setParameter("url", "/rooms/" + roomName)
                .getSingleResult();
        return count != null && count > 0;
    }

    /** Nombre d'invitations envoyées pour une salle (limite anti-spam). */
    public int compterInvitationsRoom(String roomName) {
        Long count = em.createQuery(
                "SELECT COUNT(n) FROM Notification n " +
                "WHERE n.type = :type AND n.actionUrl = :url",
                Long.class)
                .setParameter("type", Notification.NotificationType.GAME_INVITATION)
                .setParameter("url", "/rooms/" + roomName)
                .getSingleResult();
        return count != null ? count.intValue() : 0;
    }
}
