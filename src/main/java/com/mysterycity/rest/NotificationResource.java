package com.mysterycity.rest;

import com.mysterycity.bean.UtilisateurSession;
import com.mysterycity.dao.NotificationDAO;
import com.mysterycity.entity.Notification;
import com.mysterycity.service.NotificationService;
import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Optional;

/**
 * Endpoint REST pour la gestion des notifications.
 * Base path: /api/notifications — l'utilisateur ne voit que SES notifications
 * (règle métier : « Le joueur ne voit que ses jeux, notifications et classement »).
 * Conforme au TP REST : @RequestScoped, exceptions HTTP.
 */
@RequestScoped
@Path("/notifications")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class NotificationResource {

    @Inject
    private UtilisateurSession utilisateurSession;

    @Inject
    private NotificationService notificationService;

    @Inject
    private NotificationDAO notificationDAO;

    private Long utilisateurConnecte() {
        return utilisateurSession.exigerUtilisateur();
    }

    /**
     * GET /api/notifications — toutes les notifications de l'utilisateur connecté.
     */
    @GET
    public Response getUserNotifications() {
        Long userId = utilisateurConnecte();
        List<Notification> notifications = notificationService.getUserNotifications(userId);
        return Response.ok(notifications).build();
    }

    /**
     * GET /api/notifications/unread — notifications non lues.
     */
    @GET
    @Path("/unread")
    public Response getUnreadNotifications() {
        Long userId = utilisateurConnecte();
        List<Notification> notifications = notificationService.getUnreadNotifications(userId);
        return Response.ok(notifications).build();
    }

    /**
     * GET /api/notifications/unread/count — nombre de non lues.
     */
    @GET
    @Path("/unread/count")
    public Response countUnreadNotifications() {
        Long userId = utilisateurConnecte();
        long count = notificationService.countUnreadNotifications(userId);
        return Response.ok(java.util.Map.of("count", count)).build();
    }

    /**
     * PUT /api/notifications/{id}/read — marque comme lue (200) ou 404.
     */
    @PUT
    @Path("/{id}/read")
    @jakarta.transaction.Transactional
    public Response markAsRead(@PathParam("id") Long id) {
        Notification n = notificationPropre(id);
        n.markAsRead();
        notificationDAO.update(n);
        return Response.ok(n).build();
    }

    /**
     * PUT /api/notifications/read-all — marque toutes les notifs comme lues → 204.
     */
    @PUT
    @Path("/read-all")
    public Response markAllAsRead() {
        Long userId = utilisateurConnecte();
        notificationService.markAllAsRead(userId);
        return Response.noContent().build();
    }

    /**
     * DELETE /api/notifications/{id} — supprime (204) ou 404.
     */
    @DELETE
    @Path("/{id}")
    public Response deleteNotification(@PathParam("id") Long id) {
        notificationPropre(id); // 404 si inexistante ou d'un autre utilisateur
        notificationService.deleteNotification(id);
        return Response.noContent().build();
    }

    /**
     * Charge la notification et vérifie qu'elle appartient à l'utilisateur connecté.
     */
    private Notification notificationPropre(Long id) {
        Long userId = utilisateurConnecte();
        Optional<Notification> opt = notificationDAO.findById(id);
        if (opt.isEmpty() || opt.get().getUser() == null
                || !opt.get().getUser().getId().equals(userId)) {
            throw new NotFoundException("Notification " + id + " introuvable");
        }
        return opt.get();
    }
}
