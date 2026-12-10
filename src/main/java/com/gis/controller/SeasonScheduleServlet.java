package com.gis.controller;

import com.gis.db.DamDAO;
import com.gis.db.WaterEntitlementDAO;
import com.gis.db.ReleaseDAO;
import com.gis.db.ReleaseDAO.ReleaseException;
import com.gis.db.SeasonSchedule;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.UUID;

@WebServlet("/wrd/season-schedule")
public class SeasonScheduleServlet extends HttpServlet {
    private record Preview(String token, SeasonSchedule.Input input) {}

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        HttpSession session = WebUtil.requireRole(req, res, "wrd");
        if (session != null) render(req, res, session);
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse res) throws ServletException, IOException {
        HttpSession session = WebUtil.requireRole(req, res, "wrd");
        if (session == null) return;
        if (!WebUtil.csrfOk(req, session)) {
            res.sendError(403);
            return;
        }
        try {
            if ("save".equals(req.getParameter("action"))) {
                Preview preview = (Preview) session.getAttribute("seasonSchedulePreview");
                if (preview == null || !preview.token().equals(req.getParameter("previewToken"))) {
                    throw new ReleaseException("This preview expired. Generate a new schedule.");
                }
                req.setAttribute("preview", preview.input());
                req.setAttribute("previewToken", preview.token());
                req.setAttribute("plan", SeasonSchedule.generate(preview.input().demands(), preview.input().available(), preview.input().weeks()));
                BigDecimal[][] plan = readPlan(req, preview.input().demands().size(), preview.input().weeks());
                req.setAttribute("plan", plan);
                ReleaseDAO.saveSeasonalPlan(preview.input(), plan, (String) session.getAttribute("username"));
                session.removeAttribute("seasonSchedulePreview");
                WebUtil.ok(session, "Saved " + preview.input().weeks() + " weekly cycles. Confirm each cycle when it is ready for release.");
                res.sendRedirect(req.getContextPath() + "/wrd/releases?s=" + preview.input().season()
                        + "&y=" + preview.input().year());
                return;
            }
            String season = WebUtil.str(req, "season");
            int year = WebUtil.intOr(WebUtil.str(req, "year"), 0);
            String dam = "5110001";
            if (!SeasonSchedule.SEASONS.contains(season) || year < 2000 || year > 2027) {
                throw new ReleaseException("Choose a season and a year from 2000 to 2027.");
            }
            if (ReleaseDAO.hasSeasonalPlan(season, year)) {
                throw new ReleaseException("A 12-week plan already exists for this season and year. Open its saved cycles; a revised plan is created only after a closed week releases less than scheduled.");
            }
            SeasonSchedule.Input input = ReleaseDAO.seasonalInput(season, year, dam);
            if (input.demands().isEmpty()) {
                throw new ReleaseException("No WRD-approved demand exists for " + season + " " + year
                        + ". Approve at least one WUA request before generating a seasonal plan.");
            }
            Preview preview = new Preview(UUID.randomUUID().toString(), input);
            session.setAttribute("seasonSchedulePreview", preview);
            req.setAttribute("preview", input);
            req.setAttribute("previewToken", preview.token());
            req.setAttribute("plan", SeasonSchedule.generate(input.demands(), input.available(), input.weeks()));
        } catch (ReleaseException e) {
            req.setAttribute("error", e.getMessage());
        } catch (SQLException e) {
            log("Season scheduling failed", e);
            req.setAttribute("error", "The database could not complete the operation. Generate a fresh preview and retry.");
        }
        render(req, res, session);
    }

    private BigDecimal[][] readPlan(HttpServletRequest req, int rows, int weeks) throws ReleaseException {
        BigDecimal[][] plan = new BigDecimal[rows][weeks];
        for (int row = 0; row < rows; row++) {
            for (int week = 0; week < weeks; week++) {
                String value = WebUtil.str(req, "p" + row + "_" + week);
                if (!value.matches("[0-9]{1,9}(\\.[0-9]{1,3})?")) {
                    throw new ReleaseException("Enter nonnegative MCM values with up to three decimal places in every cell.");
                }
                plan[row][week] = new BigDecimal(value);
            }
        }
        return plan;
    }

    private void render(HttpServletRequest req, HttpServletResponse res, HttpSession session)
            throws ServletException, IOException {
        res.setHeader("Cache-Control", "no-store");
        req.setAttribute("csrf", WebUtil.csrf(session));
        try {
            req.setAttribute("dams", DamDAO.listDams());
            req.setAttribute("wuaOptions", WaterEntitlementDAO.getWuaOptions());
        } catch (SQLException e) {
            throw new ServletException("Could not load dams", e);
        }
        req.getRequestDispatcher("/WEB-INF/views/wrd-season-schedule.jsp").forward(req, res);
    }
}
