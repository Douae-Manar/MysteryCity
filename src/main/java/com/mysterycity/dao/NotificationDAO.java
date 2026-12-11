package com.mysterycity.dao;

import com.mysterycity.entity.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.List;
import java.util.Optional;

/**
 * DAO pour l'entité Notification.
 * Gère les opérations de persistance pour les notifications des utilisateurs.
 */
@ApplicationScoped
@jakarta.transaction.Transactional
public class NotificationDAO extends GenericDAO<Notification> {

    public NotificationDAO() {
        super(Notification.class);
    }

    /**
     * Trouve une notification par son ID.
     * @param id L'ID de la notification
     * @return Optional contenant la notification si trouvée
     */
    public Optional<Notification> findById(Long id) {
        return Optional.ofNullable(em.find(Notification.class, id));
    }

    /**
     * Trouve toutes les notifications d'un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @return Liste des notifications de l'utilisateur
     */
    public List<Notification> findByUser(Long userId) {
        return em.createNamedQuery("Notification.findByUser", Notification.class)
                .setParameter("userId", userId)
                .getResultList();
    }

    /**
     * Trouve toutes les notifications d'un type spécifique.
     * @param type Le type de notification
     * @return Liste des notifications de ce type
     */
    public List<Notification> findByType(Notification.NotificationType type) {
        return em.createNamedQuery("Notification.findByType", Notification.class)
                .setParameter("type", type)
                .getResultList();
    }

    /**
     * Retourne les notifications non lues d'un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @return Liste des notifications non lues
     */
    public List<Notification> findUnreadByUser(Long userId) {
        return em.createNamedQuery("Notification.findUnreadByUser", Notification.class)
                .setParameter("userId", userId)
                .getResultList();
    }

    /**
     * Compte le nombre de notifications non lues d'un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @return Le nombre de notifications non lues
     */
    public long countUnreadByUser(Long userId) {
        return em.createQuery(
                "SELECT COUNT(n) FROM Notification n WHERE n.user.id = :userId AND n.isRead = false", Long.class)
                .setParameter("userId", userId)
                .getSingleResult();
    }

    /**
     * Vérifie si un utilisateur a déjà reçu une invitation pour une room.
     * @param userId ID de l'utilisateur invité
     * @param code Code de la room
     * @return true si une invitation GAME_INVITATION existe pour ce code
     */
    public boolean dejaInvitePourRoom(Long userId, String code) {
        Long count = em.createQuery(
                "SELECT COUNT(n) FROM Notification n WHERE n.user.id = :userId " +
                "AND n.type = 'GAME_INVITATION' AND n.actionUrl = :url", Long.class)
                .setParameter("userId", userId)
                .setParameter("url", "/join/" + code)
                .getSingleResult();
        return count != null && count > 0;
    }

    /**
     * Compte les invitations envoyées pour une room (limite de 20).
     * @param code Code de la room
     * @return Nombre d'invitations GAME_INVITATION pour ce code
     */
    public long compterInvitationsRoom(String code) {
        return em.createQuery(
                "SELECT COUNT(n) FROM Notification n WHERE n.type = 'GAME_INVITATION' " +
                "AND n.actionUrl = :url", Long.class)
                .setParameter("url", "/join/" + code)
                .getSingleResult();
    }

    /**
     * Marque toutes les notifications d'un utilisateur comme lues.
     * @param userId L'ID de l'utilisateur
     */
    public void markAllAsRead(Long userId) {
        em.createQuery(
                "UPDATE Notification n SET n.isRead = true, n.readAt = CURRENT_TIMESTAMP WHERE n.user.id = :userId AND n.isRead = false")
                .setParameter("userId", userId)
                .executeUpdate();
    }
}
