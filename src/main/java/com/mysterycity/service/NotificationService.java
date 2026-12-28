package com.mysterycity.service;

import com.mysterycity.dao.NotificationDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.Notification;
import com.mysterycity.entity.User;
import com.mysterycity.websocket.NotificationWebSocket;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@ApplicationScoped
public class NotificationService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Inject
    private NotificationDAO notificationDAO;

    @Inject
    private UserDAO userDAO;

    // Retourne actifs notifications
    public List<Notification> getActiveNotifications() {
        return notificationDAO.findActive();
    }

    // Crée notification
    @Transactional
    public Notification createNotification(Notification notification) {
        Notification n = notificationDAO.create(notification);
        diffuser(n);
        return n;
    }

    // Met à jour notification
    @Transactional
    public Notification updateNotification(Notification notification) {
        return notificationDAO.update(notification);
    }

    // Supprime notification
    @Transactional
    public void deleteNotification(Long id) {
        notificationDAO.delete(id);
    }

    // Notifications métier

    @Transactional
    public void notifyXpGained(Long userId, int xp) {
        envoyer(userId, Notification.NotificationType.XP_GAINED,
                "+" + xp + " XP", "Vous avez gagné " + xp + " points d'expérience.", null);
    }

    // Notifie défi terminé
    @Transactional
    public void notifyChallengeCompleted(Long userId, String challengeName) {
        envoyer(userId, Notification.NotificationType.CHALLENGE_COMPLETED,
                "Défi réussi", "Bravo ! Vous avez terminé : " + challengeName + ".", "/challenges");
    }

    // Notifie niveau supérieur
    @Transactional
    public void notifyLevelUp(Long userId, int newLevel) {
        envoyer(userId, Notification.NotificationType.LEVEL_UP,
                "Niveau " + newLevel + " atteint !", "Félicitations, vous passez au niveau " + newLevel + ".", "/profile");
    }

    // Notifie niveau supérieur
    @Transactional
    public void notifyLevelUp(Long userId, Integer newLevel) {
        notifyLevelUp(userId, newLevel != null ? newLevel : 0);
    }

    // Notifie jeu démarré
    @Transactional
    public void notifyGameStarted(Long userId, String gameName) {
        envoyer(userId, Notification.NotificationType.GAME_STARTED,
                "Partie lancée", "Le jeu " + gameName + " a démarré.", null);
    }

    // Notifie jeu terminé
    @Transactional
    public void notifyGameCompleted(Long userId, String gameName) {
        envoyer(userId, Notification.NotificationType.GAME_COMPLETED,
                "Partie terminée", "Le jeu " + gameName + " est terminé.", "/result");
    }

    // Notifie lieu débloqué
    @Transactional
    public void notifyLocationUnlocked(Long userId, String locationName) {
        envoyer(userId, Notification.NotificationType.LOCATION_UNLOCKED,
                "Nouvelle zone débloquée", "Vous pouvez explorer : " + locationName + ".", "/home");
    }

    // Notifie jeu invitation
    @Transactional
    public void notifyGameInvitation(Long userId, String gameName, String roomName) {
        envoyer(userId, Notification.NotificationType.GAME_INVITATION,
                "Invitation à jouer", gameName + " vous invite dans la salle " + roomName + ".",
                "/rooms/" + roomName);
    }

    // Notifie admin message
    @Transactional
    public void notifyAdminMessage(User user, String title, String message, String actionUrl) {
        Notification n = new Notification(user, Notification.NotificationType.ADMIN_MESSAGE, title);
        n.setMessage(message);
        n.setActionUrl(actionUrl);
        notificationDAO.create(n);
        diffuser(n);
    }

    // Notifie système
    @Transactional
    public void notifySystem(User user, String title, String message, String actionUrl) {
        Notification n = new Notification(user, Notification.NotificationType.SYSTEM, title);
        n.setMessage(message);
        n.setActionUrl(actionUrl);
        notificationDAO.create(n);
        diffuser(n);
    }

    // Notifie bienvenue
    @Transactional
    public void notifyWelcome(User user) {
        if (user == null || user.getId() == null) return;
        Notification n = new Notification(user, Notification.NotificationType.WELCOME,
                "Bienvenue à Mystery City !");
        n.setMessage("Ton compte est prêt. Explore la ville et commence par la Bibliothèque — "
                + "chaque niveau terminé débloque le suivant.");
        n.setActionUrl("/city");
        notificationDAO.create(n);
        diffuser(n);
    }

    // Interne

    private void envoyer(Long userId, Notification.NotificationType type,
                         String title, String message, String actionUrl) {
        userDAO.findById(userId).ifPresent(u -> {
            Notification n = new Notification(u, type, title, message, actionUrl);
            notificationDAO.create(n);
            diffuser(n);
        });
    }

    // Diffuse la notification
    private void diffuser(Notification n) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("id", n.getId());
        payload.put("type", n.getType().name());
        payload.put("title", n.getTitle());
        payload.put("message", n.getMessage());
        payload.put("actionUrl", n.getActionUrl());
        payload.put("isRead", n.getIsRead());
        payload.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().format(FMT) : null);
        NotificationWebSocket.diffuser(n.getUser().getId(), payload);
    }
}

