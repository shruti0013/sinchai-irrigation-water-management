package com.gis.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.gis.db.ReleaseDAO;
import com.gis.db.ReleaseDAO.Cycle;
import com.gis.db.ReleaseDAO.Entry;
import com.gis.extras.AssistantEngine;
import com.gis.extras.DemandForecaster;
import com.gis.extras.ExtrasDao;
import com.gis.extras.FairAllocator;
import com.gis.extras.Json;
import com.gis.extras.RiskFlags;
import com.gis.extras.ScenarioEngine;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * JSON endpoints behind the Insights page (WRD only). Reads are GET; anything that writes is POST and needs the CSRF token.
 * The assistant can only call the read-only functions of ExtrasDao.AssistantDao.
 */
@WebServlet("/wrd/insights/api/*")
public class InsightsApiServlet extends HttpServlet {

    @Override protected void doGet(HttpServletRequest rq, HttpServletResponse rs) throws ServletException, IOException { handle(rq, rs, false); }
    @Override protected void doPost(HttpServletRequest rq, HttpServletResponse rs) throws ServletException, IOException { handle(rq, rs, true); }

    private void handle(HttpServletRequest rq, HttpServletResponse rs, boolean post) throws IOException {
        HttpSession session = WebUtil.requireRole(rq, rs, "wrd");
        if (session == null) { return; }
        rq.setCharacterEncoding("UTF-8");
        rs.setCharacterEncoding("UTF-8");
        rs.setContentType("application/json");
        rs.setHeader("Cache-Control", "no-store");
        String ep = rq.getPathInfo() == null ? "" : rq.getPathInfo().replaceFirst("^/", "");
        if (post && !WebUtil.csrfOk(rq, session)) { fail(rs, 403, "Your session token is out of date. Reload the page and try again."); return; }
        String user = String.valueOf(session.getAttribute("username"));
        try {
            Object out;
            switch (ep) {
                case "assistant-token": out = Map.of("csrf", WebUtil.csrf(session)); break;
                case "assistant/wuas": out = assistantWuas(); break;
                case "meta":            out = meta(session); break;
                case "assistant":       if (!post) { fail(rs, 405, "POST only"); return; } out = assistant(rq); break;
                case "forecast":        out = forecast(rq); break;
                case "weather":         if (!post) { fail(rs, 405, "POST only"); return; } out = weather(rq); break;
                case "scenarios":       out = scenarios(); break;
                case "scenario/save":   if (!post) { fail(rs, 405, "POST only"); return; } out = saveScenario(rq, user); break;
                case "scenario/delete": if (!post) { fail(rs, 405, "POST only"); return; } ExtrasDao.deleteScenario(lng(rq, "id")); out = ok(); break;
                case "scenario/run":    out = runScenario(rq); break;
                case "scenario/compare": out = compare(rq); break;
                case "cycles":          out = cycles(rq); break;
                case "optimise":        out = optimise(rq); break;
                case "optimise/apply":  if (!post) { fail(rs, 405, "POST only"); return; } out = apply(rq, user); break;
                case "position":        if (!post) { fail(rs, 405, "POST only"); return; } ExtrasDao.savePosition(WebUtil.str(rq, "code"), dbl(rq, "position", 0)); out = ok(); break;
                case "risk":            out = risk(rq); break;
                case "audit":           out = ExtrasDao.auditSearch(WebUtil.str(rq, "from"), WebUtil.str(rq, "to"), WebUtil.str(rq, "user"), WebUtil.str(rq, "q"), WebUtil.intOr(WebUtil.str(rq, "limit"), 200)); break;
                default: fail(rs, 404, "Unknown request"); return;
            }
            rs.getWriter().write(Json.of(out));
        } catch (BadInput e) {
            fail(rs, 400, e.getMessage());
        } catch (ReleaseDAO.ReleaseException e) {
            fail(rs, 400, e.getMessage());
        } catch (Exception e) {
            System.err.println("[insights] " + ep + " failed: " + e);
            fail(rs, 500, "That could not be done right now. Please try again; if it keeps happening, tell your administrator.");
        }
    }

    // ------------------------------------------------------------------ helpers

    static final class BadInput extends Exception { private static final long serialVersionUID = 1L; BadInput(String m) { super(m); } }

