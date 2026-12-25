package com.mysterycity.dao;

import com.mysterycity.entity.Notification;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.*;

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
     * Pour les notifications ADMIN_MESSAGE identiques (même titre+message),
     * on ne retourne qu'une seule version avec le nombre de destinataires.
     */
    public List<Notification> findActive() {
        List<Notification> all = em.createQuery(
                "SELECT n FROM Notification n ORDER BY n.createdAt DESC",
                Notification.class)
                .setMaxResults(500)
                .getResultList();

        // Grouper les notifications ADMIN_MESSAGE par titre+message
        Map<String, Notification> groupes = new LinkedHashMap<>();
        Map<String, Integer> compteurs = new HashMap<>();

        for (Notification n : all) {
            if (n.getType() == Notification.NotificationType.ADMIN_MESSAGE) {
                String cle = n.getTitle() + "|" + (n.getMessage() != null ? n.getMessage() : "");
                if (!groupes.containsKey(cle)) {
                    groupes.put(cle, n);
                    compteurs.put(cle, 1);
                } else {
                    compteurs.merge(cle, 1, Integer::sum);
                }
            }
        }

        // Retourner les notifications groupées + les autres types
        List<Notification> result = new ArrayList<>();
        Set<String>clesVues = new HashSet<>();

        for (Notification n : all) {
            if (n.getType() == Notification.NotificationType.ADMIN_MESSAGE) {
                String cle = n.getTitle() + "|" + (n.getMessage() != null ? n.getMessage() : "");
                if (!clesVues.contains(cle)) {
                    clesVues.add(cle);
                    result.add(groupes.get(cle));
                }
            } else {
                result.add(n);
            }
        }

        return result.stream().limit(100).toList();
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

    /** Toutes les notifications d'un utilisateur, lues et non lues (page /notifications). */
    public List<Notification> findAllByUser(Long userId) {
        return em.createQuery(
                "SELECT n FROM Notification n WHERE n.user.id = :uid " +
                "ORDER BY n.isRead ASC, n.createdAt DESC", Notification.class)
                .setParameter("uid", userId)
                .setMaxResults(200)
                .getResultList();
    }

    /** Nombre de notifications non lues d'un utilisateur (badge cloche). */
    public long countUnreadByUser(Long userId) {
        return em.createQuery(
                "SELECT COUNT(n) FROM Notification n WHERE n.user.id = :uid AND n.isRead = false",
                Long.class)
                .setParameter("uid", userId)
                .getSingleResult();
    }

    /**
     * Marque TOUTES les notifications d'un utilisateur comme lues.
     * UPDATE en masse : findUnreadByUser est borné à 100 — charger les
     * entités ne marquerait que les 100 plus récentes.
     */
    public int markAllRead(Long userId) {
        return em.createQuery(
                "UPDATE Notification n SET n.isRead = true, n.readAt = :now " +
                "WHERE n.user.id = :uid AND n.isRead = false")
                .setParameter("uid", userId)
                .setParameter("now", java.time.LocalDateTime.now())
                .executeUpdate();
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
