package com.gis.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

import com.gis.db.WaterRequestDAO.Allocation;
import com.gis.db.WrdRequestDAO;
import com.gis.db.WrdRequestDAO.WrdRequest;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/wrd/request-details")
public class WrdRequestDetailsServlet extends HttpServlet {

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

        String idText = request.getParameter("id");

        if (idText == null || idText.isBlank()) {
            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Request ID is required.");
            return;
        }

        int requestId;

        try {
            requestId = Integer.parseInt(idText);
        } catch (NumberFormatException e) {
            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Invalid request ID.");
            return;
        }

        try {

            WrdRequest waterRequest =
                    WrdRequestDAO.getRequestById(requestId);

            if (waterRequest == null) {
                response.sendError(
                        HttpServletResponse.SC_NOT_FOUND,
                        "Request not found.");
                return;
            }

            BigDecimal totalAllocated =
                    WrdRequestDAO.getTotalAllocated(requestId);

            BigDecimal remaining =
                    waterRequest.getWaterDemand()
                            .subtract(totalAllocated);

            List<Allocation> allocations =
                com.gis.db.WaterRequestDAO.getAllocationHistory(requestId);

            WebUtil.loadFlash(request, session);

            request.setAttribute("corrections",
                    com.gis.db.WaterRequestDAO.getCorrections(requestId));

            // remaining entitlement for this request's WUA / season / supply year (other requests' approvals subtracted)
            int year = waterRequest.getSupplyYear() != null
                    ? waterRequest.getSupplyYear()
                    : waterRequest.getSubmittedAt().toLocalDateTime().getYear();
            request.setAttribute("entitlement",
                    com.gis.db.EntitlementRules.forRequest(
                            waterRequest.getWuaCode(), waterRequest.getSeason(), year, requestId));

            request.setAttribute(
                    "waterRequest",
                    waterRequest);

            request.setAttribute(
                    "totalAllocated",
                    totalAllocated);

            request.setAttribute(
                    "remaining",
                    remaining);

            request.setAttribute(
                        "allocations",
                        allocations);

            request.getRequestDispatcher(
                    "/wrd-request-details.jsp")
                    .forward(request, response);

        } catch (Exception e) {

            e.printStackTrace();

            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load request details.");
        }
    }
}