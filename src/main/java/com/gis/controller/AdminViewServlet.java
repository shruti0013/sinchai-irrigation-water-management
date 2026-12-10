package com.gis.controller;

import java.io.IOException;
import java.util.List;

import com.gis.db.UserAdminDAO;
import com.gis.db.UserAdminDAO.UserRow;
import com.gis.db.WaterEntitlementDAO;
import com.gis.db.WrdRequestDAO;
import com.gis.db.WrdRequestDAO.WrdRequest;
import com.gis.model.WaterEntitlement;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Read-only admin pages: overview, all water requests, all water entitlements.
 * (/admin/* is already restricted to role "admin" by AdminAuthFilter.)
 */
@WebServlet({ "/admin/overview", "/admin/index.jsp", "/admin/requests", "/admin/entitlements", "/admin/releases" })
public class AdminViewServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String path = request.getServletPath();

        try {
            if ("/admin/releases".equals(path)) {
                request.setAttribute("cycles", com.gis.db.ReleaseDAO.listCycles());
                request.setAttribute("entries", com.gis.db.ReleaseDAO.entriesByCycle());
                request.getRequestDispatcher("/WEB-INF/views/admin-releases.jsp").forward(request, response);
            } else if ("/admin/requests".equals(path)) {

                List<WrdRequest> requests = WrdRequestDAO.getAllRequests();
                request.setAttribute("requests", requests);
                request.getRequestDispatcher("/WEB-INF/views/admin-requests.jsp").forward(request, response);

            } else if ("/admin/entitlements".equals(path)) {

                List<WaterEntitlement> list = WaterEntitlementDAO.getAllEntitlements();
                request.setAttribute("entitlements", list);
                request.getRequestDispatcher("/WEB-INF/views/admin-entitlements.jsp").forward(request, response);

            } else {

                List<UserRow> users = UserAdminDAO.listUsers();
                request.setAttribute("users", users);
                request.setAttribute("freeWuaCount", UserAdminDAO.freeWuas().size());
                request.setAttribute("requests", WrdRequestDAO.getAllRequests());
                request.setAttribute("entitlements", WaterEntitlementDAO.getAllEntitlements());
                request.getRequestDispatcher("/dashboard.jsp").forward(request, response);
            }

        } catch (Exception e) {
            e.printStackTrace();
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load admin data.");
        }
    }
}