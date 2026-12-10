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
 * Controlled correction of a WRD decision. The original decision stays final: a correction needs a reason,
 * is checked against the entitlement and against water already scheduled / released, and is recorded
 * (previous decision, new decision, reason, date, user).
 */
@WebServlet("/wrd/correct-decision")
public class WrdCorrectionServlet extends HttpServlet {

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        HttpSession session = WebUtil.requireRole(request, response, "wrd");
        if (session == null) { return; }

        if (!WebUtil.csrfOk(request, session)) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid form token. Reload the page.");
            return;
        }

        int requestId = WebUtil.intOr(WebUtil.str(request, "requestId"), 0);
        if (requestId <= 0) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid request ID.");
            return;
        }

        String target = request.getContextPath() + "/wrd/request-details?id=" + requestId;

        try {
            String decision = WebUtil.str(request, "decision");
            double amount = 0;
            String text = WebUtil.str(request, "allocatedWater");
            if (!text.isEmpty()) { amount = Double.parseDouble(text); }
            if (amount < 0 || Double.isNaN(amount) || Double.isInfinite(amount)) { throw new NumberFormatException(); }

            WaterRequestDAO.correctDecision(requestId, decision, amount, WebUtil.str(request, "reason"),
                    (String) session.getAttribute("username"));

            WebUtil.ok(session, "Correction recorded.");

        } catch (NumberFormatException e) {
            WebUtil.err(session, "The approved quantity must be a valid number.");
        } catch (RequestRuleException e) {
            WebUtil.err(session, e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            WebUtil.err(session, "The correction could not be saved.");
        }

        response.sendRedirect(target);
    }
}
