package com.gis.controller;

import java.io.IOException;
import java.sql.SQLException;
import java.util.List;

import com.gis.db.ReleaseDAO;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** Release cycle list, create-new-cycle form, and WUA-wise tracking per season / year. */
@WebServlet("/wrd/releases")
public class WrdReleaseServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = WebUtil.requireRole(request, response, "wrd");
        if (session == null) { return; }
        boolean savedView = "saved".equals(request.getParameter("view"))
                || (request.getParameter("s") != null && request.getParameter("y") != null);
        if (savedView && !"1".equals(request.getParameter("embedded"))) {
            response.sendRedirect(request.getContextPath() + "/wrd/season-schedule");
            return;
        }
        if (!savedView) {
            response.sendRedirect(request.getContextPath() + "/wrd/season-schedule");
            return;
        }
        WebUtil.loadFlash(request, session);

        try {
            List<ReleaseDAO.Cycle> cycles = ReleaseDAO.listCycles();
            request.setAttribute("cycles", cycles);
            // tracking table: ?s=Kharif&y=2026, default = newest season-year that has cycles
            List<String[]> seasonYears = ReleaseDAO.seasonYears();
            request.setAttribute("seasonYears", seasonYears);

            String s = WebUtil.str(request, "s");
            int y = WebUtil.intOr(WebUtil.str(request, "y"), 0);
            if (!List.of("Kharif", "Rabi", "Summer").contains(s)) s = seasonYears.isEmpty() ? "Kharif" : seasonYears.get(0)[0];
            if (y < 2000 || y > 2027) y = seasonYears.isEmpty() ? 2026 : Integer.parseInt(seasonYears.get(0)[1]);
            request.setAttribute("trackSeason", s);
            request.setAttribute("trackYear", y);
            request.setAttribute("trackCycles", ReleaseDAO.cyclesOf(s, y));
            request.setAttribute("tracking", ReleaseDAO.tracking(s, y));

            request.getRequestDispatcher("/WEB-INF/views/wrd-releases.jsp").forward(request, response);

        } catch (SQLException e) {
            e.printStackTrace();
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Unable to load release cycles. Have you run 03_release_scheduling.sql?");
        }
    }

}
