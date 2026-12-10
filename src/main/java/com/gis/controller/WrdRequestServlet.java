package com.gis.controller;

import java.io.IOException;
import java.util.List;

import com.gis.db.WrdRequestDAO;
import com.gis.db.WrdRequestDAO.WrdRequest;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/wrd/requests")
public class WrdRequestServlet extends HttpServlet {

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        if (session == null) {
            response.sendRedirect(
                    request.getContextPath() + "/index.jsp?expired=1");
            return;
        }

        String role = (String) session.getAttribute("role");

        if (!"wrd".equalsIgnoreCase(role)) {
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        try {

            List<WrdRequest> requests =
                    WrdRequestDAO.getAllRequests();

            request.setAttribute(
                    "requests",
                    requests);

            request.getRequestDispatcher(
                    "/wrd-requests.jsp")
                    .forward(request, response);

        } catch (Exception e) {

            e.printStackTrace();

            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load water requests.");
        }
    }
}