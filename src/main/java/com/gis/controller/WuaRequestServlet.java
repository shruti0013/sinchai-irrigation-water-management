package com.gis.controller;

import java.io.IOException;
import java.util.List;

import com.gis.db.EntitlementRules;
import com.gis.db.RequestRuleException;
import com.gis.db.WaterRequestDAO;
import com.gis.db.WaterRequestDAO.WaterRequest;
import com.gis.db.WaterRequestDAO.WuaInfo;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/wua/requests")
public class WuaRequestServlet extends HttpServlet {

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

        String wuaCode =
                (String) session.getAttribute("wuaCode");

        if (wuaCode == null || wuaCode.isBlank()) {
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN,
                    "WUA code is not associated with this account.");
            return;
        }

        try {

            WuaInfo wuaInfo =
                    WaterRequestDAO.getWuaInfo(wuaCode);

            if (wuaInfo == null) {
                response.sendError(
                        HttpServletResponse.SC_NOT_FOUND,
                        "WUA information not found.");
                return;
            }

            List<WaterRequest> requests =
                    WaterRequestDAO.getRequestsForWua(wuaCode);

            WebUtil.loadFlash(request, session);

            request.setAttribute("wuaInfo", wuaInfo);
            request.setAttribute("requests", requests);
            request.setAttribute("balances", EntitlementRules.balances(wuaCode));

            request.getRequestDispatcher(
                    "/wua-requests.jsp")
                    .forward(request, response);

        } catch (Exception e) {

            e.printStackTrace();

            response.sendError(
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load WUA requests.");
        }
    }


    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        HttpSession session = WebUtil.requireRole(request, response, "wua");
        if (session == null) { return; }
        if (!WebUtil.csrfOrReject(request, response, session)) { return; }

        // IMPORTANT:
        // Never take WUA code from the form.
        String wuaCode =
                (String) session.getAttribute("wuaCode");

        if (wuaCode == null || wuaCode.isBlank()) {
            response.sendError(
                    HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        String target = request.getContextPath() + "/wua/requests";

        String season = WebUtil.str(request, "season");
        String waterText = WebUtil.str(request, "waterDemand");
        String crop = WebUtil.str(request, "crop");
        String remarks = WebUtil.str(request, "remarks");

        // Basic validation
        if (season.isEmpty() || waterText.isEmpty() || crop.isEmpty()
                || WebUtil.str(request, "supplyYear").isEmpty()) {

            WebUtil.err(session, "Please fill all required fields.");
            response.sendRedirect(target);
            return;
        }

        double areaRequested;
        double waterDemand;
        int supplyYear;

        try {
            WuaInfo wuaInfo = WaterRequestDAO.getWuaInfo(wuaCode);
            if (wuaInfo == null || wuaInfo.getAreaHa() == null || wuaInfo.getAreaHa().signum() <= 0) {
                WebUtil.err(session, "WUA area is not available. Please contact WRD.");
                response.sendRedirect(target);
                return;
            }
            areaRequested = wuaInfo.getAreaHa().doubleValue();
            waterDemand = Double.parseDouble(waterText);
            supplyYear = Integer.parseInt(WebUtil.str(request, "supplyYear"));

        } catch (NumberFormatException e) {
            WebUtil.err(session, "Water demand and season year must be valid numbers.");
            response.sendRedirect(target);
            return;
        } catch (java.sql.SQLException e) {
            e.printStackTrace();
            WebUtil.err(session, "Unable to load your WUA area. Please try again.");
            response.sendRedirect(target);
            return;
        }

        if (areaRequested <= 0 || waterDemand <= 0 || Double.isNaN(areaRequested) || Double.isInfinite(areaRequested)
                || Double.isNaN(waterDemand) || Double.isInfinite(waterDemand)) {
            WebUtil.err(session, "Area and water demand must be greater than zero.");
            response.sendRedirect(target);
            return;
        }
        if (areaRequested > WebUtil.MAX_AREA_HA.doubleValue()) {
            WebUtil.err(session, "Area requested cannot be more than " + WebUtil.MAX_AREA_HA.toPlainString() + " ha.");
            response.sendRedirect(target);
            return;
        }
        if (waterDemand > WebUtil.MAX_MCM.doubleValue()) {
            WebUtil.err(session, "Water demand cannot be more than " + WebUtil.MAX_MCM.toPlainString() + " MCM.");
            response.sendRedirect(target);
            return;
        }
        if (!WebUtil.waterRequestYearOk(supplyYear)) {
            WebUtil.err(session, "Choose a season start year from 2000 through the current year. Future years are not allowed.");
            response.sendRedirect(target);
            return;
        }
        crop = WebUtil.clean(crop);
        remarks = WebUtil.clean(remarks);
        if (crop.length() > WebUtil.MAX_CROP) {
            WebUtil.err(session, "Crop name cannot be longer than " + WebUtil.MAX_CROP + " characters.");
            response.sendRedirect(target);
            return;
        }
        if (remarks.length() > WebUtil.MAX_REMARKS) {
            WebUtil.err(session, "Remarks cannot be longer than " + WebUtil.MAX_REMARKS + " characters.");
            response.sendRedirect(target);
            return;
        }

        // The same demand sent twice in a few seconds (double click, slow network) is saved only once.
        if (WebUtil.isRapidDuplicate(session, "wua-request|" + wuaCode + "|" + season + "|" + supplyYear + "|"
                + areaRequested + "|" + waterDemand + "|" + crop)) {
            WebUtil.err(session, "This demand was just submitted. Please check the list below before submitting again.");
            response.sendRedirect(target);
            return;
        }

        try {

            // WUA code comes from the session, never from the form.
            int requestId = WaterRequestDAO.createRequest(
                    wuaCode, season, areaRequested, waterDemand, crop, supplyYear, remarks);

            if (requestId > 0) {
                WebUtil.ok(session, "Water demand submitted.");
            } else {
                WebUtil.err(session, "The request could not be saved.");
            }

        } catch (RequestRuleException e) {

            WebUtil.err(session, e.getMessage());

        } catch (Exception e) {

            e.printStackTrace();
            WebUtil.err(session, "Something went wrong while saving the request.");
        }

        response.sendRedirect(target);
    }
}
