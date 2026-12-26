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

/**
 * NotificationService — Service pour gérer les notifications système.
 * Chaque notification est persistée en base ET poussée en temps réel
 * via WebSocket (/ws/notifications/{userId}) si le joueur est connecté.
 */
@ApplicationScoped
public class NotificationService {

    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Inject
    private NotificationDAO notificationDAO;

    @Inject
    private UserDAO userDAO;

    /**
     * Renvoie les notifications les plus récentes (page admin /notifications).
     */
    public List<Notification> getActiveNotifications() {
        return notificationDAO.findActive();
    }

    /**
     * Crée une nouvelle notification (pour l'admin).
     */
    @Transactional
    public Notification createNotification(Notification notification) {
        Notification n = notificationDAO.create(notification);
        diffuser(n);
        return n;
    }

    /**
     * Met à jour une notification.
     */
    @Transactional
    public Notification updateNotification(Notification notification) {
        return notificationDAO.update(notification);
    }

    /**
     * Supprime une notification.
     */
    @Transactional
    public void deleteNotification(Long id) {
        notificationDAO.delete(id);
    }

    // ==================================================================
    // Notifications métier — persistées + diffusées en temps réel.
    // ==================================================================

    @Transactional
    public void notifyXpGained(Long userId, int xp) {
        envoyer(userId, Notification.NotificationType.XP_GAINED,
                "+" + xp + " XP", "Vous avez gagné " + xp + " points d'expérience.", null);
    }

    @Transactional
    public void notifyChallengeCompleted(Long userId, String challengeName) {
        envoyer(userId, Notification.NotificationType.CHALLENGE_COMPLETED,
                "Défi réussi", "Bravo ! Vous avez terminé : " + challengeName + ".", "/challenges");
    }

    @Transactional
    public void notifyLevelUp(Long userId, int newLevel) {
        envoyer(userId, Notification.NotificationType.LEVEL_UP,
                "Niveau " + newLevel + " atteint !", "Félicitations, vous passez au niveau " + newLevel + ".", "/profile");
    }

    @Transactional
    public void notifyLevelUp(Long userId, Integer newLevel) {
        notifyLevelUp(userId, newLevel != null ? newLevel : 0);
    }

    @Transactional
    public void notifyGameStarted(Long userId, String gameName) {
        envoyer(userId, Notification.NotificationType.GAME_STARTED,
                "Partie lancée", "Le jeu " + gameName + " a démarré.", null);
    }

    @Transactional
    public void notifyGameCompleted(Long userId, String gameName) {
        envoyer(userId, Notification.NotificationType.GAME_COMPLETED,
                "Partie terminée", "Le jeu " + gameName + " est terminé.", "/result");
    }

    @Transactional
    public void notifyLocationUnlocked(Long userId, String locationName) {
        envoyer(userId, Notification.NotificationType.LOCATION_UNLOCKED,
                "Nouvelle zone débloquée", "Vous pouvez explorer : " + locationName + ".", "/home");
    }

    @Transactional
    public void notifyGameInvitation(Long userId, String gameName, String roomName) {
        envoyer(userId, Notification.NotificationType.GAME_INVITATION,
                "Invitation à jouer", gameName + " vous invite dans la salle " + roomName + ".",
                "/rooms/" + roomName);
    }

    /**
     * Message de l'administrateur (ADMIN_MESSAGE) — annonce ciblée ou
     * broadcast. Persisté + poussé en WS comme les notifications métier.
     * À réserver aux annonces publiées depuis l'espace admin.
     */
    @Transactional
    public void notifyAdminMessage(User user, String title, String message, String actionUrl) {
        Notification n = new Notification(user, Notification.NotificationType.ADMIN_MESSAGE, title);
        n.setMessage(message);
        n.setActionUrl(actionUrl);
        notificationDAO.create(n);
        diffuser(n);
    }

    /**
     * Notification automatique du système (SYSTEM) — nouvelles du contenu,
     * progression au classement, alertes admin. Persistée + poussée en WS
     * mais exclue de l'onglet Annonces admin (réservé à ADMIN_MESSAGE).
     */
    @Transactional
    public void notifySystem(User user, String title, String message, String actionUrl) {
        Notification n = new Notification(user, Notification.NotificationType.SYSTEM, title);
        n.setMessage(message);
        n.setActionUrl(actionUrl);
        notificationDAO.create(n);
        diffuser(n);
    }

    /**
     * Notification de bienvenue — envoyée une fois à la création du compte
     * (inscription locale ou OAuth Google/Facebook). Persistée + poussée
     * en WS comme les autres notifications métier.
     */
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

    // ==================================================================
    // Interne
    // ==================================================================

    /** Crée la notification en base pour l'utilisateur puis la pousse en WS. */
    private void envoyer(Long userId, Notification.NotificationType type,
                         String title, String message, String actionUrl) {
        userDAO.findById(userId).ifPresent(u -> {
            Notification n = new Notification(u, type, title, message, actionUrl);
            notificationDAO.create(n);
            diffuser(n);
        });
    }

    /** Construit le payload JSON et le diffuse sur les onglets connectés. */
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
