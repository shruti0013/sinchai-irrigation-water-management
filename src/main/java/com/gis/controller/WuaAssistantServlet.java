package com.gis.controller;

import com.gis.extras.ExtrasDao;
import com.gis.extras.Json;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;

@WebServlet("/wua/assistant-data")
public class WuaAssistantServlet extends HttpServlet {
    @Override protected void doGet(HttpServletRequest req, HttpServletResponse res) throws IOException {
        var session = WebUtil.requireRole(req, res, "wua");
        if (session == null) return;
        res.setHeader("Cache-Control", "no-store");
        res.setContentType("application/json;charset=UTF-8");
        if (!(session.getAttribute("wuaCode") instanceof String code) || code.isBlank()) {
            res.sendError(403);
            return;
        }
        String[] requestedCodes = req.getParameterValues("requestedWua");
        if (requestedCodes != null) {
            for (String requestedCode : requestedCodes) {
                if (!normalizeCode(code).equals(normalizeCode(requestedCode))) {
                    res.getWriter().write(Json.of(Map.of("text",
                            "This account can look up water records for its own WUA only.")));
                    return;
                }
            }
        }
        if (!"own_water_summary".equals(req.getParameter("operation"))) {
            res.sendError(400);
            return;
        }
        String season = switch (WebUtil.str(req, "season").toLowerCase(java.util.Locale.ROOT)) {
            case "rabi" -> "Rabi";
            case "kharif" -> "Kharif";
            case "summer" -> "Summer";
            default -> "";
        };
        String year = WebUtil.str(req, "year");
        if (season.isEmpty() || !year.matches("20[0-9]{2}")) {
            res.getWriter().write(Json.of(Map.of("text", "Please include the season and year, for example Rabi 2024.")));
            return;
        }
        try {
            var row = new ExtrasDao.AssistantDao().summary(code, season, Integer.parseInt(year));
            var label = "Your WUA (" + code + ") for " + season + " " + year;
            if (row == null) {
                res.getWriter().write(Json.of(Map.of("text", label + ": no water summary found.")));
                return;
            }
            var values = java.util.List.of(
                java.util.List.of("Entitlement", row.entitlement),
                java.util.List.of("Requested", row.requested),
                java.util.List.of("Approved", row.approved),
                java.util.List.of("Released in closed cycles", row.released),
                java.util.List.of("Remaining", row.remaining));
            res.getWriter().write(Json.of(Map.of("text", label, "columns", java.util.List.of("Item", "MCM"), "rows", values)));
        } catch (SQLException error) {
            res.sendError(500);
        }
    }

    private static String normalizeCode(String code) {
        return code.matches("[0-9]+") ? code.replaceFirst("^0+(?!$)", "") : code;
    }
}
