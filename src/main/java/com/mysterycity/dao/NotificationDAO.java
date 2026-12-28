package com.mysterycity.dao;

import com.mysterycity.entity.Notification;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.*;

@ApplicationScoped
public class NotificationDAO extends GenericDAO<Notification> {

    public NotificationDAO() {
        super(Notification.class);
    }

    // Notifications actives
    public List<Notification> findActive() {
        List<Notification> all = em.createQuery(
                "SELECT n FROM Notification n WHERE "
                + "n.type = :adminMsg "
                + "OR (n.type = :system AND n.user.role = :adminRole) "
                + "ORDER BY n.createdAt DESC",
                Notification.class)
                .setParameter("adminMsg", Notification.NotificationType.ADMIN_MESSAGE)
                .setParameter("system", Notification.NotificationType.SYSTEM)
                .setParameter("adminRole", com.mysterycity.entity.User.UserRole.ADMIN)
                .setMaxResults(500)
                .getResultList();

        // Regroupe par titre+message
        Map<String, Notification> groupes = new LinkedHashMap<>();
        Map<String, Integer> compteurs = new HashMap<>();

        for (Notification n : all) {
            String cle = n.getTitle() + "|" + (n.getMessage() != null ? n.getMessage() : "");
            if (!groupes.containsKey(cle)) {
                groupes.put(cle, n);
                compteurs.put(cle, 1);
            } else {
                compteurs.merge(cle, 1, Integer::sum);
            }
        }

        List<Notification> result = new ArrayList<>();
        Set<String>clesVues = new HashSet<>();

        for (Notification n : all) {
            String cle = n.getTitle() + "|" + (n.getMessage() != null ? n.getMessage() : "");
            if (!clesVues.contains(cle)) {
                clesVues.add(cle);
                result.add(groupes.get(cle));
            }
        }

        return result.stream().limit(100).toList();
    }

    // Supprime
    public void delete(Long id) {
        findById(id).ifPresent(em::remove);
    }

    // Non lues utilisateur
    public List<Notification> findUnreadByUser(Long userId) {
        return em.createQuery(
                "SELECT n FROM Notification n WHERE n.user.id = :uid AND n.isRead = false " +
                "ORDER BY n.createdAt DESC", Notification.class)
                .setParameter("uid", userId)
.setMaxResults(100) // Borne mémoire
                .getResultList();
    }

    // Toutes utilisateur
    public List<Notification> findAllByUser(Long userId) {
        return em.createQuery(
                "SELECT n FROM Notification n WHERE n.user.id = :uid " +
                "ORDER BY n.isRead ASC, n.createdAt DESC", Notification.class)
                .setParameter("uid", userId)
                .setMaxResults(200)
                .getResultList();
    }

    // Compte non lues
    public long countUnreadByUser(Long userId) {
        return em.createQuery(
                "SELECT COUNT(n) FROM Notification n WHERE n.user.id = :uid AND n.isRead = false",
                Long.class)
                .setParameter("uid", userId)
                .getSingleResult();
    }

    // Marque tout lu
    public int markAllRead(Long userId) {
        return em.createQuery(
                "UPDATE Notification n SET n.isRead = true, n.readAt = :now " +
                "WHERE n.user.id = :uid AND n.isRead = false")
                .setParameter("uid", userId)
                .setParameter("now", java.time.LocalDateTime.now())
                .executeUpdate();
    }

    // Supprime toutes
    public int deleteAllByUser(Long userId) {
        return em.createQuery(
                "DELETE FROM Notification n WHERE n.user.id = :uid")
                .setParameter("uid", userId)
                .executeUpdate();
    }

    // Supprime lues
    public int deleteReadByUser(Long userId) {
        return em.createQuery(
                "DELETE FROM Notification n WHERE n.user.id = :uid AND n.isRead = true")
                .setParameter("uid", userId)
                .executeUpdate();
    }

    // Déjà invité en salle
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

    // Invitations de la salle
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