    private static void fail(HttpServletResponse rs, int code, String msg) throws IOException {
        rs.setStatus(code);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("error", msg);
        rs.getWriter().write(Json.of(m));
    }
    private static Map<String, Object> ok() { Map<String, Object> m = new LinkedHashMap<>(); m.put("ok", true); return m; }
    private static double dbl(HttpServletRequest rq, String n, double dflt) {
        try { String s = rq.getParameter(n); return s == null || s.trim().isEmpty() ? dflt : Double.parseDouble(s.trim().replace(',', '.')); } catch (NumberFormatException e) { return dflt; }
    }
    private static long lng(HttpServletRequest rq, String n) throws BadInput {
        try { return Long.parseLong(WebUtil.str(rq, n)); } catch (NumberFormatException e) { throw new BadInput("A number is needed for '" + n + "'."); }
    }
    private static String[] season(HttpServletRequest rq) throws Exception {
        String s = WebUtil.str(rq, "season"); int y = WebUtil.intOr(WebUtil.str(rq, "year"), 0);
        if (s.isEmpty() || y == 0) {
            List<String[]> sy = ReleaseDAO.seasonYears();
            if (sy.isEmpty()) { throw new BadInput("There are no release cycles yet."); }
            s = sy.get(0)[0]; y = Integer.parseInt(sy.get(0)[1]);
        }
        return new String[] { s, String.valueOf(y) };
    }

    // ------------------------------------------------------------------ endpoints

