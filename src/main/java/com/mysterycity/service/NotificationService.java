package com.mysterycity.service;

import com.mysterycity.dao.NotificationDAO;
import com.mysterycity.model.Notification;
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
}
