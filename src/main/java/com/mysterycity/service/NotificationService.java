package com.mysterycity.service;

import com.mysterycity.dao.NotificationDAO;
import com.mysterycity.entity.Notification;
import com.mysterycity.websocket.NotificationWebSocket;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Service CDI pour la gestion des notifications.
 * Contient la logique métier pour créer et gérer les notifications des utilisateurs.
 * Chaque notification créée est aussi poussée en temps réel via WebSocket.
 */
@ApplicationScoped
public class NotificationService {

    @Inject
    private NotificationDAO notificationDAO;

    /**
     * Crée une nouvelle notification pour un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @param type Le type de notification
     * @param title Le titre de la notification
     * @param message Le message de la notification
     * @return La notification créée
     */
    @Transactional
    public Notification createNotification(Long userId, Notification.NotificationType type, String title, String message) {
        com.mysterycity.entity.User user = new com.mysterycity.entity.User();
        user.setId(userId);
        Notification notification = new Notification(user, type, title, message);
        Notification cree = notificationDAO.create(notification);
        diffuserWebSocket(cree);
        return cree;
    }

    /**
     * Crée une notification avec un lien d'action.
     * @param userId L'ID de l'utilisateur
     * @param type Le type de notification
     * @param title Le titre
     * @param message Le message
     * @param actionUrl L'URL de l'action
     * @return La notification créée
     */
    @Transactional
    public Notification createNotificationWithAction(Long userId, Notification.NotificationType type, String title, String message, String actionUrl) {
        com.mysterycity.entity.User user = new com.mysterycity.entity.User();
        user.setId(userId);
        Notification notification = new Notification(user, type, title, message, actionUrl);
        Notification cree = notificationDAO.create(notification);
        diffuserWebSocket(cree);
        return cree;
    }

    /**
     * Pousse la notification au client via /ws/notifications/{userId}.
     */
    private void diffuserWebSocket(Notification n) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("type", "notification");
        payload.put("id", n.getId());
        payload.put("notificationType", n.getType().name());
        payload.put("title", n.getTitle());
        payload.put("message", n.getMessage());
        payload.put("actionUrl", n.getActionUrl());
        payload.put("createdAt", n.getCreatedAt().toString());
        NotificationWebSocket.diffuser(n.getUser().getId(), payload);
    }

    /**
     * Notification de montée de niveau.
     * @param userId L'ID de l'utilisateur
     * @param newLevel Le nouveau niveau
     */
    @Transactional
    public void notifyLevelUp(Long userId, int newLevel) {
        createNotification(userId, Notification.NotificationType.LEVEL_UP,
                "Niveau supérieur atteint !",
                "Félicitations ! Vous êtes maintenant niveau " + newLevel + ".");
    }

    /**
     * Notification de gain d'XP.
     * @param userId L'ID de l'utilisateur
     * @param xpGained L'XP gagnée
     */
    @Transactional
    public void notifyXpGained(Long userId, int xpGained) {
        createNotification(userId, Notification.NotificationType.XP_GAINED,
                "+" + xpGained + " XP",
                "Vous avez gagné " + xpGained + " points d'expérience.");
    }

    /**
     * Notification de déblocage de lieu.
     * @param userId L'ID de l'utilisateur
     * @param location Le lieu débloqué
     */
    @Transactional
    public void notifyLocationUnlocked(Long userId, String location) {
        createNotification(userId, Notification.NotificationType.LOCATION_UNLOCKED,
                "Nouveau lieu débloqué !",
                "Vous pouvez maintenant explorer " + location + ".");
    }

    /**
     * Notification de défi complété.
     * @param userId L'ID de l'utilisateur
     * @param challengeName Le nom du défi
     */
    @Transactional
    public void notifyChallengeCompleted(Long userId, String challengeName) {
        createNotification(userId, Notification.NotificationType.CHALLENGE_COMPLETED,
                "Défi complété !",
                "Vous avez réussi le défi : " + challengeName);
    }

    /**
     * Notification d'invitation à un jeu.
     * @param userId L'ID de l'utilisateur
     * @param inviterName Le nom de l'invitant
     * @param sessionCode Le code de la session
     */
    @Transactional
    public void notifyGameInvitation(Long userId, String inviterName, String sessionCode) {
        createNotificationWithAction(userId, Notification.NotificationType.GAME_INVITATION,
                "Invitation de jeu",
                inviterName + " vous a invité à rejoindre une partie.",
                "/join/" + sessionCode);
    }

    /**
     * Notification de début de jeu.
     * @param userId L'ID de l'utilisateur
     * @param gameType Le type de jeu
     */
    @Transactional
    public void notifyGameStarted(Long userId, String gameType) {
        createNotification(userId, Notification.NotificationType.GAME_STARTED,
                "Le jeu commence !",
                "La partie de " + gameType + " va commencer.");
    }

    /**
     * Notification de fin de jeu.
     * @param userId L'ID de l'utilisateur
     * @param result Le résultat
     */
    @Transactional
    public void notifyGameCompleted(Long userId, String result) {
        createNotification(userId, Notification.NotificationType.GAME_COMPLETED,
                "Partie terminée",
                "La partie est terminée. Résultat : " + result);
    }

    /**
     * Retourne toutes les notifications d'un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @return Liste des notifications
     */
    public List<Notification> getUserNotifications(Long userId) {
        return notificationDAO.findByUser(userId);
    }

    /**
     * Retourne les notifications non lues d'un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @return Liste des notifications non lues
     */
    public List<Notification> getUnreadNotifications(Long userId) {
        return notificationDAO.findUnreadByUser(userId);
    }

    /**
     * Compte les notifications non lues d'un utilisateur.
     * @param userId L'ID de l'utilisateur
     * @return Le nombre de notifications non lues
     */
    public long countUnreadNotifications(Long userId) {
        return notificationDAO.countUnreadByUser(userId);
    }

    /**
     * Marque une notification comme lue.
     * @param notificationId L'ID de la notification
     */
    @Transactional
    public void markAsRead(Long notificationId) {
        Optional<Notification> notification = notificationDAO.findById(notificationId);
        notification.ifPresent(n -> {
            n.markAsRead();
            notificationDAO.update(n);
        });
    }

    /**
     * Marque toutes les notifications d'un utilisateur comme lues.
     * @param userId L'ID de l'utilisateur
     */
    @Transactional
    public void markAllAsRead(Long userId) {
        notificationDAO.markAllAsRead(userId);
    }

    /**
     * Supprime une notification.
     * @param notificationId L'ID de la notification
     */
    @Transactional
    public void deleteNotification(Long notificationId) {
        notificationDAO.deleteById(notificationId);
    }
}
