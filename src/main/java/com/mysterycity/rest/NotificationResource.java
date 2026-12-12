package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.NotificationDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.Notification;
import com.mysterycity.entity.User;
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

    @Inject
    private UserDAO userDAO;

    /**
     * GET /api/notifications — toutes les notifications (page admin).
     * Réservé au rôle ADMIN : la liste contient les notifications
     * personnelles de TOUS les utilisateurs (emails, activité de jeu).
     */
    @GET
    public Response getActiveNotifications() {
        Long userId = session.exigerUtilisateur();
        boolean admin = userDAO.findById(userId)
                .map(u -> Boolean.TRUE.equals(u.getActive())
                        && u.getRole() == User.UserRole.ADMIN)
                .orElse(false);
        if (!admin) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("error", "admin_requis")).build();
        }
        return Response.ok(notificationService.getActiveNotifications()).build();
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
