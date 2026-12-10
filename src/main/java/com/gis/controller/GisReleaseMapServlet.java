package com.gis.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;

import com.gis.db.ReleaseDAO;
import com.gis.db.ReleaseDAO.Cycle;
import com.gis.db.ReleaseDAO.Entry;
import com.gis.extras.ExtrasDao;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Release data for the GIS map. It only reads the existing release cycle and WUA release records.
 *
     *   GET /gis/release-map               -> the list of release cycles
     *   GET /gis/release-map?list=wuas     -> WUA names for map selectors
 *   GET /gis/release-map?cycleId=ID    -> every WUA of that cycle with its proposed / final / actual release
 *
 * Mapped outside /wrd/* because WUA and admin users can open the map too. Read-only:
 * WRD and admin see every WUA, a WUA user only sees its own WUA.
 */
@WebServlet("/gis/release-map")
public class GisReleaseMapServlet extends HttpServlet {

    public static final String FULFILLED = "fulfilled";           // nothing left to release
    public static final String PARTICIPATING = "participating";   // water scheduled in this cycle
    public static final String PENDING = "pending";               // requirement left, nothing scheduled in this cycle

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute("username") == null) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        String role = (String) session.getAttribute("role");
        boolean wrd = "wrd".equalsIgnoreCase(role), admin = "admin".equalsIgnoreCase(role), wua = "wua".equalsIgnoreCase(role);
        if (!wrd && !admin && !wua) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        String ownWua = wua ? (String) session.getAttribute("wuaCode") : null;

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");

        try {
            String idText = request.getParameter("cycleId");
            StringBuilder out = new StringBuilder();

            if ("wuas".equalsIgnoreCase(request.getParameter("list"))) {
                out.append("{\"wuas\":[");
                boolean first = true;
                for (String[] w : ExtrasDao.allWuas()) {
                    if (wua && (ownWua == null || !ownWua.equals(w[0]))) { continue; }
                    if (!first) { out.append(','); }
                    first = false;
                    out.append("{\"code\":").append(q(w[0])).append(",\"name\":").append(q(w[1])).append('}');
                }
                out.append("]}");
            } else if (idText == null || idText.isBlank()) {
                out.append("{\"cycles\":[");
                boolean first = true;
                for (Cycle c : ReleaseDAO.listCycles()) {
                    if (ReleaseDAO.CANCELLED.equals(c.status)) { continue; }   // cancelled cycles release nothing
                    if (wua && !visibleToWua(c, ownWua)) { continue; }          // a WUA sees only its own, published cycles
                    if (!first) { out.append(','); }
                    first = false;
                    out.append(cycleJson(c));
                }
                out.append("]}");

            } else {
                int id;
                try { id = Integer.parseInt(idText.trim()); }
                catch (NumberFormatException e) { response.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid cycle."); return; }

                Cycle c = ReleaseDAO.getCycle(id);
                if (c == null || (wua && !visibleToWua(c, ownWua))) {
                    response.sendError(HttpServletResponse.SC_NOT_FOUND, "Release cycle not found.");
                    return;
                }

                out.append("{\"cycle\":").append(cycleJson(c)).append(",\"wuas\":[");
                boolean first = true;
                for (Entry e : ReleaseDAO.getEntries(id)) {
                    if (wua && (ownWua == null || !ownWua.equals(e.wuaCode))) { continue; }
                    if (!first) { out.append(','); }
                    first = false;

                    BigDecimal approved = nz(e.accepted);
                    BigDecimal before = nz(e.previous);
                    BigDecimal cumulative = before.add(nz(e.actual));
                    BigDecimal remaining = approved.subtract(cumulative).max(BigDecimal.ZERO);

                    out.append("{\"code\":").append(q(e.wuaCode))
                       .append(",\"name\":").append(q(e.wuaName))
                       .append(",\"selected\":").append(e.selected)
                       .append(",\"approved\":").append(num(approved))
                       .append(",\"before\":").append(num(before))
                       .append(",\"proposed\":").append(num(e.proposed))
                       .append(",\"final\":").append(num(e.finalMcm))
                       .append(",\"actual\":").append(e.actual == null ? "null" : num(e.actual))
                       .append(",\"actualAt\":").append(q(e.actualAt == null ? null : e.actualAt.toLocalDateTime().toString()))
                       .append(",\"cumulative\":").append(num(cumulative))
                       .append(",\"remaining\":").append(num(remaining))
                       .append(",\"pct\":").append(percent(cumulative, approved).toPlainString())
                       .append(",\"state\":").append(q(stateOf(approved, remaining, e.selected, e.finalMcm)))
                       .append('}');
                }
                out.append("]}");
            }
            response.getWriter().write(out.toString());

        } catch (SQLException e) {
            e.printStackTrace();
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load the release data.");
        }
    }

    /**
     * A WUA user may only see cycles that are Confirmed or Closed and that include its own WUA.
     * Draft cycles, other seasons' plans and cycles it does not take part in are not returned.
     */
    private static boolean visibleToWua(Cycle c, String ownWua) throws SQLException {
        if (ownWua == null) { return false; }
        if (!ReleaseDAO.CONFIRMED.equals(c.status) && !ReleaseDAO.CLOSED.equals(c.status)) { return false; }
        for (Entry e : ReleaseDAO.getEntries(c.cycleId)) {
            if (ownWua.equals(e.wuaCode)) { return true; }
        }
        return false;
    }

    /** Colour class of a WUA for one cycle. */
    static String stateOf(BigDecimal approved, BigDecimal remainingAfter, boolean selected, BigDecimal finalRelease) {
        if (approved.signum() > 0 && remainingAfter.signum() <= 0) { return FULFILLED; }
        if (selected && finalRelease != null && finalRelease.signum() > 0) { return PARTICIPATING; }
        return PENDING;
    }

    /** Share of the approved quantity already released, 0..100, one decimal, never divides by zero. */
    static BigDecimal percent(BigDecimal released, BigDecimal approved) {
        if (approved == null || approved.signum() <= 0) { return BigDecimal.ZERO.setScale(1); }
        BigDecimal p = released.multiply(BigDecimal.valueOf(100)).divide(approved, 1, RoundingMode.HALF_UP);
        return p.min(BigDecimal.valueOf(100).setScale(1));
    }

    private static String cycleJson(Cycle c) {
        return "{\"id\":" + c.cycleId
                + ",\"season\":" + q(c.season)
                + ",\"year\":" + c.seasonYear
                + ",\"no\":" + c.cycleNumber
                + ",\"start\":" + q(String.valueOf(c.startDate))
                + ",\"end\":" + q(String.valueOf(c.endDate))
                + ",\"damId\":" + q(c.damId)
                + ",\"available\":" + num(c.available)
                + ",\"status\":" + q(c.status) + "}";
    }

    private static BigDecimal nz(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }
    private static String num(BigDecimal v) { return nz(v).toPlainString(); }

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
                case '<':  b.append("\\u003c"); break;
                default:
                    if (ch < 0x20) { b.append(String.format("\\u%04x", (int) ch)); } else { b.append(ch); }
            }
        }
        return b.append('"').toString();
    }
}
