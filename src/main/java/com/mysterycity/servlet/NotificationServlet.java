package com.mysterycity.servlet;

import jakarta.inject.Inject;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

/**
 * NotificationServlet — Page des notifications (shell React).
 * URL : GET /notifications
 * Les données sont chargées côté client via GET /api/notifications/mine
 * (authentifié) : pas de requête DB ici, la JSP n'utilise pas l'attribut.
 */
@WebServlet(name = "NotificationServlet", urlPatterns = "/notifications")
public class NotificationServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setAttribute("pageTitle", "Notifications");
        request.getRequestDispatcher("/WEB-INF/views/notifications/notifications.jsp")
                .forward(request, response);
    }
}
