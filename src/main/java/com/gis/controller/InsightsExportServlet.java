package com.gis.controller;

import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import com.gis.db.ReleaseDAO;
import com.gis.db.ReleaseDAO.Cycle;
import com.gis.db.ReleaseDAO.Entry;
import com.gis.extras.Csv;
import com.gis.extras.ExtrasDao;
import com.gis.extras.ScenarioEngine;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Downloads for WRD (GET only, read-only):
 *   /wrd/insights/export?type=cycle&cycleId=13            CSV of one release cycle        (&format=html = printable report: Print -> Save as PDF)
 *   /wrd/insights/export?type=season&season=Rabi&year=2026 CSV of the WUA-wise season position
 *   /wrd/insights/export?type=scenario&id=3&season=Rabi&year=2026  CSV of a scenario run
 *   /wrd/insights/export?type=audit&from=&to=&user=&q=     CSV of the audit log
 */
@WebServlet("/wrd/insights/export")
public class InsightsExportServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest rq, HttpServletResponse rs) throws ServletException, IOException {
        HttpSession session = WebUtil.requireRole(rq, rs, "wrd");
        if (session == null) { return; }
        String type = WebUtil.str(rq, "type");
        try {
            switch (type) {
                case "cycle":    cycle(rq, rs); break;
                case "season":   season(rq, rs); break;
                case "scenario": scenario(rq, rs); break;
                case "audit":    audit(rq, rs); break;
                default: rs.sendError(HttpServletResponse.SC_BAD_REQUEST, "Unknown export type");
            }
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            System.err.println("[export] " + type + " failed: " + e);
            if (rs.getStatus() < 400) { rs.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "The export could not be created."); }
        }
    }

    private static PrintWriter csv(HttpServletResponse rs, String file) throws IOException {
        rs.setContentType("text/csv; charset=UTF-8");
        rs.setCharacterEncoding("UTF-8");
        rs.setHeader("Content-Disposition", "attachment; filename=\"" + file.replaceAll("[^A-Za-z0-9._-]", "_") + "\"");
        PrintWriter w = rs.getWriter();
        w.write('\uFEFF');                                   // byte order mark so Excel reads UTF-8 (Marathi names) correctly
        return w;
    }
    private static String f(BigDecimal v) { return v == null ? "" : v.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString(); }
    private static String f(double v) { return String.format(java.util.Locale.ROOT, "%.3f", v); }
    private static String esc(Object o) {
        return String.valueOf(o == null ? "" : o).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    // ------------------------------------------------------------------ one release cycle
    private void cycle(HttpServletRequest rq, HttpServletResponse rs) throws Exception {
        Cycle c = ReleaseDAO.getCycle(WebUtil.intOr(WebUtil.str(rq, "cycleId"), -1));
        if (c == null) { rs.sendError(HttpServletResponse.SC_NOT_FOUND, "Cycle not found"); return; }
        List<Entry> entries = ReleaseDAO.getEntries(c.cycleId);
        if ("html".equals(WebUtil.str(rq, "format"))) { cycleHtml(rs, c, entries); return; }
        PrintWriter w = csv(rs, "release-cycle-" + c.season + "-" + c.seasonYear + "-" + c.cycleNumber + ".csv");
        w.write(Csv.line(Arrays.asList("Cycle", c.title(), "Status", c.status, "Start", c.startDate, "End", c.endDate, "Water available (MCM)", f(c.available))));
        w.write(Csv.line(Arrays.asList("WUA code", "WUA", "Approved (MCM)", "Released before (MCM)", "Remaining before (MCM)", "Selected", "Proposed (MCM)", "Final scheduled (MCM)", "Actual (MCM)", "Released on", "Remaining after (MCM)")));
        for (Entry e : entries) {
            BigDecimal rem = e.accepted.subtract(e.previous).max(BigDecimal.ZERO);
            BigDecimal after = rem.subtract(e.actual != null ? e.actual : (e.finalMcm == null ? BigDecimal.ZERO : e.finalMcm)).max(BigDecimal.ZERO);
            w.write(Csv.line(Arrays.asList(e.wuaCode, e.wuaName, f(e.accepted), f(e.previous), f(rem), e.selected ? "Yes" : "No", f(e.proposed), f(e.finalMcm), f(e.actual), e.actualAt == null ? "" : e.actualAt, f(after))));
        }
    }

    private void cycleHtml(HttpServletResponse rs, Cycle c, List<Entry> entries) throws Exception {
        rs.setContentType("text/html; charset=UTF-8");
        rs.setCharacterEncoding("UTF-8");
        PrintWriter w = rs.getWriter();
        w.write("<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\"><title>Release cycle report - " + esc(c.title()) + "</title><style>"
              + "body{font:14px/1.4 Arial,sans-serif;margin:28px;color:#111}h1{font-size:20px;margin:0 0 4px}.m{color:#555;margin-bottom:14px}"
              + "table{border-collapse:collapse;width:100%}th,td{border:1px solid #999;padding:5px 8px;text-align:right}th{background:#eee}td:first-child,th:first-child,td:nth-child(2),th:nth-child(2){text-align:left}"
              + "tfoot td{font-weight:700;background:#f6f6f6}.no-print{margin-bottom:14px}@media print{.no-print{display:none}}"
              + "</style></head><body><div class=\"no-print\"><button onclick=\"window.print()\">Print / Save as PDF</button></div>");
        w.write("<h1>Release cycle report: " + esc(c.title()) + "</h1><div class=\"m\">Status " + esc(c.status) + " &middot; " + esc(c.startDate) + " to " + esc(c.endDate)
              + " &middot; Water available " + f(c.available) + " MCM &middot; Printed by WRD</div>");
        w.write("<table><thead><tr><th>Code</th><th>WUA</th><th>Approved</th><th>Released before</th><th>Proposed</th><th>Final scheduled</th><th>Actual</th><th>Remaining after</th></tr></thead><tbody>");
        BigDecimal tp = BigDecimal.ZERO, tf = BigDecimal.ZERO, ta = BigDecimal.ZERO, tap = BigDecimal.ZERO, tb = BigDecimal.ZERO, tr = BigDecimal.ZERO;
        for (Entry e : entries) {
            BigDecimal fin = e.finalMcm == null ? BigDecimal.ZERO : e.finalMcm, pro = e.proposed == null ? BigDecimal.ZERO : e.proposed;
            BigDecimal act = e.actual == null ? BigDecimal.ZERO : e.actual;
            BigDecimal rem = e.accepted.subtract(e.previous).max(BigDecimal.ZERO);
            BigDecimal after = rem.subtract(e.actual != null ? e.actual : fin).max(BigDecimal.ZERO);
            w.write("<tr><td>" + esc(e.wuaCode) + "</td><td>" + esc(e.wuaName) + "</td><td>" + f(e.accepted) + "</td><td>" + f(e.previous) + "</td><td>" + f(pro) + "</td><td>" + f(fin)
                  + "</td><td>" + (e.actual == null ? "&ndash;" : f(act)) + "</td><td>" + f(after) + "</td></tr>");
            tap = tap.add(e.accepted); tb = tb.add(e.previous); tp = tp.add(pro); tf = tf.add(fin); ta = ta.add(act); tr = tr.add(after);
        }
        w.write("</tbody><tfoot><tr><td></td><td>Total</td><td>" + f(tap) + "</td><td>" + f(tb) + "</td><td>" + f(tp) + "</td><td>" + f(tf) + "</td><td>" + f(ta) + "</td><td>" + f(tr) + "</td></tr></tfoot></table>");
        w.write("<p class=\"m\">Quantities in MCM. Proposed = system recommendation, Final scheduled = decision of WRD, Actual = recorded release.</p></body></html>");
    }

    // ------------------------------------------------------------------ season
    private void season(HttpServletRequest rq, HttpServletResponse rs) throws Exception {
        String s = WebUtil.str(rq, "season"); int y = WebUtil.intOr(WebUtil.str(rq, "year"), 0);
        if (s.isEmpty() || y == 0) { rs.sendError(HttpServletResponse.SC_BAD_REQUEST, "season and year are needed"); return; }
        PrintWriter w = csv(rs, "season-" + s + "-" + y + ".csv");
        w.write(Csv.line(Arrays.asList("WUA code", "WUA", "Entitlement (MCM)", "Approved (MCM)", "Released, closed cycles (MCM)", "Remaining (MCM)", "% of approved released")));
        for (ExtrasDao.Start st : ExtrasDao.startingPosition(s, y)) {
            double rem = Math.max(0, st.approved - st.releasedClosed);
            w.write(Csv.line(Arrays.asList(st.code, st.name, f(st.entitlement), f(st.approved), f(st.releasedClosed), f(rem), st.approved <= 0 ? "" : String.format(java.util.Locale.ROOT, "%.1f", st.releasedClosed / st.approved * 100))));
        }
    }

    // ------------------------------------------------------------------ scenario
    private void scenario(HttpServletRequest rq, HttpServletResponse rs) throws Exception {
        ScenarioEngine.Scenario sc = ExtrasDao.getScenario(WebUtil.intOr(WebUtil.str(rq, "id"), -1));
        String s = WebUtil.str(rq, "season"); int y = WebUtil.intOr(WebUtil.str(rq, "year"), 0);
        if (sc == null || s.isEmpty() || y == 0) { rs.sendError(HttpServletResponse.SC_BAD_REQUEST, "scenario, season and year are needed"); return; }
        ScenarioEngine.Result r = InsightsApiServlet.run(sc, s, y);
        PrintWriter w = csv(rs, "scenario-" + sc.name + "-" + s + "-" + y + ".csv");
        w.write(Csv.line(Arrays.asList("Scenario", sc.name, "Season", s + " " + y, "Rule", sc.rule.label, "Cycles", sc.cycles, "Normal water per cycle (MCM)", f(r.baseWater))));
        w.write(Csv.line(Arrays.asList("Cycle", "Supply (% of normal)", "Available (MCM)", "Allocated (MCM)", "Unallocated (MCM)")));
        for (ScenarioEngine.CycleRow c : r.cycles) { w.write(Csv.line(Arrays.asList(c.no, c.factorPct, f(c.available), f(c.allocated), f(c.unallocated)))); }
        w.write("\r\n");
        w.write(Csv.line(Arrays.asList("WUA code", "WUA", "Approved (MCM)", "Released before (MCM)", "Scheduled in scenario (MCM)", "Delivered in scenario (MCM)", "Remaining at season end (MCM)", "% of approved fulfilled")));
        for (ScenarioEngine.Row x : r.wuas) { w.write(Csv.line(Arrays.asList(x.code, x.name, f(x.approved), f(x.before), f(x.scheduled), f(x.actual), f(x.remaining), String.format(java.util.Locale.ROOT, "%.1f", x.pct)))); }
        w.write(Csv.line(Arrays.asList("", "Total", f(r.totalApproved), "", "", "", f(r.totalRemaining), String.format(java.util.Locale.ROOT, "%.1f", r.overallPct))));
    }

    // ------------------------------------------------------------------ audit log
    private void audit(HttpServletRequest rq, HttpServletResponse rs) throws Exception {
        List<Map<String, Object>> rows = ExtrasDao.auditSearch(WebUtil.str(rq, "from"), WebUtil.str(rq, "to"), WebUtil.str(rq, "user"), WebUtil.str(rq, "q"), 5000);
        PrintWriter w = csv(rs, "audit-log.csv");
        w.write(Csv.line(Arrays.asList("Time", "User", "Role", "WUA", "Method", "Path", "Action", "Details", "IP", "Status")));
        for (Map<String, Object> m : rows) {
            List<Object> l = new ArrayList<>(Arrays.asList(m.get("at"), m.get("user"), m.get("role"), m.get("wua"), m.get("method"), m.get("path"), m.get("action"), m.get("details"), m.get("ip"), m.get("status")));
            w.write(Csv.line(l));
        }
    }
}
