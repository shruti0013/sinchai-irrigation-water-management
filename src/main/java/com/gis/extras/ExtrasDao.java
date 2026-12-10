package com.gis.extras;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.gis.db.DamDAO;
import com.gis.db.DatabaseConnection;
import com.gis.db.ReleaseDAO;
import com.gis.db.ReleaseDAO.Cycle;
import com.gis.db.ReleaseDAO.Entry;
import com.gis.db.ReleaseDAO.Track;

/** Database access for the extras. Everything the assistant uses is read-only (SELECT); writes are only scenarios, positions, weather and the audit log. */
public final class ExtrasDao {
    private ExtrasDao() { }

    // ------------------------------------------------------------------ starting position of a season

    public static final class Start {
        public String code, name;
        public double approved, releasedClosed, position;
        public BigDecimal entitlement;
    }

    /** Approved quantity and closed-cycle release of every WUA that has entries in the season (cancelled cycles ignored). */
    public static List<Start> startingPosition(String season, int year) throws SQLException {
        Map<String, Double> pos = positions();
        Map<String, BigDecimal> ent = entitlements(season, year);
        List<Start> out = new ArrayList<>();
        for (Track t : ReleaseDAO.tracking(season, year)) {
            Start s = new Start();
            s.code = t.wuaCode; s.name = t.wuaName;
            s.approved = t.accepted == null ? 0 : t.accepted.doubleValue();
            s.releasedClosed = t.releasedClosed().doubleValue();
            s.position = pos.getOrDefault(t.wuaCode, 0.0);
            s.entitlement = ent.get(t.wuaCode);
            out.add(s);
        }
        return out;
    }

    public static List<FairAllocator.Wua> asWuas(List<Start> l) {
        List<FairAllocator.Wua> w = new ArrayList<>();
        for (Start s : l) { w.add(new FairAllocator.Wua(s.code, s.name, s.approved, s.releasedClosed, s.position)); }
        return w;
    }

