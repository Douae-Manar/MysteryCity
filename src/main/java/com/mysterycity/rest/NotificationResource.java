package com.mysterycity.rest;

import com.mysterycity.entity.Notification;
import com.mysterycity.service.NotificationService;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;

import java.util.List;

/**
 * NotificationResource — API REST pour les notifications
 * URL : GET /api/notifications
 */
@Path("/notifications")
public class NotificationResource {

    @Inject
    private NotificationService notificationService;

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public List<Notification> getActiveNotifications() {
        return notificationService.getActiveNotifications();
    }
}
