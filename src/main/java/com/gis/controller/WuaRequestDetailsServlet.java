package com.gis.controller;

import com.gis.db.WaterRequestDAO;
import com.gis.db.WaterRequestDAO.Allocation;
import com.gis.db.WaterRequestDAO.WaterRequest;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;

@WebServlet("/wua/request-details")
public class WuaRequestDetailsServlet extends HttpServlet {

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

        // IMPORTANT:
        // WUA identity comes from the session.
        String wuaCode =
                (String) session.getAttribute("wuaCode");

        if (wuaCode == null || wuaCode.isBlank()) {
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

            // This checks BOTH request ID and WUA code.
            WaterRequest waterRequest =
                    WaterRequestDAO.getRequestForWua(
                            requestId,
                            wuaCode);

            if (waterRequest == null) {
                response.sendError(
                        HttpServletResponse.SC_NOT_FOUND,
                        "Request not found.");
                return;
            }

            BigDecimal totalAllocated =
                    WaterRequestDAO.getTotalAllocated(requestId);

            BigDecimal remaining =
                    waterRequest.getWaterDemand()
                            .subtract(totalAllocated);

            List<Allocation> allocations =
                    WaterRequestDAO.getAllocationHistory(requestId);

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
                    "/wua-request-details.jsp")
                    .forward(request, response);

        } catch (Exception e) {

            e.printStackTrace();

            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load request details.");
        }
    }
}