    public static Map<String, BigDecimal> entitlements(String season, int year) throws SQLException {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        String sql = "SELECT wua_code, entitlement_mcm FROM water_entitlement WHERE active AND LOWER(TRIM(season)) = LOWER(?) AND season_year = ?";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, season); ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) { map.put(rs.getString(1), rs.getBigDecimal(2)); } }
        }
        return map;
    }

    // ------------------------------------------------------------------ tail-end positions

    public static Map<String, Double> positions() throws SQLException {
        Map<String, Double> m = new LinkedHashMap<>();
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT wua_code, position FROM wua_position");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) { m.put(rs.getString(1), rs.getDouble(2)); }
        }
        return m;
    }

    public static void savePosition(String code, double position) throws SQLException {
        String sql = "INSERT INTO wua_position (wua_code, position) VALUES (?, ?) ON CONFLICT (wua_code) DO UPDATE SET position = EXCLUDED.position";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, code); ps.setBigDecimal(2, BigDecimal.valueOf(Math.max(0, Math.min(1, position))).setScale(3, java.math.RoundingMode.HALF_UP));
            ps.executeUpdate();
        }
    }

    // ------------------------------------------------------------------ scenarios

    private static ScenarioEngine.Scenario mapScenario(ResultSet rs) throws SQLException {
        ScenarioEngine.Scenario s = new ScenarioEngine.Scenario();
        s.id = rs.getLong("scenario_id"); s.name = rs.getString("name"); s.kind = rs.getString("kind");
        s.supplyFactorPct = rs.getDouble("supply_factor_pct"); s.perCycleFactors = rs.getString("per_cycle_factors");
        s.cycles = rs.getInt("cycles"); s.baseWaterPerCycle = rs.getDouble("base_water_per_cycle");
        s.rule = FairAllocator.Rule.parse(rs.getString("rule")); s.efficiencyPct = rs.getDouble("efficiency_pct");
        s.minRelease = rs.getDouble("min_release"); s.tailBoost = rs.getDouble("tail_boost"); s.notes = rs.getString("notes");
        return s;
    }

    public static List<ScenarioEngine.Scenario> listScenarios() throws SQLException {
        List<ScenarioEngine.Scenario> l = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT * FROM scenario ORDER BY scenario_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) { l.add(mapScenario(rs)); }
        }
        return l;
    }

    public static ScenarioEngine.Scenario getScenario(long id) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT * FROM scenario WHERE scenario_id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? mapScenario(rs) : null; }
        }
    }

    /** Creates a scenario, or updates the one with the same id. Returns its id. */
    public static long saveScenario(ScenarioEngine.Scenario s, String user) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection()) {
            if (s.id > 0) {
                String up = "UPDATE scenario SET name=?, kind=?, supply_factor_pct=?, per_cycle_factors=?, cycles=?, base_water_per_cycle=?, rule=?, efficiency_pct=?, min_release=?, tail_boost=?, notes=? WHERE scenario_id=?";
                try (PreparedStatement ps = con.prepareStatement(up)) {
                    bind(ps, s); ps.setLong(12, s.id); ps.executeUpdate();
                }
                return s.id;
            }
            String ins = "INSERT INTO scenario (name, kind, supply_factor_pct, per_cycle_factors, cycles, base_water_per_cycle, rule, efficiency_pct, min_release, tail_boost, notes, created_by) "
                       + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?) RETURNING scenario_id";
            try (PreparedStatement ps = con.prepareStatement(ins)) {
                bind(ps, s); ps.setString(12, user);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getLong(1); }
            }
        }
    }

    private static void bind(PreparedStatement ps, ScenarioEngine.Scenario s) throws SQLException {
        ps.setString(1, s.name); ps.setString(2, s.kind); ps.setDouble(3, s.supplyFactorPct); ps.setString(4, s.perCycleFactors == null ? "" : s.perCycleFactors);
        ps.setInt(5, s.cycles); ps.setDouble(6, s.baseWaterPerCycle); ps.setString(7, s.rule.name()); ps.setDouble(8, s.efficiencyPct);
        ps.setDouble(9, s.minRelease); ps.setDouble(10, s.tailBoost); ps.setString(11, s.notes == null ? "" : s.notes);
    }

    public static void deleteScenario(long id) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement("DELETE FROM scenario WHERE scenario_id = ?")) {
            ps.setLong(1, id); ps.executeUpdate();
        }
    }

    /** Normal water per cycle for a season: the average water of its non-cancelled cycles, or 0 if there are none (then "just enough" is used). */
    public static double averageCycleWater(String season, int year) throws SQLException {
        double sum = 0; int n = 0;
        for (Cycle c : ReleaseDAO.cyclesOf(season, year)) {
            if (ReleaseDAO.CANCELLED.equals(c.status)) { continue; }
            sum += c.available.doubleValue(); n++;
        }
        return n == 0 ? 0 : sum / n;
    }

    // ------------------------------------------------------------------ risk flags

    /** {cyclesLeft, averageCycleWater, seasonEndEpochDay}. cyclesLeft = open cycles already planned + whole cycles that still fit before the season ends. */
    public static double[] seasonContext(String season, int year) throws SQLException {
        List<Cycle> cs = ReleaseDAO.cyclesOf(season, year);
        int open = 0, count = 0; long days = 0; double water = 0; LocalDate lastEnd = null;
        for (Cycle c : cs) {
            if (ReleaseDAO.CANCELLED.equals(c.status)) { continue; }
            count++; days += ChronoUnit.DAYS.between(c.startDate, c.endDate) + 1; water += c.available.doubleValue();
            if (!ReleaseDAO.CLOSED.equals(c.status)) { open++; }
            if (lastEnd == null || c.endDate.isAfter(lastEnd)) { lastEnd = c.endDate; }
        }
        double avgDays = count == 0 ? 7 : (double) days / count;
        LocalDate end = seasonEnd(season, year);
        LocalDate from = lastEnd == null || lastEnd.isBefore(LocalDate.now()) ? LocalDate.now() : lastEnd;
        double more = end == null ? 0 : Math.max(0, Math.floor(ChronoUnit.DAYS.between(from, end) / avgDays));
        return new double[] { open + more, count == 0 ? 0 : water / count, end == null ? 0 : end.toEpochDay() };
    }

    static LocalDate seasonEnd(String season, int year) throws SQLException {
        String sql = "SELECT start_month, end_month, end_day FROM season_calendar WHERE season = ?";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, season.toLowerCase(Locale.ROOT).trim());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) { return null; }
                int sm = rs.getInt(1), em = rs.getInt(2), ed = rs.getInt(3);
                int endYear = em < sm ? year + 1 : year;                          // a season that crosses New Year ends in the next year
                return LocalDate.of(endYear, em, Math.min(ed, LocalDate.of(endYear, em, 1).lengthOfMonth()));
            }
        }
    }

    public static List<RiskFlags.In> riskInputs(String season, int year) throws SQLException {
        List<RiskFlags.In> l = new ArrayList<>();
        for (Track t : ReleaseDAO.tracking(season, year)) {
            RiskFlags.In in = new RiskFlags.In();
            in.code = t.wuaCode; in.name = t.wuaName;
            in.approved = t.accepted == null ? 0 : t.accepted.doubleValue();
            in.releasedClosed = t.releasedClosed().doubleValue();
            List<Double> acts = new ArrayList<>();
            for (Entry e : t.byCycle.values()) {                                  // cycle order
                if (e.cycle != null && ReleaseDAO.CLOSED.equals(e.cycle.status) && e.actual != null) { acts.add(e.actual.doubleValue()); }
            }
            in.recentActuals = acts.size() > 3 ? new ArrayList<>(acts.subList(acts.size() - 3, acts.size())) : acts;
            l.add(in);
        }
        return l;
    }

    public static List<RiskFlags.Out> risk(String season, int year) throws SQLException {
        double[] ctx = seasonContext(season, year);
        return RiskFlags.assess(riskInputs(season, year), ctx[0], ctx[1]);
    }

    // ------------------------------------------------------------------ forecast

    /** Approved quantity of one WUA in every past season of the given type (cancelled cycles ignored). */
    public static List<DemandForecaster.Point> history(String wuaCode, String season) throws SQLException {
        Map<Integer, Double> rain = rainfall(season);
        String sql = "SELECT c.season_year, MAX(e.accepted_mcm) FROM release_entry e JOIN release_cycle c ON c.cycle_id = e.cycle_id "
                   + "WHERE e.wua_code = ? AND LOWER(c.season) = LOWER(?) AND c.status <> 'CANCELLED' AND e.accepted_mcm > 0 "
                   + "GROUP BY c.season_year ORDER BY c.season_year";
        List<DemandForecaster.Point> l = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, wuaCode); ps.setString(2, season);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { int y = rs.getInt(1); l.add(new DemandForecaster.Point(y, rs.getDouble(2), rain.get(y))); }
            }
        }
        return l;
    }

    public static Map<Integer, Double> rainfall(String season) throws SQLException {
        Map<Integer, Double> m = new LinkedHashMap<>();
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(
                "SELECT season_year, rainfall_mm FROM weather_season WHERE LOWER(season) = LOWER(?) AND rainfall_mm IS NOT NULL")) {
            ps.setString(1, season);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) { m.put(rs.getInt(1), rs.getDouble(2)); } }
        }
        return m;
    }

    public static void saveWeather(String season, int year, double rainMm) throws SQLException {
        String sql = "INSERT INTO weather_season (season, season_year, rainfall_mm) VALUES (LOWER(?), ?, ?) ON CONFLICT (season, season_year) DO UPDATE SET rainfall_mm = EXCLUDED.rainfall_mm";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, season.trim()); ps.setInt(2, year); ps.setBigDecimal(3, BigDecimal.valueOf(rainMm)); ps.executeUpdate();
        }
    }

    public static List<String[]> allWuas() throws SQLException {
        List<String[]> l = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT wua_code, COALESCE(wua_name, wua_code) FROM wua ORDER BY wua_code");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) { l.add(new String[] { rs.getString(1), rs.getString(2) }); }
        }
        return l;
    }

    // ------------------------------------------------------------------ audit log

    public static void audit(String user, String role, String wua, String method, String path, String action, String details, String ip, int status) {
        String sql = "INSERT INTO audit_log (username, role, wua_code, method, path, action, details, ip, status) VALUES (?,?,?,?,?,?,?,?,?)";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, user); ps.setString(2, role); ps.setString(3, wua); ps.setString(4, method); ps.setString(5, path);
            ps.setString(6, action); ps.setString(7, details); ps.setString(8, ip); ps.setInt(9, status);
            ps.executeUpdate();
        } catch (SQLException e) {
            System.err.println("[audit] could not write the audit log: " + e.getMessage());      // never break the request because of it
        }
    }

    public static List<Map<String, Object>> auditSearch(String from, String to, String user, String text, int limit) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT audit_id, at, username, role, wua_code, method, path, action, details, ip, status FROM audit_log WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (from != null && !from.isEmpty()) { sql.append(" AND at >= ?::date"); args.add(from); }
        if (to != null && !to.isEmpty()) { sql.append(" AND at < (?::date + 1)"); args.add(to); }
        if (user != null && !user.isEmpty()) { sql.append(" AND username ILIKE ?"); args.add("%" + user + "%"); }
        if (text != null && !text.isEmpty()) { sql.append(" AND (path ILIKE ? OR action ILIKE ? OR details ILIKE ?)"); args.add("%" + text + "%"); args.add("%" + text + "%"); args.add("%" + text + "%"); }
        sql.append(" ORDER BY audit_id DESC LIMIT ").append(Math.max(1, Math.min(limit, 5000)));
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql.toString())) {
            for (int i = 0; i < args.size(); i++) { ps.setObject(i + 1, args.get(i)); }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", rs.getLong(1)); Timestamp t = rs.getTimestamp(2); m.put("at", t == null ? "" : t.toString());
                    m.put("user", rs.getString(3)); m.put("role", rs.getString(4)); m.put("wua", rs.getString(5)); m.put("method", rs.getString(6));
                    m.put("path", rs.getString(7)); m.put("action", rs.getString(8)); m.put("details", rs.getString(9)); m.put("ip", rs.getString(10)); m.put("status", rs.getInt(11));
                    out.add(m);
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ assistant (read-only)

    public static final class AssistantDao implements AssistantEngine.AssistantData {
        @Override public List<List<String>> yearsWithPlans() throws SQLException {
            String sql = """
                SELECT DISTINCT season_year, INITCAP(TRIM(season)) AS season_name
                FROM release_plan_version
                WHERE season_year IS NOT NULL AND season IS NOT NULL
                ORDER BY season_year, season_name
                """;
            List<List<String>> rows = new ArrayList<>();
            try (Connection con = DatabaseConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(List.of(rs.getString(1), rs.getString(2)));
            }
            return rows;
        }
        @Override public List<List<String>> yearsWithoutPlans() throws SQLException {
            String sql = """
                WITH demand AS (
                    SELECT DISTINCT LOWER(TRIM(r.season)) AS season,
                        COALESCE(r.supply_year, EXTRACT(YEAR FROM r.submitted_at)::int) AS season_year
                    FROM water_request r
                    JOIN water_allocation a ON a.request_id = r.request_id
                    WHERE a.decision <> 'REJECTED' AND a.allocated_water_mcm > 0
                      AND COALESCE(r.status, 'PENDING') <> 'REJECTED' AND r.season IS NOT NULL
                )
                SELECT d.season_year, INITCAP(d.season) FROM demand d
                WHERE d.season_year IS NOT NULL AND NOT EXISTS (
                    SELECT 1 FROM release_plan_version p
                    WHERE LOWER(TRIM(p.season)) = d.season AND p.season_year = d.season_year
                )
                ORDER BY 1, 2
                """;
            List<List<String>> rows = new ArrayList<>();
            try (Connection con = DatabaseConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(List.of(rs.getString(1), rs.getString(2)));
            }
            return rows;
        }
        @Override public List<List<String>> yearlyReleases() throws SQLException {
            String sql = """
                SELECT c.season_year, COALESCE(SUM(e.final_mcm), 0), SUM(e.actual_mcm)
                FROM release_cycle c JOIN release_entry e ON e.cycle_id = c.cycle_id
                WHERE c.status <> 'CANCELLED' AND e.selected = TRUE
                GROUP BY c.season_year ORDER BY c.season_year
                """;
            List<List<String>> rows = new ArrayList<>();
            try (Connection con = DatabaseConnection.getConnection();
                 PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
                while (rs.next()) rows.add(List.of(rs.getString(1), rs.getString(2),
                        java.util.Objects.toString(rs.getBigDecimal(3), "Not recorded")));
            }
            return rows;
        }
        @Override public List<List<String>> cycleRelease(String code, String season, int year, int number) throws SQLException {
            List<List<String>> rows = new ArrayList<>();
            for (Cycle cycle : ReleaseDAO.cyclesOf(season, year)) {
                if (cycle.cycleNumber != number || ReleaseDAO.CANCELLED.equals(cycle.status)) continue;
                for (Entry entry : ReleaseDAO.getEntries(cycle.cycleId)) {
                    if (!entry.selected || !code.equals(entry.wuaCode)) continue;
                    rows.add(List.of(cycle.startDate + " to " + cycle.endDate, cycle.status,
                            java.util.Objects.toString(entry.proposed, "Not recorded"),
                            java.util.Objects.toString(entry.finalMcm, "Not recorded"),
                            java.util.Objects.toString(entry.actual, "Not recorded")));
                }
            }
            return rows;
        }
        @Override public List<List<String>> weeklyRelease(String code, LocalDate start, LocalDate end) throws SQLException {
            String sql = """
                SELECT c.season, c.season_year, c.cycle_number, c.start_date, c.end_date, c.status,
                       e.proposed_mcm, e.final_mcm, e.actual_mcm
                FROM release_cycle c JOIN release_entry e ON c.cycle_id = e.cycle_id
                WHERE e.wua_code = ? AND c.start_date <= ? AND c.end_date >= ?
                  AND c.status <> 'CANCELLED' AND e.selected = TRUE
                ORDER BY c.start_date, c.cycle_id
                """;
            List<List<String>> rows = new ArrayList<>();
            try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, code);
                ps.setObject(2, end);
                ps.setObject(3, start);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) rows.add(List.of(
                        rs.getString(1) + " " + rs.getInt(2) + " / " + rs.getInt(3),
                        rs.getString(4) + " to " + rs.getString(5), rs.getString(6),
                        java.util.Objects.toString(rs.getBigDecimal(7), "Not recorded"),
                        java.util.Objects.toString(rs.getBigDecimal(8), "Not recorded"),
                        java.util.Objects.toString(rs.getBigDecimal(9), "Not recorded")));
                }
            }
            return rows;
        }
        @Override public List<AssistantEngine.WuaRef> wuas() throws SQLException {
            List<AssistantEngine.WuaRef> l = new ArrayList<>();
            for (String[] w : allWuas()) { l.add(new AssistantEngine.WuaRef(w[0], w[1])); }
            return l;
        }
        @Override public String[] defaultSeason() throws SQLException {
            List<String[]> sy = ReleaseDAO.seasonYears();
            return sy.isEmpty() ? null : sy.get(0);
        }
        private AssistantEngine.Summary build(Track t, Map<String, BigDecimal> ent, String season, int year) throws SQLException {
            AssistantEngine.Summary s = new AssistantEngine.Summary();
            s.code = t.wuaCode; s.name = t.wuaName;
            s.approved = t.accepted == null ? 0 : t.accepted.doubleValue();
            s.requested = requested(t.wuaCode, season, year);
            s.released = t.releasedClosed().doubleValue();
            s.remaining = t.remaining().doubleValue();
            BigDecimal e = ent.get(t.wuaCode); s.entitlement = e == null ? 0 : e.doubleValue();
            for (Entry en : t.byCycle.values()) {
                if (en.cycle != null && !ReleaseDAO.CLOSED.equals(en.cycle.status) && en.finalMcm != null) { s.scheduledOpen += en.finalMcm.doubleValue(); }
            }
            return s;
        }
        @Override public AssistantEngine.Summary summary(String code, String season, int year) throws SQLException {
            Map<String, BigDecimal> ent = entitlements(season, year);
            for (Track t : ReleaseDAO.tracking(season, year)) { if (t.wuaCode.equals(code)) { return build(t, ent, season, year); } }
            BigDecimal e = ent.get(code);
            if (e == null) { return null; }
            AssistantEngine.Summary s = new AssistantEngine.Summary();
            s.code = code; s.entitlement = e.doubleValue();
            s.requested = requested(code, season, year);
            return s;
        }
        @Override public List<AssistantEngine.Summary> allSummaries(String season, int year) throws SQLException {
            Map<String, BigDecimal> ent = entitlements(season, year);
            List<AssistantEngine.Summary> l = new ArrayList<>();
            for (Track t : ReleaseDAO.tracking(season, year)) { l.add(build(t, ent, season, year)); }
            return l;
        }
        @Override public List<AssistantEngine.CycleRow> cycles(String season, int year) throws SQLException {
            List<AssistantEngine.CycleRow> l = new ArrayList<>();
            for (Cycle c : ReleaseDAO.cyclesOf(season, year)) {
                AssistantEngine.CycleRow r = new AssistantEngine.CycleRow();
                r.no = c.cycleNumber; r.start = String.valueOf(c.startDate); r.end = String.valueOf(c.endDate); r.status = c.status;
                r.available = c.available.doubleValue();
                for (Entry e : ReleaseDAO.getEntries(c.cycleId)) {
                    if (e.finalMcm != null) { r.scheduled += e.finalMcm.doubleValue(); }
                    if (e.actual != null) { r.actual += e.actual.doubleValue(); }
                }
                l.add(r);
            }
            return l;
        }
        @Override public AssistantEngine.DamRow dam() throws SQLException {
            List<DamDAO.Dam> dams = DamDAO.listDams();
            if (dams.isEmpty()) { return null; }
            DamDAO.Observation o = DamDAO.latest(dams.get(0).damId);
            if (o == null) { return null; }
            AssistantEngine.DamRow d = new AssistantEngine.DamRow();
            d.time = String.valueOf(o.obsTime); d.level = o.level.doubleValue(); d.live = o.live.doubleValue(); d.gross = o.gross.doubleValue();
            d.livePct = o.livePct == null ? 0 : o.livePct.doubleValue();
            d.prevLive = o.prevLive == null ? 0 : o.prevLive.doubleValue();
            d.prevPct = o.prevPct == null ? 0 : o.prevPct.doubleValue();
            return d;
        }
        @Override public int countWuas() throws SQLException {
            try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM wua"); ResultSet rs = ps.executeQuery()) {
                rs.next(); return rs.getInt(1);
            }
        }
        @Override public int countWuaUsers() throws SQLException {
            try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM users WHERE LOWER(TRIM(role))='wua'"); ResultSet rs = ps.executeQuery()) {
                rs.next(); return rs.getInt(1);
            }
        }
        @Override public int countWrdUsers() throws SQLException {
            try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM users WHERE LOWER(TRIM(role))='wrd'"); ResultSet rs = ps.executeQuery()) {
                rs.next(); return rs.getInt(1);
            }
        }
        @Override public double requested(String code, String season, int year) throws SQLException {
            String sql = "SELECT COALESCE(SUM(water_demand_mcm),0) FROM water_request WHERE wua_code=? "
                    + "AND LOWER(TRIM(season))=LOWER(?) AND COALESCE(supply_year, EXTRACT(YEAR FROM submitted_at)::int)=? "
                    + "AND UPPER(COALESCE(status,'')) <> 'REJECTED'";
            try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, code); ps.setString(2, season); ps.setInt(3, year);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getDouble(1); }
            }
        }
        @Override public List<RiskFlags.Out> risk(String season, int year) throws SQLException { return ExtrasDao.risk(season, year); }
    }
}