    private Object meta(HttpSession session) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("seasonYears", ReleaseDAO.seasonYears());
        List<Map<String, Object>> w = new ArrayList<>();
        for (String[] x : ExtrasDao.allWuas()) { Map<String, Object> o = new LinkedHashMap<>(); o.put("code", x[0]); o.put("name", x[1]); w.add(o); }
        m.put("wuas", w);
        List<Map<String, Object>> rules = new ArrayList<>();
        for (FairAllocator.Rule r : FairAllocator.Rule.values()) { Map<String, Object> o = new LinkedHashMap<>(); o.put("id", r.name()); o.put("label", r.label); rules.add(o); }
        m.put("rules", rules);
        m.put("csrf", WebUtil.csrf(session));
        return m;
    }

    private Object assistant(HttpServletRequest rq) {
        String q = WebUtil.str(rq, "q");
        if (q.length() > 300) { q = q.substring(0, 300); }
        AssistantEngine.Answer a = AssistantEngine.ask(q, new ExtrasDao.AssistantDao());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("ok", a.ok); m.put("handled", a.handled); m.put("text", a.text); m.put("columns", a.columns); m.put("rows", a.rows); m.put("used", a.used);
        return m;
    }

    private Object assistantWuas() throws Exception {
        List<Object> rows = new ArrayList<>();
        for (String[] w : ExtrasDao.allWuas()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("code", w[0]); item.put("name", w[1]); rows.add(item);
        }
        return rows;
    }

    private Object forecast(HttpServletRequest rq) throws Exception {
        String s = WebUtil.str(rq, "season"); int year = WebUtil.intOr(WebUtil.str(rq, "year"), 0);
        if (s.isEmpty() || year == 0) { String[] d = season(rq); s = d[0]; year = Integer.parseInt(d[1]); }
        double rainIn = dbl(rq, "rain", Double.NaN);
        Double rain = Double.isNaN(rainIn) ? null : rainIn;
        Map<String, BigDecimal> ent = ExtrasDao.entitlements(s, year);
        List<Object> rows = new ArrayList<>();
        for (String[] w : ExtrasDao.allWuas()) {
            List<DemandForecaster.Point> h = new ArrayList<>();
            for (DemandForecaster.Point p : ExtrasDao.history(w[0], s)) { if (p.year < year) { h.add(p); } }       // only seasons BEFORE the one to forecast
            BigDecimal cap = ent.get(w[0]);
            if (h.isEmpty() && cap == null) { continue; }
            DemandForecaster.Forecast f = DemandForecaster.forecast(h, cap == null ? null : cap.doubleValue(), rain);
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("code", w[0]); r.put("name", w[1]); r.put("entitlement", cap);
            List<Object> hist = new ArrayList<>();
            for (DemandForecaster.Point p : h) { Map<String, Object> o = new LinkedHashMap<>(); o.put("year", p.year); o.put("demand", p.demand); o.put("rain", p.rainMm); hist.add(o); }
            r.put("history", hist);
            r.put("value", f.value); r.put("low", f.low); r.put("high", f.high); r.put("method", f.method);
            r.put("confidence", f.confidence); r.put("note", f.note); r.put("seasons", f.seasons); r.put("mape", Double.isNaN(f.backtestMape) ? null : f.backtestMape);
            rows.add(r);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("season", s); m.put("year", year); m.put("rows", rows); m.put("rainfall", ExtrasDao.rainfall(s));
        return m;
    }

    private Object weather(HttpServletRequest rq) throws Exception {
        String s = WebUtil.str(rq, "season"); int y = WebUtil.intOr(WebUtil.str(rq, "year"), 0); double r = dbl(rq, "rain", -1);
        if (s.isEmpty() || y < 2000 || r < 0 || r > 10000) { throw new BadInput("Give a season, a year and a rainfall between 0 and 10000 mm."); }
        ExtrasDao.saveWeather(s, y, r);
        return ok();
    }

    private Object scenarios() throws Exception {
        List<Object> l = new ArrayList<>();
        for (ScenarioEngine.Scenario s : ExtrasDao.listScenarios()) { l.add(scenarioMap(s)); }
        return l;
    }

    private static Map<String, Object> scenarioMap(ScenarioEngine.Scenario s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.id); m.put("name", s.name); m.put("kind", s.kind); m.put("factor", s.supplyFactorPct); m.put("factors", s.perCycleFactors);
        m.put("cycles", s.cycles); m.put("base", s.baseWaterPerCycle); m.put("rule", s.rule.name()); m.put("efficiency", s.efficiencyPct);
        m.put("minRelease", s.minRelease); m.put("tailBoost", s.tailBoost); m.put("notes", s.notes);
        return m;
    }

    private Object saveScenario(HttpServletRequest rq, String user) throws Exception {
        ScenarioEngine.Scenario s = new ScenarioEngine.Scenario();
        s.id = WebUtil.str(rq, "id").isEmpty() ? 0 : lng(rq, "id");
        s.name = WebUtil.str(rq, "name");
        if (s.name.isEmpty() || s.name.length() > 80) { throw new BadInput("Give the scenario a name (up to 80 characters)."); }
        String kind = WebUtil.str(rq, "kind").toLowerCase();
        s.kind = kind.matches("normal|reduced|drought|seasonal") ? kind : "custom";
        s.supplyFactorPct = dbl(rq, "factor", 100);
        s.perCycleFactors = WebUtil.str(rq, "factors");
        for (double f : ScenarioEngine.parseFactors(s.perCycleFactors)) { if (f > 300) { throw new BadInput("A cycle factor above 300 % is not allowed."); } }
        s.cycles = WebUtil.intOr(WebUtil.str(rq, "cycles"), 4);
        s.baseWaterPerCycle = dbl(rq, "base", 0);
        s.rule = FairAllocator.Rule.parse(WebUtil.str(rq, "rule"));
        s.efficiencyPct = dbl(rq, "efficiency", 100);
        s.minRelease = dbl(rq, "minRelease", 0);
        s.tailBoost = dbl(rq, "tailBoost", 0);
        s.notes = WebUtil.str(rq, "notes");
        if (s.supplyFactorPct < 0 || s.supplyFactorPct > 300) { throw new BadInput("Supply must be between 0 and 300 % of normal."); }
        if (s.cycles < 0 || s.cycles > 60) { throw new BadInput("Cycles must be between 0 and 60."); }
        if (s.efficiencyPct < 0 || s.efficiencyPct > 100) { throw new BadInput("Delivery efficiency must be between 0 and 100 %."); }
        if (s.baseWaterPerCycle < 0 || s.minRelease < 0 || s.tailBoost < 0) { throw new BadInput("Water amounts cannot be negative."); }
        try {
            Map<String, Object> m = ok();
            m.put("id", ExtrasDao.saveScenario(s, user));
            return m;
        } catch (java.sql.SQLException e) {
            if ("23505".equals(e.getSQLState())) { throw new BadInput("A scenario with this name already exists."); }
            throw e;
        }
    }

    /** Runs one scenario against the real starting position of a season. */
    static ScenarioEngine.Result run(ScenarioEngine.Scenario sc, String season, int year) throws Exception {
        List<ExtrasDao.Start> st = ExtrasDao.startingPosition(season, year);
        if (sc.baseWaterPerCycle <= 0) {
            double avg = ExtrasDao.averageCycleWater(season, year);
            if (avg > 0) { sc.baseWaterPerCycle = avg; }              // "normal" = the average water of this season's cycles
        }
        return ScenarioEngine.run(sc, ExtrasDao.asWuas(st));
    }

    private static Map<String, Object> resultMap(ScenarioEngine.Result r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("scenario", scenarioMap(r.scenario)); m.put("baseWater", r.baseWater);
        List<Object> rows = new ArrayList<>();
        for (ScenarioEngine.Row w : r.wuas) {
            Map<String, Object> o = new LinkedHashMap<>();
            o.put("code", w.code); o.put("name", w.name); o.put("approved", w.approved); o.put("before", w.before); o.put("scheduled", w.scheduled);
            o.put("actual", w.actual); o.put("released", w.finalReleased); o.put("remaining", w.remaining); o.put("pct", w.pct);
            rows.add(o);
        }
        m.put("wuas", rows);
        List<Object> cs = new ArrayList<>();
        for (ScenarioEngine.CycleRow c : r.cycles) {
            Map<String, Object> o = new LinkedHashMap<>();
            o.put("no", c.no); o.put("factor", c.factorPct); o.put("available", c.available); o.put("allocated", c.allocated); o.put("unallocated", c.unallocated);
            cs.add(o);
        }
        m.put("cycles", cs);
        m.put("totalApproved", r.totalApproved); m.put("totalDelivered", r.totalDelivered); m.put("totalRemaining", r.totalRemaining);
        m.put("overallPct", r.overallPct); m.put("minPct", r.minPct); m.put("jain", r.jain);
        m.put("fulfilled", r.fulfilled); m.put("partial", r.partial); m.put("nothing", r.nothing);
        return m;
    }

    private Object runScenario(HttpServletRequest rq) throws Exception {
        String[] sy = season(rq);
        ScenarioEngine.Scenario sc = ExtrasDao.getScenario(lng(rq, "id"));
        if (sc == null) { throw new BadInput("That scenario no longer exists."); }
        Map<String, Object> m = resultMap(run(sc, sy[0], Integer.parseInt(sy[1])));
        m.put("season", sy[0]); m.put("year", Integer.parseInt(sy[1]));
        return m;
    }

    private Object compare(HttpServletRequest rq) throws Exception {
        String[] sy = season(rq); int year = Integer.parseInt(sy[1]);
        ScenarioEngine.Scenario a = ExtrasDao.getScenario(lng(rq, "a")), b = ExtrasDao.getScenario(lng(rq, "b"));
        if (a == null || b == null) { throw new BadInput("Choose two existing scenarios."); }
        ScenarioEngine.Result ra = run(a, sy[0], year), rb = run(b, sy[0], year);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("season", sy[0]); m.put("year", year);
        m.put("a", resultMap(ra)); m.put("b", resultMap(rb));
        m.put("difference", ScenarioEngine.difference(ra, rb));
        return m;
    }

    private Object cycles(HttpServletRequest rq) throws Exception {
        String[] sy = season(rq);
        List<Object> l = new ArrayList<>();
        for (Cycle c : ReleaseDAO.cyclesOf(sy[0], Integer.parseInt(sy[1]))) {
            if (ReleaseDAO.CANCELLED.equals(c.status)) { continue; }
            Map<String, Object> o = new LinkedHashMap<>();
            o.put("id", c.cycleId); o.put("no", c.cycleNumber); o.put("status", c.status); o.put("available", c.available);
            o.put("start", String.valueOf(c.startDate)); o.put("end", String.valueOf(c.endDate));
            l.add(o);
        }
        return l;
    }

    /** Compares every rule on the same cycle (or on the whole season if no cycle is given). */
    private Object optimise(HttpServletRequest rq) throws Exception {
        String[] sy = season(rq);
        double minRelease = Math.max(0, dbl(rq, "minRelease", 0)), tailBoost = Math.max(0, dbl(rq, "tailBoost", 0.5));
        Map<String, Double> pos = ExtrasDao.positions();
        List<FairAllocator.Wua> wuas = new ArrayList<>();
        BigDecimal water;
        Map<String, Object> m = new LinkedHashMap<>();
        String cid = WebUtil.str(rq, "cycleId");
        Map<String, Object> current = new LinkedHashMap<>();
        if (!cid.isEmpty()) {
            Cycle c = ReleaseDAO.getCycle((int) lng(rq, "cycleId"));
            if (c == null) { throw new BadInput("That cycle was not found."); }
            water = c.available;
            for (Entry e : ReleaseDAO.getEntries(c.cycleId)) {
                if (!e.selected) { continue; }                                      // only WUAs taking part in the cycle
                wuas.add(new FairAllocator.Wua(e.wuaCode, e.wuaName, e.accepted.doubleValue(), e.previous.doubleValue(), pos.getOrDefault(e.wuaCode, 0.0)));
                current.put(e.wuaCode, e.finalMcm == null ? BigDecimal.ZERO : e.finalMcm);
            }
            m.put("cycle", c.title() + " (" + c.status + ")"); m.put("draft", ReleaseDAO.DRAFT.equals(c.status));
        } else {
            double w = dbl(rq, "water", -1);
            water = BigDecimal.valueOf(w >= 0 ? w : ExtrasDao.averageCycleWater(sy[0], Integer.parseInt(sy[1])));
            wuas = ExtrasDao.asWuas(ExtrasDao.startingPosition(sy[0], Integer.parseInt(sy[1])));
        }
        m.put("water", water); m.put("minRelease", minRelease); m.put("tailBoost", tailBoost); m.put("current", current);
        List<Object> names = new ArrayList<>();
        for (FairAllocator.Wua w : wuas) {
            Map<String, Object> o = new LinkedHashMap<>(); o.put("code", w.code); o.put("name", w.name); o.put("approved", w.approved);
            o.put("before", w.before); o.put("remaining", w.remaining()); o.put("position", w.position); names.add(o);
        }
        m.put("wuas", names);
        List<Object> rules = new ArrayList<>();
        for (FairAllocator.Rule r : FairAllocator.Rule.values()) {
            FairAllocator.Result res = FairAllocator.allocate(r, water, wuas, minRelease, tailBoost);
            Map<String, Object> o = new LinkedHashMap<>();
            o.put("id", r.name()); o.put("label", r.label); o.put("release", res.release); o.put("pctAfter", res.pctAfter);
            o.put("toAllocate", res.toAllocate); o.put("unallocated", res.unallocated); o.put("minPct", res.minPct); o.put("jain", res.jain);
            rules.add(o);
        }
        m.put("rules", rules);
        return m;
    }

    /** Writes the result of one rule into the Final scheduled column of a DRAFT cycle (the normal validations of the cycle still apply). */
    private Object apply(HttpServletRequest rq, String user) throws Exception {
        Cycle c = ReleaseDAO.getCycle((int) lng(rq, "cycleId"));
        if (c == null) { throw new BadInput("That cycle was not found."); }
        if (!ReleaseDAO.DRAFT.equals(c.status)) { throw new BadInput("Only a Draft cycle can be changed. This cycle is " + c.status + "."); }
        FairAllocator.Rule rule = FairAllocator.Rule.parse(WebUtil.str(rq, "rule"));
        Map<String, Double> pos = ExtrasDao.positions();
        List<Entry> entries = ReleaseDAO.getEntries(c.cycleId);
        List<FairAllocator.Wua> wuas = new ArrayList<>();
        for (Entry e : entries) {
            if (e.selected) { wuas.add(new FairAllocator.Wua(e.wuaCode, e.wuaName, e.accepted.doubleValue(), e.previous.doubleValue(), pos.getOrDefault(e.wuaCode, 0.0))); }
        }
        FairAllocator.Result res = FairAllocator.allocate(rule, c.available, wuas, Math.max(0, dbl(rq, "minRelease", 0)), Math.max(0, dbl(rq, "tailBoost", 0.5)));
        Map<Integer, BigDecimal> values = new LinkedHashMap<>();
        for (Entry e : entries) { values.put(e.entryId, res.release.getOrDefault(e.wuaCode, BigDecimal.ZERO)); }
        ReleaseDAO.saveFinal(c.cycleId, values, user);
        Map<String, Object> m = ok();
        m.put("message", "Final scheduled quantities of " + c.title() + " were set with the rule '" + rule.label + "'. Open the cycle to review them.");
        return m;
    }

    private Object risk(HttpServletRequest rq) throws Exception {
        String[] sy = season(rq); int year = Integer.parseInt(sy[1]);
        double[] ctx = ExtrasDao.seasonContext(sy[0], year);
        List<Object> rows = new ArrayList<>();
        for (RiskFlags.Out o : RiskFlags.assess(ExtrasDao.riskInputs(sy[0], year), ctx[0], ctx[1])) {
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("code", o.code); r.put("name", o.name); r.put("level", o.level); r.put("approved", o.approved); r.put("released", o.released);
            r.put("remaining", o.remaining); r.put("perCycle", o.perCycle); r.put("projected", o.projected); r.put("shortfall", o.shortfall);
            r.put("coverage", o.coverage); r.put("reason", o.reason);
            rows.add(r);
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("season", sy[0]); m.put("year", year); m.put("cyclesLeft", ctx[0]); m.put("avgCycleWater", ctx[1]);
        m.put("seasonEnd", ctx[2] > 0 ? java.time.LocalDate.ofEpochDay((long) ctx[2]).toString() : null);
        m.put("rows", rows);
        return m;
    }
}
