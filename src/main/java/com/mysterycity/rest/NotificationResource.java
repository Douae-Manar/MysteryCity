package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.NotificationDAO;
import com.mysterycity.entity.Notification;
import com.mysterycity.service.NotificationService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * NotificationResource — API REST pour les notifications.
 * GET /api/notifications       : notifications récentes (page admin)
 * GET /api/notifications/mine  : non lues de l'utilisateur connecté
 * PUT /api/notifications/read-all : marque toutes les miennes comme lues
 */
@Path("/notifications")
@Produces(MediaType.APPLICATION_JSON)
public class NotificationResource {

    @Inject
    private NotificationService notificationService;

    @Inject
    private NotificationDAO notificationDAO;

    @Inject
    private UtilisateurSession session;

    @GET
    public List<Notification> getActiveNotifications() {
        return notificationService.getActiveNotifications();
    }

    /** Notifications non lues de l'utilisateur connecté (cloche frontend). */
    @GET
    @Path("/mine")
    public Response getMyNotifications() {
        Long userId = session.exigerUtilisateur();
        return Response.ok(notificationDAO.findUnreadByUser(userId)).build();
    }

    /** Marque toutes les notifications de l'utilisateur comme lues. */
    @PUT
    @Path("/read-all")
    @Transactional
    public Response markAllRead() {
        Long userId = session.exigerUtilisateur();
        int lues = notificationDAO.markAllRead(userId);
        Map<String, Object> reponse = new HashMap<>();
        reponse.put("marked", lues);
        return Response.ok(reponse).build();
    }
}
