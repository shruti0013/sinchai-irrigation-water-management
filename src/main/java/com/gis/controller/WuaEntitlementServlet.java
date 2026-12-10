package com.gis.controller;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

import com.gis.db.WaterEntitlementDAO;
import com.gis.model.WaterEntitlement;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/wua/entitlements")
public class WuaEntitlementServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request,
                          HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        // Check login and WUA role
        if (session == null ||
            session.getAttribute("username") == null ||
            !"wua".equalsIgnoreCase(
                String.valueOf(session.getAttribute("role")))) {

            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String wuaCode =
                String.valueOf(session.getAttribute("wuaCode"));

        if (wuaCode == null ||
            "null".equalsIgnoreCase(wuaCode) ||
            wuaCode.trim().isEmpty()) {

            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        try {

            List<WaterEntitlement> entitlements =
                    WaterEntitlementDAO.getByWuaCode(wuaCode);
            request.setAttribute("balances", com.gis.db.EntitlementRules.balances(wuaCode));

            request.setAttribute(
                    "entitlements",
                    entitlements
            );

            request.setAttribute(
                    "wuaCode",
                    wuaCode
            );

            request.getRequestDispatcher(
                    "/wua-entitlements.jsp"
            ).forward(request, response);

        } catch (SQLException e) {

            e.printStackTrace();

            request.setAttribute(
                    "error",
                    "Unable to load your water entitlement."
            );

            request.getRequestDispatcher(
                    "/wua-entitlements.jsp"
            ).forward(request, response);
        }
    }
}