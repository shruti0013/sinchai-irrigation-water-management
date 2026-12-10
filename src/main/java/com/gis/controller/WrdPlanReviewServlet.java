package com.gis.controller;

import com.gis.db.ReleaseDAO;
import com.gis.db.ReleaseDAO.PlanRevision;
import com.gis.db.ReleaseDAO.ReleaseException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;

@WebServlet("/wrd/plan-review")
public class WrdPlanReviewServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        HttpSession session = WebUtil.requireRole(req, res, "wrd");
        if (session == null) return;
        WebUtil.loadFlash(req, session);
        long versionId = WebUtil.longOr(WebUtil.str(req, "versionId"), 0L);
        try {
            PlanRevision revision = ReleaseDAO.getPlanRevision(versionId);
            if (revision == null) { res.sendError(HttpServletResponse.SC_NOT_FOUND, "Revised plan not found."); return; }
            req.setAttribute("revision", revision);
            req.setAttribute("history", ReleaseDAO.planRevisionHistory(revision.season, revision.seasonYear));
            req.setAttribute("seasonTracking", ReleaseDAO.tracking(revision.season, revision.seasonYear));
            req.setAttribute("csrf", WebUtil.csrf(session));
            req.getRequestDispatcher("/WEB-INF/views/wrd-plan-review.jsp").forward(req, res);
        } catch (SQLException e) {
            log("Could not load revised plan", e);
            res.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load the revised plan.");
        }
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        HttpSession session = WebUtil.requireRole(req, res, "wrd");
        if (session == null) return;
        if (!WebUtil.csrfOk(req, session)) { res.sendError(HttpServletResponse.SC_FORBIDDEN); return; }
        long versionId = WebUtil.longOr(WebUtil.str(req, "versionId"), 0L);
        String user = (String) session.getAttribute("username");
        String target = req.getContextPath() + "/wrd/plan-review?versionId=" + versionId;
        try {
            switch (WebUtil.str(req, "action")) {
                case "accept" -> {
                    ReleaseDAO.acceptPlanRevision(versionId, user);
                    WebUtil.ok(session, "Revised plan accepted. Future weeks now use the reviewed amounts.");
                }
                case "keep" -> {
                    ReleaseDAO.keepPlanRevision(versionId, WebUtil.str(req, "reason"), user);
                    WebUtil.ok(session, "The existing plan was kept. Your reason is saved in plan history.");
                }
                case "editGrid" -> {
                    java.util.Map<Integer, BigDecimal> values = new java.util.LinkedHashMap<>();
                    for (java.util.Map.Entry<String, String[]> parameter : req.getParameterMap().entrySet()) {
                        String key = parameter.getKey();
                        if (!key.startsWith("cell_")) continue;
                        int entryId = Integer.parseInt(key.substring(5));
                        BigDecimal amount = WebUtil.dec(parameter.getValue()[0]);
                        if (amount == null) throw new ReleaseException("Enter a valid amount in every edited week cell.");
                        values.put(entryId, amount);
                    }
                    ReleaseDAO.editPlanRevisionGrid(versionId, values, WebUtil.str(req, "reason"), user);
                    WebUtil.ok(session, "Values saved. Earlier weeks were kept unchanged and later weeks were rebalanced. Review the plan, then accept it to apply.");
                }
                default -> WebUtil.err(session, "Choose an available plan-review action.");
            }
        } catch (ReleaseException e) {
            WebUtil.err(session, e.getMessage());
        } catch (NumberFormatException e) {
            WebUtil.err(session, "Enter a valid amount and try again.");
        } catch (SQLException e) {
            log("Could not save revised plan decision", e);
            WebUtil.err(session, "The plan review could not be saved. Nothing was changed; reload and try again.");
        }
        res.sendRedirect(target);
    }
}
