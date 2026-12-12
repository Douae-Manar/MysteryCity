package com.mysterycity.service;

import com.mysterycity.dao.NotificationDAO;
import com.mysterycity.entity.Notification;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;

/**
 * NotificationService — Service pour gérer les notifications système
 */
@ApplicationScoped
public class NotificationService {

    @Inject
    private NotificationDAO notificationDAO;

    /**
     * Renvoie toutes les notifications actives et non expirées
     */
    public List<Notification> getActiveNotifications() {
        return notificationDAO.findActive();
    }

    /**
     * Crée une nouvelle notification (pour l'admin)
     */
    @Transactional
    public Notification createNotification(Notification notification) {
        return notificationDAO.create(notification);
    }

    /**
     * Met à jour une notification
     */
    @Transactional
    public Notification updateNotification(Notification notification) {
        return notificationDAO.update(notification);
    }

    /**
     * Supprime une notification
     */
    @Transactional
    public void deleteNotification(Long id) {
        notificationDAO.delete(id);
    }

    // Méthodes pour compatibilité avec model/
    @Transactional
    public void notifyXpGained(Long userId, int xp) {
        // TODO: implémenter si nécessaire
    }

    @Transactional
    public void notifyChallengeCompleted(Long userId, String challengeName) {
        // TODO: implémenter si nécessaire
    }

    @Transactional
    public void notifyLevelUp(Long userId, int newLevel) {
        // TODO: implémenter si nécessaire
    }

    @Transactional
    public void notifyLevelUp(Long userId, Integer newLevel) {
        notifyLevelUp(userId, newLevel != null ? newLevel : 0);
    }

    @Transactional
    public void notifyGameStarted(Long userId, String gameName) {
        // TODO: implémenter si nécessaire
    }

    @Transactional
    public void notifyGameCompleted(Long userId, String gameName) {
        // TODO: implémenter si nécessaire
    }

    @Transactional
    public void notifyLocationUnlocked(Long userId, String locationName) {
        // TODO: implémenter si nécessaire
    }

    @Transactional
    public void notifyGameInvitation(Long userId, String gameName, String roomName) {
        // TODO: implémenter si nécessaire
    }
}
