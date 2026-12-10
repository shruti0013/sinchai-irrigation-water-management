package com.gis.controller;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

import com.gis.db.ReleaseDAO;
import com.gis.db.WaterEntitlementDAO;
import com.gis.db.WaterRequestDAO;
import com.gis.model.WaterEntitlement;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/*
 * Mapped OUTSIDE /wua/* on purpose: RoleFilter locks /wua/* to WUA users only,
 * which would block WRD users from reading WUA information on the map.
 * Role rules are enforced inside this servlet (WUA = own WUA only, WRD = any WUA).
 */
@WebServlet("/gis/wua-info")
public class WuaInfoServlet extends HttpServlet {

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response)
            throws IOException {

        // 1. Check whether the user is logged in.
        var session = request.getSession(false);

        if (session == null
                || session.getAttribute("username") == null) {

            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        // 2. Allow only WUA and WRD users.
        String role = (String) session.getAttribute("role");

        if (!"wua".equalsIgnoreCase(role)
                && !"wrd".equalsIgnoreCase(role) && !"admin".equalsIgnoreCase(role)) {

            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        // 3. Validate the requested WUA code.
        String wuaCode = request.getParameter("wuaCode");

        if (wuaCode == null
                || !wuaCode.matches("[A-Za-z0-9_-]{1,50}")) {

            response.sendError(
                    HttpServletResponse.SC_BAD_REQUEST,
                    "A valid WUA code is required.");
            return;
        }

        // 4. WUA users can view only their own WUA.
        if ("wua".equalsIgnoreCase(role)) {

            String loggedInWuaCode =
                    (String) session.getAttribute("wuaCode");

            if (loggedInWuaCode == null
                    || !loggedInWuaCode.equals(wuaCode)) {

                response.sendError(
                        HttpServletResponse.SC_FORBIDDEN);
                return;
            }
        }

        try {

            // 5. Retrieve the WUA's basic information.
            WaterRequestDAO.WuaInfo wua =
                    WaterRequestDAO.getWuaInfo(wuaCode);

            if (wua == null) {

                response.sendError(
                        HttpServletResponse.SC_NOT_FOUND,
                        "WUA not found in the application database.");
                return;
            }

            // 6. Retrieve its water requests.
            List<WaterRequestDAO.WaterRequest> requests =
                    WaterRequestDAO.getRequestsForWua(wuaCode);

            // 7. Retrieve its water entitlements.
            List<WaterEntitlement> entitlements =
                     WaterEntitlementDAO
                            .getByWuaCode(wuaCode);

            // 8. Build the JSON response.
            StringBuilder json = new StringBuilder();

            json.append("{");

            json.append("\"actualReleasedMcm\":").append(ReleaseDAO.actualReleasedForWua(wuaCode)).append(",");
            json.append("\"approvedMcm\":").append(WaterRequestDAO.approvedForWua(wuaCode)).append(",");
            json.append("\"wua\":{");
            json.append("\"wuaCode\":")
                .append(value(wua.getWuaCode())).append(",");
            json.append("\"wuaName\":")
                .append(value(wua.getWuaName())).append(",");
            json.append("\"projectId\":")
                .append(value(wua.getProjectId())).append(",");
            json.append("\"projectName\":")
                .append(value(wua.getProjectName())).append(",");
            json.append("\"village\":")
                .append(value(wua.getVillage())).append(",");
            json.append("\"taluka\":")
                .append(value(wua.getTaluka())).append(",");
            json.append("\"areaHa\":")
                .append(value(wua.getAreaHa()));
            json.append("},");

            // Water entitlement records.
            json.append("\"entitlements\":[");

            for (int i = 0; i < entitlements.size(); i++) {

                WaterEntitlement e = entitlements.get(i);

                if (i > 0) {
                    json.append(",");
                }

                json.append("{");

                json.append("\"season\":")
                    .append(value(e.getSeason())).append(",");
                json.append("\"seasonYear\":")
                    .append(value(e.getSeasonYear())).append(",");
                json.append("\"entitlementMcm\":")
                    .append(value(e.getEntitlementMcm())).append(",");
                json.append("\"unit\":")
                    .append(value(e.getUnit())).append(",");
                json.append("\"active\":")
                    .append(e.isActive()).append(",");
                json.append("\"remarks\":")
                    .append(value(e.getRemarks()));

                json.append("}");
            }

            json.append("],");

            // Water request records.
            json.append("\"requests\":[");

            for (int i = 0; i < requests.size(); i++) {

                WaterRequestDAO.WaterRequest r =
                        requests.get(i);

                if (i > 0) {
                    json.append(",");
                }

                json.append("{");

                json.append("\"requestCode\":")
                    .append(value(r.getRequestCode())).append(",");
                json.append("\"season\":")
                    .append(value(r.getSeason())).append(",");
                json.append("\"supplyYear\":")
                    .append(value(r.getSupplyYear())).append(",");
                json.append("\"areaRequestedHa\":")
                    .append(value(r.getAreaRequested())).append(",");
                json.append("\"waterDemandMcm\":")
                    .append(value(r.getWaterDemand())).append(",");
                json.append("\"approvedMcm\":")
                    .append(value(WaterRequestDAO.getTotalAllocated(r.getRequestId()))).append(",");
                json.append("\"crop\":")
                    .append(value(r.getCrop())).append(",");
                json.append("\"supplyPeriod\":")
                    .append(value(r.getSupplyPeriod())).append(",");
                json.append("\"status\":")
                    .append(value(r.getStatus())).append(",");
                json.append("\"submittedAt\":")
                    .append(value(r.getSubmittedAt()));

                json.append("}");
            }

            json.append("]");

            json.append("}");

            // 9. Send JSON to the browser.
            response.setContentType("application/json");
            response.setCharacterEncoding("UTF-8");

            response.getWriter().write(json.toString());

        } catch (SQLException e) {

            getServletContext().log(
                    "Unable to retrieve WUA information.", e);

            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to retrieve WUA information.");
        }
    }

    // Safely convert a Java value into a JSON value.
    private String value(Object obj) {

        if (obj == null) {
            return "null";
        }

        String s = String.valueOf(obj);

        s = s.replace("\\", "\\\\")
             .replace("\"", "\\\"")
             .replace("\n", "\\n")
             .replace("\r", "\\r")
             .replace("\t", "\\t");

        return "\"" + s + "\"";
    }
}
