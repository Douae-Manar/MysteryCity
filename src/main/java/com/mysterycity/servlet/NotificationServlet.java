package com.mysterycity.servlet;

import com.mysterycity.service.NotificationService;
import com.mysterycity.entity.Notification;
import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;

/**
 * NotificationServlet — Affiche les notifications système
 * URL : GET /notifications
 */
@WebServlet(name = "NotificationServlet", urlPatterns = "/notifications")
public class NotificationServlet extends HttpServlet {

    @Inject
    private NotificationService notificationService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        List<Notification> notifications = notificationService.getActiveNotifications();

        request.setAttribute("notifications", notifications);
        request.setAttribute("pageTitle", "Notifications");
        request.getRequestDispatcher("/WEB-INF/views/notifications/notifications.jsp")
                .forward(request, response);
    }
}
