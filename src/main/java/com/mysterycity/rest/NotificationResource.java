package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.NotificationDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.entity.Notification;
import com.mysterycity.entity.User;
import com.mysterycity.service.NotificationService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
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

    /** Toutes les notifications de l'utilisateur connecté (page /notifications). */
    @GET
    @Path("/mine")
    public Response getMyNotifications() {
        Long userId = session.exigerUtilisateur();
        return Response.ok(notificationDAO.findAllByUser(userId)).build();
    }

    /** Nombre de notifications non lues (badge cloche navbar). */
    @GET
    @Path("/mine/unread-count")
    public Response getUnreadCount() {
        Long userId = session.exigerUtilisateur();
        return Response.ok(Map.of("unread", notificationDAO.countUnreadByUser(userId))).build();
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

    /** Marque une notification spécifique comme lue. */
    @PUT
    @Path("/{id}/read")
    @Transactional
    public Response markAsRead(@PathParam("id") Long id) {
        Long userId = session.exigerUtilisateur();
        Notification notif = notificationDAO.findById(id).orElse(null);
        if (notif == null) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("error", "notification_not_found")).build();
        }
        if (!notif.getUser().getId().equals(userId)) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("error", "not_your_notification")).build();
        }
        notif.markAsRead();
        notificationDAO.update(notif);
        return Response.ok(Map.of("marked", true)).build();
    }

    /**
     * DELETE /api/notifications/mine — purge les notifications de
     * l'utilisateur. ?lues=true ne supprime que les déjà lues,
     * sinon tout est effacé.
     */
    @DELETE
    @Path("/mine")
    @Transactional
    public Response deleteMine(@jakarta.ws.rs.QueryParam("lues") String lues) {
        Long userId = session.exigerUtilisateur();
        int supprimees;
        if ("true".equalsIgnoreCase(lues)) {
            supprimees = notificationDAO.deleteReadByUser(userId);
        } else {
            supprimees = notificationDAO.deleteAllByUser(userId);
        }
        return Response.ok(Map.of("supprimees", supprimees)).build();
    }

    /**
     * DELETE /api/notifications/{id} — supprime une notification
     * appartenant à l'utilisateur connecté.
     */
    @DELETE
    @Path("/{id}")
    @Transactional
    public Response deleteOne(@PathParam("id") Long id) {
        Long userId = session.exigerUtilisateur();
        Notification notif = notificationDAO.findById(id).orElse(null);
        if (notif == null) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("error", "notification_not_found")).build();
        }
        if (!notif.getUser().getId().equals(userId)) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("error", "not_your_notification")).build();
        }
        notificationDAO.delete(id);
        return Response.ok(Map.of("supprimee", true)).build();
    }
}
