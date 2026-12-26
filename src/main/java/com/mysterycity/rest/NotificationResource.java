package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.NotificationDAO;
import com.mysterycity.dao.UserDAO;
import com.mysterycity.dto.NotificationDTO;
import com.mysterycity.entity.Notification;
import com.mysterycity.entity.User;
import com.mysterycity.service.NotificationService;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.PATCH;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.HashMap;
import java.util.Map;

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

    // Notifications actives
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
        return Response.ok(notificationService.getActiveNotifications().stream()
                .map(NotificationDTO::from).toList()).build();
    }

    // Mes notifications
    @GET
    @Path("/mine")
    public Response getMyNotifications() {
        Long userId = session.exigerUtilisateur();
        return Response.ok(notificationDAO.findAllByUser(userId).stream()
                .map(NotificationDTO::from).toList()).build();
    }

    // Non lues
    @GET
    @Path("/mine/unread-count")
    public Response getUnreadCount() {
        Long userId = session.exigerUtilisateur();
        return Response.ok(Map.of("unread", notificationDAO.countUnreadByUser(userId))).build();
    }

    // Marque tout lu
    @PATCH
    @Path("/mine")
    @Transactional
    public Response markAllRead() {
        Long userId = session.exigerUtilisateur();
        int lues = notificationDAO.markAllRead(userId);
        Map<String, Object> reponse = new HashMap<>();
        reponse.put("marked", lues);
        return Response.ok(reponse).build();
    }

    // Marque lu
    @PATCH
    @Path("/{id}")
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

    // Supprime mes notifications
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

    // Supprime notification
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
