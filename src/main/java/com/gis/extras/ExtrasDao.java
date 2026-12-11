package com.gis.extras;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.gis.db.DamDAO;
import com.gis.db.DatabaseConnection;
import com.gis.db.ReleaseDAO;
import com.gis.db.ReleaseDAO.Cycle;
import com.gis.db.ReleaseDAO.Entry;
import com.gis.db.ReleaseDAO.Track;

/** Read-only database queries used by the assistant, plus best-effort audit logging. */
public final class ExtrasDao {
    private ExtrasDao() { }

    public static Map<String, BigDecimal> entitlements(String season, int year) throws SQLException {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        String sql = "SELECT wua_code, entitlement_mcm FROM water_entitlement WHERE active AND LOWER(TRIM(season)) = LOWER(?) AND season_year = ?";
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, season); ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) { while (rs.next()) { map.put(rs.getString(1), rs.getBigDecimal(2)); } }
        }
        return map;
    }


    public static List<String[]> allWuas() throws SQLException {
        List<String[]> l = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection(); PreparedStatement ps = con.prepareStatement("SELECT wua_code, COALESCE(wua_name, wua_code) FROM wua ORDER BY wua_code");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) { l.add(new String[] { rs.getString(1), rs.getString(2) }); }
        }
        return l;
    }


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
    }
}
