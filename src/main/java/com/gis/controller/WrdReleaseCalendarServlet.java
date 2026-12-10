package com.gis.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

import com.gis.db.ReleaseDAO;
import com.gis.db.ReleaseDAO.Cycle;
import com.gis.db.ReleaseDAO.Entry;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Release schedule calendar. It only reads the existing release cycles and their WUA entries,
 * there is no separate schedule table.
 */
@WebServlet("/wrd/calendar")
public class WrdReleaseCalendarServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = WebUtil.requireRole(request, response, "wrd");
        if (session == null) { return; }

        try {
            StringBuilder json = new StringBuilder("[");
            List<Cycle> cycles = ReleaseDAO.listCycles();
            boolean first = true;

            for (Cycle c : cycles) {
                if (!first) { json.append(','); }
                first = false;

                json.append("{\"id\":").append(c.cycleId)
                    .append(",\"season\":").append(q(c.season))
                    .append(",\"year\":").append(c.seasonYear)
                    .append(",\"no\":").append(c.cycleNumber)
                    .append(",\"start\":").append(q(String.valueOf(c.startDate)))
                    .append(",\"end\":").append(q(String.valueOf(c.endDate)))
                    .append(",\"available\":").append(num(c.available))
                    .append(",\"status\":").append(q(c.status))
                    .append(",\"remarks\":").append(q(c.remarks))
                    .append(",\"wuas\":[");

                boolean firstE = true;
                for (Entry e : ReleaseDAO.getEntries(c.cycleId)) {
                    if (!firstE) { json.append(','); }
                    firstE = false;
                    json.append("{\"code\":").append(q(e.wuaCode))
                        .append(",\"name\":").append(q(e.wuaName))
                        .append(",\"selected\":").append(e.selected)
                        .append(",\"remaining\":").append(num(e.remainingBefore))
                        .append(",\"scheduled\":").append(num(e.finalMcm))
                        .append(",\"actual\":").append(e.actual == null ? "null" : num(e.actual))
                        .append('}');
                }
                json.append("]}");
            }
            json.append(']');

            request.setAttribute("calendarJson", json.toString().replace("</", "<\\/"));
            request.getRequestDispatcher("/WEB-INF/views/wrd-calendar.jsp").forward(request, response);

        } catch (SQLException e) {
            e.printStackTrace();
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load the release calendar.");
        }
    }

    private static String num(BigDecimal v) { return v == null ? "0" : v.toPlainString(); }

    /** JSON string literal ("null" for a missing value). */
    private static String q(String s) {
        if (s == null) { return "null"; }
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            switch (ch) {
                case '"':  b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (ch < 0x20) { b.append(String.format("\\u%04x", (int) ch)); } else { b.append(ch); }
            }
        }
        return b.append('"').toString();
    }
}
