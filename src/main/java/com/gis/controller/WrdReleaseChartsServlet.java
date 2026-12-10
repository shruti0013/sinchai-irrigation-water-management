package com.gis.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

import com.gis.db.ReleaseDAO;
import com.gis.db.ReleaseDAO.Cycle;
import com.gis.db.ReleaseDAO.Entry;
import com.gis.db.ReleaseDAO.Track;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Release charts and summaries (WRD). Everything is computed from the existing cycles and WUA entries of one
 * season / year; no separate dataset is kept. Cancelled cycles are not part of any figure.
 *
 *   approved   = accepted water quantity of the WUA
 *   actual     = cumulative actual release in CLOSED cycles (same rule as "Remaining requirement")
 *   fulfilled  = approved > 0 and remaining = 0
 *   partial    = remaining > 0 and some actual release recorded (closed, or recorded in a confirmed cycle)
 *   pending    = remaining > 0 and nothing released yet
 */
@WebServlet("/wrd/release-charts")
public class WrdReleaseChartsServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = WebUtil.requireRole(request, response, "wrd");
        if (session == null) { return; }

        try {
            List<String[]> seasonYears = ReleaseDAO.seasonYears();
            String s = WebUtil.str(request, "s");
            int y = WebUtil.intOr(WebUtil.str(request, "y"), 0);
            if (!List.of("Kharif", "Rabi", "Summer").contains(s)) s = seasonYears.isEmpty() ? "Kharif" : seasonYears.get(0)[0];
            if (y < 2000 || y > 2027) y = seasonYears.isEmpty() ? 2026 : Integer.parseInt(seasonYears.get(0)[1]);
            request.setAttribute("seasonYears", seasonYears);
            request.setAttribute("chartSeason", s);
            request.setAttribute("chartYear", y);

            StringBuilder j = new StringBuilder("{\"cycles\":[");
            StringBuilder w = new StringBuilder("],\"wuas\":[");

            if (!s.isEmpty() && y != 0) {
                boolean first = true;
                for (Cycle c : ReleaseDAO.cyclesOf(s, y)) {
                    if (ReleaseDAO.CANCELLED.equals(c.status)) { continue; }
                    BigDecimal fin = BigDecimal.ZERO, act = BigDecimal.ZERO;
                    boolean recorded = false;
                    for (Entry e : ReleaseDAO.getEntries(c.cycleId)) {
                        fin = fin.add(e.finalMcm == null ? BigDecimal.ZERO : e.finalMcm);
                        if (e.actual != null && (ReleaseDAO.CLOSED.equals(c.status) || ReleaseDAO.CONFIRMED.equals(c.status))) {
                            act = act.add(e.actual); recorded = true;
                        }
                    }
                    if (!first) { j.append(','); }
                    first = false;
                    j.append("{\"no\":").append(c.cycleNumber)
                     .append(",\"status\":").append(q(c.status))
                     .append(",\"start\":").append(q(String.valueOf(c.startDate)))
                     .append(",\"available\":").append(num(c.available))
                     .append(",\"final\":").append(num(fin))
                     .append(",\"actual\":").append(recorded ? num(act) : "null").append('}');
                }

                boolean firstW = true;
                for (Track t : ReleaseDAO.tracking(s, y)) {
                    BigDecimal closed = t.releasedClosed();
                    BigDecimal rem = t.remaining();
                    boolean anyActual = closed.signum() > 0;
                    StringBuilder per = new StringBuilder();
                    for (Entry e : t.byCycle.values()) {
                        boolean counts = e.cycle != null && (ReleaseDAO.CLOSED.equals(e.cycle.status) || ReleaseDAO.CONFIRMED.equals(e.cycle.status));
                        if (e.actual != null && counts) {
                            if (e.actual.signum() > 0) { anyActual = true; }
                            if (per.length() > 0) { per.append(','); }
                            per.append('"').append(e.cycle.cycleNumber).append("\":").append(num(e.actual));
                        }
                    }
                    String state;
                    if (t.accepted.signum() > 0 && rem.signum() == 0) { state = "fulfilled"; }
                    else if (anyActual) { state = "partial"; }
                    else { state = "pending"; }

                    if (!firstW) { w.append(','); }
                    firstW = false;
                    w.append("{\"code\":").append(q(t.wuaCode))
                     .append(",\"name\":").append(q(t.wuaName))
                     .append(",\"approved\":").append(num(t.accepted))
                     .append(",\"actual\":").append(num(closed))
                     .append(",\"remaining\":").append(num(rem))
                     .append(",\"state\":").append(q(state))
                     .append(",\"byCycle\":{").append(per).append("}}");
                }
            }
            request.setAttribute("chartJson", j.append(w).append("]}").toString().replace("</", "<\\/"));
            request.getRequestDispatcher("/WEB-INF/views/wrd-release-charts.jsp").forward(request, response);

        } catch (SQLException e) {
            e.printStackTrace();
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load the release charts.");
        }
    }

    private static String num(BigDecimal v) { return v == null ? "0" : v.stripTrailingZeros().toPlainString(); }

    private static String q(String s) {
        if (s == null) { return "null"; }
        StringBuilder b = new StringBuilder("\"");
        for (char ch : s.toCharArray()) {
            switch (ch) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': break;
                default: if (ch < 0x20) { b.append(' '); } else { b.append(ch); }
            }
        }
        return b.append('"').toString();
    }
}
