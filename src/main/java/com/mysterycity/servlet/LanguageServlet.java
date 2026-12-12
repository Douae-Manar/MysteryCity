package com.mysterycity.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;

@WebServlet("/setLanguage")
public class LanguageServlet extends HttpServlet {
    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        String lang = request.getParameter("lang");
        HttpSession session = request.getSession();
        
        if (lang != null && (lang.equals("fr") || lang.equals("en"))) {
            session.setAttribute("userLanguage", lang);
        }
        
        response.setContentType("application/json");
        response.getWriter().write("{\"success\":true}");
    }
}
