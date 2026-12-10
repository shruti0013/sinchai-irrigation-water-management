package com.gis.controller;

import java.io.IOException;

import com.gis.db.RequestRuleException;
import com.gis.db.WaterRequestDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * WRD records the ONE decision for a request.
 * The approved quantity is checked against the WUA's remaining entitlement (see EntitlementRules).
 * Only the WRD role may call this; admin and WUA get 403.
 */
@WebServlet("/wrd/allocate")
public class WrdAllocationServlet extends HttpServlet {

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        // Only a signed-in WRD user may decide.
        HttpSession session = WebUtil.requireRole(request, response, "wrd");
        if (session == null) { return; }

        // WRD username comes from the session, NOT from the form.
        String wrdUser = (String) session.getAttribute("username");

        request.setCharacterEncoding("UTF-8");
        if (!WebUtil.csrfOrReject(request, response, session)) { return; }

        int requestId;
        try {
            requestId = Integer.parseInt(request.getParameter("requestId"));
        } catch (Exception e) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid request ID.");
            return;
        }

        String target = request.getContextPath() + "/wrd/request-details?id=" + requestId;

        String decision = WebUtil.str(request, "decision").toUpperCase();
        String remarks = WebUtil.clean(request.getParameter("remarks"));

        if (remarks.length() > WebUtil.MAX_REMARKS) {
            WebUtil.err(session, "Remarks cannot be longer than " + WebUtil.MAX_REMARKS + " characters.");
            response.sendRedirect(target);
            return;
        }
        if (!decision.isEmpty() && !java.util.Set.of("FULLY_ALLOCATED", "PARTIALLY_ALLOCATED", "REJECTED").contains(decision)) {
            WebUtil.err(session, "Select a valid decision.");
            response.sendRedirect(target);
            return;
        }

        if (decision.isEmpty()) {
            WebUtil.err(session, "Select a decision.");
            response.sendRedirect(target);
            return;
        }

        // A rejection must say why: the WUA sees this text on its own request page.
        if ("REJECTED".equals(decision) && remarks.length() < 5) {
            WebUtil.err(session, "Enter the reason for rejecting this request (at least 5 characters).");
            response.sendRedirect(target);
            return;
        }

        double allocatedWater;

        if ("REJECTED".equals(decision)) {
            // A rejected request never allocates water, whatever the form says.
            allocatedWater = 0.0;

        } else {
            String text = WebUtil.str(request, "allocatedWater");

            if (text.isEmpty()) {
                WebUtil.err(session, "Enter the approved quantity.");
                response.sendRedirect(target);
                return;
            }
            try {
                allocatedWater = Double.parseDouble(text);
            } catch (NumberFormatException e) {
                WebUtil.err(session, "The approved quantity must be a valid number.");
                response.sendRedirect(target);
                return;
            }
        }

        if (allocatedWater > WebUtil.MAX_MCM.doubleValue()) {
            WebUtil.err(session, "The approved quantity cannot be more than " + WebUtil.MAX_MCM.toPlainString() + " MCM.");
            response.sendRedirect(target);
            return;
        }
        if (WebUtil.isRapidDuplicate(session, "allocate|" + requestId + "|" + decision + "|" + allocatedWater)) {
            WebUtil.err(session, "This decision was just submitted. Refresh the page to see its current status.");
            response.sendRedirect(target);
            return;
        }

        if (allocatedWater < 0 || Double.isNaN(allocatedWater) || Double.isInfinite(allocatedWater)) {
            WebUtil.err(session, "The approved quantity must be a valid number.");
            response.sendRedirect(target);
            return;
        }

        try {
            WaterRequestDAO.allocateWater(requestId, allocatedWater, decision, remarks, wrdUser);
            WebUtil.ok(session, "Decision recorded.");

        } catch (RequestRuleException e) {
            WebUtil.err(session, e.getMessage());

        } catch (Exception e) {
            e.printStackTrace();
            // Technical details stay in the server log; the user gets a plain message.
            WebUtil.err(session, "The decision could not be saved. Refresh the page to check whether it was already recorded.");
        }

        response.sendRedirect(target);
    }
}
