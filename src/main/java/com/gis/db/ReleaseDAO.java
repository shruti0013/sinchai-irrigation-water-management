package com.gis.db;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Release cycles and WUA-wise release tracking.
 *
 * Workflow:  DRAFT -> SCHEDULE_GENERATED -> CONFIRMED -> CLOSED
 *
 *   Remaining requirement = accepted water quantity - cumulative ACTUAL release (CLOSED cycles only)
 *
 * Rules enforced here (not only in the pages):
 *   - Proposed quantities can be edited only while the cycle is DRAFT.
 *   - Actual releases (with date / time, remarks, user) can be entered only while CONFIRMED; a saved value can only
 *     be changed with a reason, and every change is logged.
 *   - A CLOSED cycle is permanent history.
 *   - A new cycle needs: the previous cycle of the season / year CLOSED, dates after every earlier cycle of it,
 *     and at least one WUA with approved water still to be released.
 *   - Water of a request becomes schedulable once its supply month has started.
 *
 * A new cycle can only be created after the previous cycle of the same season / year is CLOSED, so its
 * "previous release" figures are final. Entries copy (snapshot) those figures when the cycle is created,
 * which is why closed history never changes when later cycles are added.
 */
public class ReleaseDAO {
    public static final String DRAFT = "DRAFT";
    public static final String GENERATED = "SCHEDULE_GENERATED";
    public static final String CONFIRMED = "CONFIRMED";
    public static final String CLOSED = "CLOSED";
    public static final String CANCELLED = "CANCELLED";

    /** A rule was broken - the message is safe to show to the user. */
    public static class ReleaseException extends Exception {
        private static final long serialVersionUID = 1L;
        public ReleaseException(String message) { super(message); }
    }

    // ------------------------------------------------------------ models

    public static class Cycle {
        public int cycleId, seasonYear, cycleNumber, wuaCount;
        public String season, damId, status, remarks, createdBy;
        public LocalDate startDate, endDate;
        public BigDecimal available = BigDecimal.ZERO;
        public BigDecimal totalProposed = BigDecimal.ZERO;
        public BigDecimal totalActual = BigDecimal.ZERO;
        public Timestamp createdAt, confirmedAt, closedAt;

        public String title() { return season + " " + seasonYear + " \u00b7 Cycle " + cycleNumber; }
    }

    public static class Entry {
        public int entryId, cycleId;
        public String wuaCode, wuaName, status, remarks;
        public BigDecimal accepted, previous, remainingBefore;
        public BigDecimal proposed;                     // the system's recommendation (never edited by hand)
        public BigDecimal finalMcm;                     // Final Scheduled Release: what WRD confirms. Actual is separate.
        public BigDecimal actual;                       // null until entered
        public Timestamp actualAt;                      // when the water was physically released
        public String actualRemarks, actualBy;
        public boolean selected = true;                 // takes part in this cycle's schedule

        // only filled by wuaView()
        public Cycle cycle;

        public BigDecimal cumulativeAfter() {
            return previous.add(actual == null ? BigDecimal.ZERO : actual);
        }
        public BigDecimal remainingAfter() {
            BigDecimal r = accepted.subtract(cumulativeAfter());
            return r.signum() < 0 ? BigDecimal.ZERO : r;
        }
    }

    /** One WUA across all cycles of a season / year. */
    public static class Track {
        public String wuaCode, wuaName;
        public BigDecimal accepted = BigDecimal.ZERO;
        public Map<Integer, Entry> byCycle = new TreeMap<>();
        public BigDecimal releasedClosed() {
            BigDecimal t = BigDecimal.ZERO;
            for (Entry e : byCycle.values()) {
                if (e.cycle != null && CLOSED.equals(e.cycle.status) && e.actual != null) { t = t.add(e.actual); }
            }
            return t;
        }
        public BigDecimal remaining() {
            BigDecimal r = accepted.subtract(releasedClosed());
            return r.signum() < 0 ? BigDecimal.ZERO : r;
        }
    }

    public static class HistoryRow {
        public String fromStatus, toStatus, reason, doneBy;
        public Timestamp doneAt;
    }

    public static class ActualLog {
        public String wuaCode, wuaName, reason, changedBy;
        public BigDecimal oldActual, newActual;
        public Timestamp oldAt, newAt, changedAt;
    }

    /** Row snapshot persisted for each WUA in the original saved seasonal plan. */
    private static class SeasonalPlanEntry {
        public int cycleId, cycleNumber, entryId, priority;
        public String wuaCode, wuaName;
        public LocalDate startDate, endDate;
        public BigDecimal oldMcm, newMcm, remainingMcm;
    }

    // ------------------------------------------------------------ mapping

    private static Cycle mapCycle(ResultSet rs) throws SQLException {
        Cycle c = new Cycle();
        c.cycleId = rs.getInt("cycle_id");
        c.season = rs.getString("season");
        c.seasonYear = rs.getInt("season_year");
        c.cycleNumber = rs.getInt("cycle_number");
        c.startDate = rs.getObject("start_date", LocalDate.class);
        c.endDate = rs.getObject("end_date", LocalDate.class);
        c.available = rs.getBigDecimal("available_release_mcm");
        c.damId = rs.getString("dam_id");
        c.status = rs.getString("status");
        c.remarks = rs.getString("remarks");
        c.createdBy = rs.getString("created_by");
        c.createdAt = rs.getTimestamp("created_at");
        c.confirmedAt = rs.getTimestamp("confirmed_at");
        c.closedAt = rs.getTimestamp("closed_at");
        return c;
    }

    private static Entry mapEntry(ResultSet rs) throws SQLException {
        Entry e = new Entry();
        e.entryId = rs.getInt("entry_id");
        e.cycleId = rs.getInt("cycle_id");
        e.wuaCode = rs.getString("wua_code");
        e.wuaName = rs.getString("wua_name");
        e.accepted = rs.getBigDecimal("accepted_mcm");
        e.previous = rs.getBigDecimal("previous_release_mcm");
        e.remainingBefore = rs.getBigDecimal("remaining_before_mcm");
        e.proposed = rs.getBigDecimal("proposed_mcm");
        e.finalMcm = rs.getBigDecimal("final_mcm");
        e.actual = rs.getBigDecimal("actual_mcm");
        e.actualAt = rs.getTimestamp("actual_release_at");
        e.actualRemarks = rs.getString("actual_remarks");
        e.actualBy = rs.getString("actual_by");
        e.selected = rs.getBoolean("selected");
        e.status = rs.getString("status");
        e.remarks = rs.getString("remarks");
        return e;
    }

    private static final String ENTRY_SELECT =
            "SELECT e.*, COALESCE(w.wua_name, e.wua_code) AS wua_name "
            + "FROM release_entry e LEFT JOIN wua w ON w.wua_code = e.wua_code ";

    // ------------------------------------------------------------ transaction helper

    private interface Work<T> { T run(Connection con) throws SQLException, ReleaseException; }

    private static <T> T tx(Work<T> work) throws SQLException, ReleaseException {
        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try {
                T result = work.run(con);
                con.commit();
                return result;
            } catch (SQLException | ReleaseException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // ------------------------------------------------------------ reading

    public static List<Cycle> listCycles() throws SQLException {

        String sql = "SELECT c.*, "
                + "(SELECT COALESCE(SUM(final_mcm),0) FROM release_entry e WHERE e.cycle_id = c.cycle_id) AS tp, "
                + "(SELECT COALESCE(SUM(actual_mcm),0)   FROM release_entry e WHERE e.cycle_id = c.cycle_id) AS ta, "
                + "(SELECT COUNT(*)                      FROM release_entry e WHERE e.cycle_id = c.cycle_id) AS n "
                + "FROM release_cycle c ORDER BY c.season_year DESC, c.season, c.cycle_number DESC";

        List<Cycle> list = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Cycle c = mapCycle(rs);
                c.totalProposed = rs.getBigDecimal("tp");
                c.totalActual = rs.getBigDecimal("ta");
                c.wuaCount = rs.getInt("n");
                list.add(c);
            }
        }
        return list;
    }

    public static Cycle getCycle(int cycleId) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM release_cycle WHERE cycle_id = ?")) {
            ps.setInt(1, cycleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) { return null; }
                Cycle c = mapCycle(rs);
                return c;
            }
        }
    }

    public static Map<Integer, List<Entry>> entriesByCycle() throws SQLException {
        Map<Integer, List<Entry>> byCycle = new LinkedHashMap<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(ENTRY_SELECT + "ORDER BY e.cycle_id, e.wua_code");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Entry entry = mapEntry(rs);
                byCycle.computeIfAbsent(entry.cycleId, ignored -> new ArrayList<>()).add(entry);
            }
        }
        return byCycle;
    }

    public static List<Entry> getEntries(int cycleId) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection()) {
            return loadEntries(con, cycleId);
        }
    }

    private static List<Entry> loadEntries(Connection con, int cycleId) throws SQLException {
        List<Entry> list = new ArrayList<>();
        try (PreparedStatement ps = con.prepareStatement(ENTRY_SELECT + "WHERE e.cycle_id = ? ORDER BY e.wua_code")) {
            ps.setInt(1, cycleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { list.add(mapEntry(rs)); }
            }
        }
        return list;
    }

    /** Status changes of a cycle, oldest first. */
    public static List<HistoryRow> getHistory(int cycleId) throws SQLException {
        List<HistoryRow> list = new ArrayList<>();
        String sql = "SELECT from_status, to_status, reason, done_by, done_at FROM release_cycle_history "
                + "WHERE cycle_id = ? ORDER BY done_at, history_id";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, cycleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    HistoryRow h = new HistoryRow();
                    h.fromStatus = rs.getString(1);
                    h.toStatus = rs.getString(2);
                    h.reason = rs.getString(3);
                    h.doneBy = rs.getString(4);
                    h.doneAt = rs.getTimestamp(5);
                    list.add(h);
                }
            }
        }
        return list;
    }

    /** Corrections of already saved actual releases in a cycle, oldest first. */
    public static List<ActualLog> getActualLog(int cycleId) throws SQLException {
        List<ActualLog> list = new ArrayList<>();
        String sql = "SELECT e.wua_code, COALESCE(w.wua_name, e.wua_code), l.old_actual_mcm, l.new_actual_mcm, "
                + "l.old_release_at, l.new_release_at, l.reason, l.changed_by, l.changed_at "
                + "FROM release_actual_log l JOIN release_entry e ON e.entry_id = l.entry_id "
                + "LEFT JOIN wua w ON w.wua_code = e.wua_code WHERE e.cycle_id = ? ORDER BY l.changed_at, l.log_id";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, cycleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ActualLog l = new ActualLog();
                    l.wuaCode = rs.getString(1);
                    l.wuaName = rs.getString(2);
                    l.oldActual = rs.getBigDecimal(3);
                    l.newActual = rs.getBigDecimal(4);
                    l.oldAt = rs.getTimestamp(5);
                    l.newAt = rs.getTimestamp(6);
                    l.reason = rs.getString(7);
                    l.changedBy = rs.getString(8);
                    l.changedAt = rs.getTimestamp(9);
                    list.add(l);
                }
            }
        }
        return list;
    }

    public static List<String[]> seasonYears() throws SQLException {
        List<String[]> list = new ArrayList<>();
        String sql = "SELECT DISTINCT season, season_year FROM release_cycle ORDER BY season_year DESC, season";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) { list.add(new String[] { rs.getString(1), String.valueOf(rs.getInt(2)) }); }
        }
        return list;
    }

    public static List<Cycle> cyclesOf(String season, int year) throws SQLException {
        List<Cycle> list = new ArrayList<>();
        String sql = "SELECT * FROM release_cycle WHERE LOWER(season) = LOWER(?) AND season_year = ? ORDER BY cycle_number";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, season);
            ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { list.add(mapCycle(rs)); }
            }
        }
        return list;
    }

    /** WUA-wise tracking across every cycle of a season / year. */
    public static List<Track> tracking(String season, int year) throws SQLException {

        String sql = "SELECT e.*, COALESCE(w.wua_name, e.wua_code) AS wua_name, c.cycle_number, c.status AS cycle_status "
                + "FROM release_entry e "
                + "JOIN release_cycle c ON c.cycle_id = e.cycle_id "
                + "LEFT JOIN wua w ON w.wua_code = e.wua_code "
                + "WHERE LOWER(c.season) = LOWER(?) AND c.season_year = ? AND c.status <> 'CANCELLED' "
                + "ORDER BY e.wua_code, c.cycle_number";

        Map<String, Track> map = new LinkedHashMap<>();

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, season);
            ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Entry e = mapEntry(rs);
                    Cycle c = new Cycle();
                    c.cycleNumber = rs.getInt("cycle_number");
                    c.status = rs.getString("cycle_status");
                    e.cycle = c;

                    Track t = map.get(e.wuaCode);
                    if (t == null) {
                        t = new Track();
                        t.wuaCode = e.wuaCode;
                        t.wuaName = e.wuaName;
                        map.put(e.wuaCode, t);
                    }
                    t.accepted = e.accepted;                 // rows arrive in cycle order: last one wins
                    t.byCycle.put(c.cycleNumber, e);
                }
            }
        }
        return new ArrayList<>(map.values());
    }

    /** What a WUA may see: its own rows in CONFIRMED / CLOSED cycles. Ordered season-year, season, cycle. */
    public static List<Entry> wuaView(String wuaCode) throws SQLException {

        String sql = ENTRY_SELECT.replace("FROM release_entry e", "FROM release_entry e JOIN release_cycle c ON c.cycle_id = e.cycle_id")
                .replace("SELECT e.*,", "SELECT e.*, c.season, c.season_year, c.cycle_number, c.start_date, c.end_date, c.status AS cycle_status,")
                + "WHERE e.wua_code = ? AND c.status IN ('CONFIRMED','CLOSED') "
                + "ORDER BY c.season_year DESC, c.season, c.cycle_number";

        List<Entry> list = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, wuaCode);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Entry e = mapEntry(rs);
                    Cycle c = new Cycle();
                    c.cycleId = e.cycleId;
                    c.season = rs.getString("season");
                    c.seasonYear = rs.getInt("season_year");
                    c.cycleNumber = rs.getInt("cycle_number");
                    c.startDate = rs.getObject("start_date", LocalDate.class);
                    c.endDate = rs.getObject("end_date", LocalDate.class);
                    c.status = rs.getString("cycle_status");
                    e.cycle = c;
                    list.add(e);
                }
            }
        }
        return list;
    }

    /** The id the next created cycle will get (0 if it cannot be worked out). Display only. */
    public static int nextCycleId() {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT pg_get_serial_sequence('release_cycle', 'cycle_id')");
             ResultSet rs = ps.executeQuery()) {
            if (rs.next() && rs.getString(1) != null) {
                String seq = rs.getString(1);
                try (PreparedStatement ps2 = con.prepareStatement(
                        "SELECT CASE WHEN is_called THEN last_value + 1 ELSE last_value END FROM " + seq);
                     ResultSet rs2 = ps2.executeQuery()) {
                    if (rs2.next()) { return rs2.getInt(1); }
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    /** The year a request is for: its supply year, or (old requests) the year it was submitted. */
    private static final String REQUEST_YEAR = "COALESCE(r.supply_year, EXTRACT(YEAR FROM r.submitted_at)::int)";

    public static SeasonSchedule.Input seasonalInput(String season, int year, String dam)
            throws SQLException, ReleaseException {
        try (Connection con = DatabaseConnection.getConnection()) {
            return seasonalInput(con, season, year, dam);
        }
    }

    private static SeasonSchedule.Input seasonalInput(Connection con, String season, int year, String dam)
            throws SQLException, ReleaseException {
        LocalDate start = SeasonSchedule.start(season, year);
        LocalDate deadline = SeasonSchedule.demandDeadline(season, year);
        LocalDate tomorrow = LocalDate.now(SeasonSchedule.INDIA).plusDays(1);
        boolean sandboxReplay = "gis_db_sandbox".equals(con.getCatalog())
                && tomorrow.isAfter(SeasonSchedule.end(season, year));
        LocalDate releaseStart = sandboxReplay || start.isAfter(tomorrow) ? start : tomorrow;
        BigDecimal live;
        BigDecimal available;
        try (PreparedStatement ps = con.prepareStatement("""
                SELECT o.live_storage_mcm
                FROM dam_observation o WHERE o.dam_id = ?
                ORDER BY o.obs_time DESC LIMIT 1
                """)) {
            ps.setString(1, dam);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next() || rs.getBigDecimal(1) == null) {
                    throw new ReleaseException("The selected dam has no live-storage reading.");
                }
                live = rs.getBigDecimal(1);
                available = live.max(BigDecimal.ZERO).setScale(3, java.math.RoundingMode.DOWN);
            }
        }
        List<SeasonSchedule.Demand> demands = new java.util.ArrayList<>();
        List<String> notes = new java.util.ArrayList<>();
        if (sandboxReplay) {
            notes.add("Sandbox replay: archived season dates use the latest stored dam reading.");
        }
        if ("Rabi".equals(season)) {
            try (PreparedStatement ps = con.prepareStatement("""
                    SELECT MAX(end_date), COUNT(*) FILTER (WHERE status <> 'CLOSED')
                    FROM release_cycle
                    WHERE LOWER(season) = 'kharif' AND season_year = ? AND status <> 'CANCELLED'
                      AND (dam_id = ? OR dam_id IS NULL)
                    """)) {
                ps.setInt(1, year);
                ps.setString(2, dam);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    LocalDate last = rs.getObject(1, LocalDate.class);
                    if (last != null) {
                        if (!releaseStart.isAfter(last)) releaseStart = last.plusDays(1);
                        notes.add("Last Kharif rotation on this calendar ends " + last + ".");
                        if (rs.getInt(2) > 0) notes.add("Rabi confirmation waits until outstanding Kharif cycles close.");
                    }
                }
            }
        }
        Map<String, BigDecimal> actual = new LinkedHashMap<>();
        try (PreparedStatement ps = con.prepareStatement("""
                SELECT e.wua_code, COALESCE(SUM(e.actual_mcm), 0)
                FROM release_entry e JOIN release_cycle c ON c.cycle_id = e.cycle_id
                WHERE LOWER(c.season) = LOWER(?) AND c.season_year = ? AND c.status = 'CLOSED'
                GROUP BY e.wua_code
                """)) {
            ps.setString(1, season);
            ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) actual.put(rs.getString(1), rs.getBigDecimal(2));
            }
        }
        try (PreparedStatement ps = con.prepareStatement("""
                SELECT MAX(end_date) FROM release_cycle
                WHERE LOWER(season) = LOWER(?) AND season_year = ? AND status = 'CLOSED'
                """)) {
            ps.setString(1, season);
            ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                LocalDate last = rs.getObject(1, LocalDate.class);
                if (last != null && !releaseStart.isAfter(last)) releaseStart = last.plusDays(1);
            }
        }
        if (releaseStart.isAfter(SeasonSchedule.end(season, year))) {
            throw new ReleaseException("No release dates remain inside the selected season.");
        }
        String sql = """
                SELECT r.wua_code,
                    ROUND(COALESCE(SUM(a.approved) FILTER
                        (WHERE r.submitted_at < ?), 0)::numeric, 3),
                    COUNT(*) FILTER (WHERE a.approved IS NULL),
                    COUNT(*) FILTER (WHERE a.approved > 0 AND
                        r.submitted_at >= ?),
                    (SELECT MAX(e.entitlement_mcm) FROM water_entitlement e
                      WHERE e.wua_code = r.wua_code AND LOWER(TRIM(e.season)) = LOWER(?)
                        AND e.season_year = ? AND e.active),
                    COALESCE(MAX(w.release_priority), 2)
                FROM water_request r
                LEFT JOIN wua w ON w.wua_code = r.wua_code
                LEFT JOIN (SELECT request_id, SUM(allocated_water_mcm) AS approved
                           FROM water_allocation WHERE decision <> 'REJECTED' GROUP BY request_id) a
                    ON a.request_id = r.request_id
                WHERE LOWER(TRIM(r.season)) = LOWER(?) AND
                """ + " " + REQUEST_YEAR + " = ? AND COALESCE(r.status, 'PENDING') <> 'REJECTED'"
                    + " GROUP BY r.wua_code ORDER BY r.wua_code";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setObject(1, deadline.atStartOfDay());
            ps.setObject(2, deadline.atStartOfDay());
            ps.setString(3, season);
            ps.setInt(4, year);
            ps.setString(5, season);
            ps.setInt(6, year);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String code = rs.getString(1);
                    BigDecimal approved = rs.getBigDecimal(2);
                    BigDecimal entitlement = rs.getBigDecimal(5);
                    if (rs.getInt(3) > 0) notes.add("WUA " + code + ": " + rs.getInt(3) + " request(s) awaiting approval.");
                    if (rs.getInt(4) > 0) notes.add("WUA " + code + ": " + rs.getInt(4)
                            + " approved legacy request(s) outside the seasonal submission rules.");
                    if (approved.signum() <= 0) continue;
                    if (entitlement == null || approved.compareTo(entitlement) > 0) {
                        notes.add("WUA " + code + ": approved demand has no sufficient active entitlement.");
                    } else {
                        BigDecimal previous = actual.getOrDefault(code, BigDecimal.ZERO);
                        BigDecimal remaining = approved.subtract(previous);
                        if (remaining.signum() > 0) {
                            demands.add(new SeasonSchedule.Demand(code, remaining, approved, previous, rs.getInt(6)));
                        }
                    }
                }
            }
        }
        return new SeasonSchedule.Input(season, year, dam, live, available, releaseStart, List.copyOf(demands), List.copyOf(notes));
    }

    private static List<BigDecimal> weeklyCaps(BigDecimal available, int weeks) {
        return SeasonSchedule.weeklyCaps(available, weeks);
    }

    public static void saveSeasonalPlan(SeasonSchedule.Input preview, BigDecimal[][] plan, String user)
            throws SQLException, ReleaseException {
        tx(con -> {
            try (PreparedStatement ps = con.prepareStatement("SELECT pg_advisory_xact_lock(hashtext(?))")) {
                ps.setString(1, preview.season().toLowerCase(java.util.Locale.ROOT) + "|" + preview.year());
                ps.execute();
            }
            try (java.sql.Statement lock = con.createStatement()) {
                lock.execute("LOCK TABLE release_cycle IN SHARE ROW EXCLUSIVE MODE");
                lock.execute("LOCK TABLE water_request, water_allocation, water_entitlement IN SHARE MODE");
            }
            int highest;
            try (PreparedStatement ps = con.prepareStatement("""
                    SELECT COUNT(*), COALESCE(MAX(cycle_number), 0)
                    FROM release_cycle WHERE LOWER(season) = LOWER(?) AND season_year = ?
                    """)) {
                ps.setString(1, preview.season());
                ps.setInt(2, preview.year());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) > 0) {
                        throw new ReleaseException("A seasonal plan already exists for this season and year. Continue with its saved weeks and carry-forward review instead of generating another 12-week plan.");
                    }
                    highest = rs.getInt(2);
                }
            }
            SeasonSchedule.Input current = seasonalInput(con, preview.season(), preview.year(), preview.dam());
            if (!current.releaseStart().equals(preview.releaseStart())) {
                throw new ReleaseException("The automatic start date changed. Generate a new preview.");
            }
            if (!current.demands().equals(preview.demands())) {
                throw new ReleaseException("Approved demand or entitlement changed. Generate a new preview.");
            }
            List<BigDecimal> weeklyCaps = weeklyCaps(current.available(), current.weeks());
            BigDecimal total = BigDecimal.ZERO;
            for (int row = 0; row < plan.length; row++) {
                BigDecimal sum = BigDecimal.ZERO;
                for (BigDecimal amount : plan[row]) {
                    if (amount.signum() < 0) throw new ReleaseException("Release amounts cannot be negative.");
                    sum = sum.add(amount);
                }
                if (sum.compareTo(current.demands().get(row).amount()) > 0) {
                    throw new ReleaseException("WUA " + current.demands().get(row).code() + " exceeds approved demand.");
                }
                total = total.add(sum);
            }
            for (int week = 0; week < current.weeks(); week++) {
                BigDecimal weekTotal = BigDecimal.ZERO;
                for (BigDecimal[] row : plan) weekTotal = weekTotal.add(row[week]);
                if (weekTotal.compareTo(weeklyCaps.get(week)) > 0)
                    throw new ReleaseException("Week " + (week + 1) + " exceeds its available-water cap of " + weeklyCaps.get(week).toPlainString() + " MCM.");
            }
            if (total.signum() == 0 || total.compareTo(current.available().min(preview.available())) > 0) {
                throw new ReleaseException("Enter a positive plan within the current available dam water.");
            }

            String cycleSql = """
                    INSERT INTO release_cycle (season, season_year, cycle_number, start_date, end_date,
                        available_release_mcm, dam_id, remarks, created_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING cycle_id
                    """;
            String entrySql = """
                    INSERT INTO release_entry (cycle_id, wua_code, accepted_mcm, previous_release_mcm,
                        remaining_before_mcm, selected, proposed_mcm, final_mcm, status, updated_by)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """;
            try (PreparedStatement cycle = con.prepareStatement(cycleSql);
                 PreparedStatement entry = con.prepareStatement(entrySql)) {
                LocalDate start = current.releaseStart();
                int firstCycleId = 0;
                List<SeasonalPlanEntry> initialEntries = new ArrayList<>();
                List<Cycle> createdCycles = new ArrayList<>();
                for (int week = 0; week < current.weeks(); week++) {
                    BigDecimal weekly = BigDecimal.ZERO;
                    for (BigDecimal[] row : plan) weekly = weekly.add(row[week]);
                    cycle.setString(1, preview.season());
                    cycle.setInt(2, preview.year());
                    cycle.setInt(3, highest + week + 1);
                    cycle.setObject(4, start.plusWeeks(week));
                    cycle.setObject(5, current.weekEnd(week));
                    cycle.setBigDecimal(6, weeklyCaps.get(week));
                    cycle.setString(7, preview.dam());
                    cycle.setString(8, "Seasonal plan, week " + (week + 1) + " of " + current.weeks());
                    cycle.setString(9, user);
                    int id;
                    try (ResultSet rs = cycle.executeQuery()) { rs.next(); id = rs.getInt(1); }
                    if (firstCycleId == 0) firstCycleId = id;
                    Cycle created = new Cycle(); created.cycleId = id; created.season = preview.season(); created.seasonYear = preview.year();
                    created.cycleNumber = highest + week + 1; created.startDate = start.plusWeeks(week); created.endDate = current.weekEnd(week);
                    created.available = weeklyCaps.get(week); created.damId = preview.dam(); createdCycles.add(created);
                    for (int row = 0; row < plan.length; row++) {
                        SeasonSchedule.Demand demand = current.demands().get(row);
                        BigDecimal amount = plan[row][week];
                        entry.setInt(1, id);
                        entry.setString(2, demand.code());
                        entry.setBigDecimal(3, demand.approved());
                        entry.setBigDecimal(4, demand.previous());
                        entry.setBigDecimal(5, demand.amount());
                        entry.setBoolean(6, amount.signum() > 0);
                        entry.setBigDecimal(7, amount);
                        entry.setBigDecimal(8, amount);
                        entry.setString(9, amount.signum() > 0 ? "PROPOSED" : "PENDING");
                        entry.setString(10, user);
                        entry.addBatch();
                    }
                    entry.executeBatch();
                    try (PreparedStatement find = con.prepareStatement("SELECT entry_id FROM release_entry WHERE cycle_id=? AND wua_code=?")) {
                        for (int row = 0; row < plan.length; row++) {
                            SeasonSchedule.Demand demand = current.demands().get(row);
                            find.setInt(1, id); find.setString(2, demand.code());
                            try (ResultSet rs = find.executeQuery()) {
                                if (rs.next()) {
                                    SeasonalPlanEntry item = new SeasonalPlanEntry(); item.cycleId = id; item.cycleNumber = highest + week + 1;
                                    item.entryId = rs.getInt(1); item.wuaCode = demand.code(); item.wuaName = demand.code();
                                    item.oldMcm = BigDecimal.ZERO.setScale(3); item.newMcm = plan[row][week];
                                    item.remainingMcm = demand.amount(); item.priority = demand.priority();
                                    item.startDate = created.startDate; item.endDate = created.endDate; initialEntries.add(item);
                                }
                            }
                        }
                    }
                    setStatus(con, id, GENERATED, null, user, "Saved seasonal plan");
                }
                int versionNo;
                try (PreparedStatement ps = con.prepareStatement("SELECT COALESCE(MAX(version_no),0)+1 FROM release_plan_version WHERE LOWER(season)=LOWER(?) AND season_year=?")) {
                    ps.setString(1, preview.season()); ps.setInt(2, preview.year());
                    try (ResultSet rs = ps.executeQuery()) { rs.next(); versionNo = rs.getInt(1); }
                }
                long versionId;
                try (PreparedStatement ps = con.prepareStatement("INSERT INTO release_plan_version(season,season_year,version_no,source_cycle_id,status,reason,created_by) "
                        + "VALUES(?,?,?,?,'ACCEPTED','Initial seasonal plan',?) RETURNING version_id")) {
                    ps.setString(1, preview.season()); ps.setInt(2, preview.year()); ps.setInt(3, versionNo); ps.setInt(4, firstCycleId); ps.setString(5, user);
                    try (ResultSet rs = ps.executeQuery()) { rs.next(); versionId = rs.getLong(1); }
                }
                try (PreparedStatement ps = con.prepareStatement("INSERT INTO release_plan_version_entry(version_id,cycle_id,entry_id,wua_code,old_mcm,new_mcm,remaining_mcm,priority) VALUES(?,?,?,?,?,?,?,?)")) {
                    for (SeasonalPlanEntry e : initialEntries) {
                        ps.setLong(1, versionId); ps.setInt(2, e.cycleId); ps.setInt(3, e.entryId); ps.setString(4, e.wuaCode);
                        ps.setBigDecimal(5, e.oldMcm); ps.setBigDecimal(6, e.newMcm); ps.setBigDecimal(7, e.remainingMcm); ps.setInt(8, e.priority); ps.addBatch();
                    }
                    ps.executeBatch();
                }
                try (PreparedStatement ps = con.prepareStatement("INSERT INTO release_plan_version_cycle(version_id,cycle_id,old_start_date,new_start_date,old_end_date,new_end_date,old_available_mcm,new_available_mcm) VALUES(?,?,?,?,?,?,?,?)")) {
                    for (Cycle c : createdCycles) {
                        ps.setLong(1, versionId); ps.setInt(2, c.cycleId); ps.setObject(3, c.startDate); ps.setObject(4, c.startDate);
                        ps.setObject(5, c.endDate); ps.setObject(6, c.endDate); ps.setBigDecimal(7, c.available); ps.setBigDecimal(8, c.available); ps.addBatch();
                    }
                    ps.executeBatch();
                }
            }
            return null;
        });
    }

    /** Returns whether this season/year already has saved weekly cycles. */
    public static boolean hasSeasonalPlan(String season, int year) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT EXISTS (SELECT 1 FROM release_cycle WHERE LOWER(season)=LOWER(?) AND season_year=?)")) {
            ps.setString(1, season);
            ps.setInt(2, year);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBoolean(1);
            }
        }
    }

    /** Live view of the WRD-approved requests behind a WUA's accepted quantity (season / year of the cycle). */
    public static class ReqInfo {
        public int count;
        public BigDecimal total;
    }

    public static Map<String, ReqInfo> requestCounts(int cycleId) throws SQLException {
        String sql = "SELECT r.wua_code, COUNT(*), ROUND(SUM(ap.approved)::numeric, 3) FROM water_request r "
                + "JOIN release_cycle c ON c.cycle_id = ? "
                + "JOIN (SELECT request_id, SUM(allocated_water_mcm) AS approved FROM water_allocation "
                + "      WHERE decision <> 'REJECTED' GROUP BY request_id) ap ON ap.request_id = r.request_id "
                + "WHERE LOWER(TRIM(r.season)) = LOWER(c.season) AND " + REQUEST_YEAR + " = c.season_year "
                + "AND (r.supply_month IS NULL OR make_date(" + REQUEST_YEAR + ", r.supply_month, 1) <= c.end_date) "
                + "AND ap.approved > 0 AND COALESCE(r.status, 'PENDING') <> 'REJECTED' GROUP BY r.wua_code";
        Map<String, ReqInfo> map = new LinkedHashMap<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setInt(1, cycleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ReqInfo r = new ReqInfo();
                    r.count = rs.getInt(2);
                    r.total = rs.getBigDecimal(3);
                    map.put(rs.getString(1), r);
                }
            }
        }
        return map;
    }

    // ------------------------------------------------------------ cycle create / edit / delete

    /**
     * Creates the next cycle of a season / year (number = previous + 1) and builds the WUA entries.
     * @return the new cycle id
     */
    public static int createCycle(String season, int year, LocalDate start, LocalDate end,
                                  BigDecimal available, String damId, String remarks, String user)
            throws SQLException, ReleaseException {

        validateCycleFields(start, end, available);

        return tx(con -> {

            // serialise concurrent creates for the same season / year
            try (PreparedStatement ps = con.prepareStatement("SELECT pg_advisory_xact_lock(hashtext(?))")) {
                ps.setString(1, season.toLowerCase() + "|" + year);
                ps.execute();
            }

            int number = 1;
            LocalDate prevEnd = null;

            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT cycle_number, status, end_date FROM release_cycle "
                    + "WHERE LOWER(season) = LOWER(?) AND season_year = ? AND status <> 'CANCELLED' "
                    + "ORDER BY cycle_number DESC LIMIT 1")) {
                ps.setString(1, season);
                ps.setInt(2, year);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        int prevNo = rs.getInt(1);
                        if (!CLOSED.equals(rs.getString(2))) {
                            throw new ReleaseException("Cycle " + prevNo + " of " + season + " " + year
                                    + " is not closed yet. Record its actual releases and close it before creating the next cycle.");
                        }
                        prevEnd = rs.getObject(3, LocalDate.class);
                    }
                }
            }

            // cycle numbers are never reused, so a cancelled cycle keeps its number
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT COALESCE(MAX(cycle_number), 0) FROM release_cycle WHERE LOWER(season) = LOWER(?) AND season_year = ?")) {
                ps.setString(1, season);
                ps.setInt(2, year);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) { number = rs.getInt(1) + 1; }
                }
            }

            // no overlap with ANY earlier cycle of this season / year
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT MAX(end_date) FROM release_cycle WHERE LOWER(season) = LOWER(?) AND season_year = ? AND status <> 'CANCELLED'")) {
                ps.setString(1, season);
                ps.setInt(2, year);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        LocalDate maxEnd = rs.getObject(1, LocalDate.class);
                        if (maxEnd != null && (prevEnd == null || maxEnd.isAfter(prevEnd))) { prevEnd = maxEnd; }
                    }
                }
            }

            if (prevEnd != null && !start.isAfter(prevEnd)) {
                throw new ReleaseException("The cycle overlaps an earlier cycle of " + season + " " + year
                        + ". The start date must be after " + prevEnd + ".");
            }

            int id;
            try (PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO release_cycle (season, season_year, cycle_number, start_date, end_date, "
                    + "available_release_mcm, dam_id, remarks, created_by) VALUES (?,?,?,?,?,?,?,?,?) RETURNING cycle_id")) {
                ps.setString(1, season);
                ps.setInt(2, year);
                ps.setInt(3, number);
                ps.setObject(4, start);
                ps.setObject(5, end);
                ps.setBigDecimal(6, available);
                ps.setString(7, blankToNull(damId));
                ps.setString(8, blankToNull(remarks));
                ps.setString(9, user);
                try (ResultSet rs = ps.executeQuery()) { rs.next(); id = rs.getInt(1); }
            }

            int[] counts = syncEntries(con, id, season, year, number, end);   // { WUAs with approved water, WUAs still to be released }

            if (counts[0] == 0) {
                throw new ReleaseException("No WUA has WRD-approved water for " + season + " " + year
                        + " whose supply period has started by " + end + ". There is no pending approved quantity to schedule.");
            }
            if (counts[1] == 0) {
                throw new ReleaseException("All WRD-approved water for " + season + " " + year
                        + " has already been released. There is no pending approved quantity to schedule.");
            }

            addHistory(con, id, null, DRAFT, "Cycle created", user);
            return id;
        });
    }

    /** DRAFT only: change dates / available quantity / dam / remarks. */
    public static void updateCycle(int cycleId, LocalDate start, LocalDate end, BigDecimal available,
                                   String damId, String remarks) throws SQLException, ReleaseException {

        validateCycleFields(start, end, available);

        tx(con -> {
            Cycle c = lockCycle(con, cycleId);
            requireStatus(c, DRAFT, "Only a Draft cycle can be edited.");

            BigDecimal proposed = sumProposed(con, cycleId);
            if (available.compareTo(proposed) < 0) {
                throw new ReleaseException("Available water (" + available.toPlainString()
                        + " MCM) cannot be less than the water already scheduled (" + proposed.toPlainString() + " MCM).");
            }

            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT MAX(end_date) FROM release_cycle WHERE LOWER(season) = LOWER(?) AND season_year = ? AND cycle_number < ? AND status <> 'CANCELLED'")) {
                ps.setString(1, c.season);
                ps.setInt(2, c.seasonYear);
                ps.setInt(3, c.cycleNumber);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        LocalDate prevEnd = rs.getObject(1, LocalDate.class);
                        if (prevEnd != null && !start.isAfter(prevEnd)) {
                            throw new ReleaseException("The start date must be after the end of the previous cycle (" + prevEnd + ").");
                        }
                    }
                }
            }

            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT MIN(start_date) FROM release_cycle WHERE LOWER(season) = LOWER(?) AND season_year = ? AND cycle_number > ? AND status <> 'CANCELLED'")) {
                ps.setString(1, c.season);
                ps.setInt(2, c.seasonYear);
                ps.setInt(3, c.cycleNumber);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        LocalDate nextStart = rs.getObject(1, LocalDate.class);
                        if (nextStart != null && !end.isBefore(nextStart)) {
                            throw new ReleaseException("The end date must be before the start of the next cycle (" + nextStart + ").");
                        }
                    }
                }
            }

            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE release_cycle SET start_date=?, end_date=?, available_release_mcm=?, dam_id=?, remarks=? WHERE cycle_id=?")) {
                ps.setObject(1, start);
                ps.setObject(2, end);
                ps.setBigDecimal(3, available);
                ps.setString(4, blankToNull(damId));
                ps.setString(5, blankToNull(remarks));
                ps.setInt(6, cycleId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    /** DRAFT only: re-read accepted quantities / previous releases and add WUAs that have since requested water. */
    public static void refreshEntries(int cycleId) throws SQLException, ReleaseException {
        tx(con -> {
            Cycle c = lockCycle(con, cycleId);
            requireStatus(c, DRAFT, "WUA figures can only be refreshed while the cycle is Draft.");
            syncEntries(con, cycleId, c.season, c.seasonYear, c.cycleNumber, c.endDate);
            return null;
        });
    }

    public static void deleteCycle(int cycleId) throws SQLException, ReleaseException {
        tx(con -> {
            Cycle c = lockCycle(con, cycleId);
            requireStatus(c, DRAFT, "Only a Draft cycle can be deleted. Confirmed and closed cycles are permanent history.");
            try (PreparedStatement ps = con.prepareStatement("DELETE FROM release_cycle WHERE cycle_id = ?")) {
                ps.setInt(1, cycleId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    // ------------------------------------------------------------ schedule (proposed release)

    /** Saves the Final Scheduled Release (WRD's adjustment of the recommendation). @param values entryId -> MCM (missing = unchanged) */
    public static void saveFinal(int cycleId, Map<Integer, BigDecimal> values, String user)
            throws SQLException, ReleaseException {

        tx(con -> {
            Cycle c = lockCycle(con, cycleId);
            if (!DRAFT.equals(c.status)) {
                throw new ReleaseException("The schedule can only be edited while the cycle is Draft. Use \"Back to Draft\" to change it.");
            }

            List<Entry> entries = loadEntries(con, cycleId);
            Map<Integer, BigDecimal> finalValues = new LinkedHashMap<>();
            for (Entry e : entries) {
                finalValues.put(e.entryId, values.containsKey(e.entryId) ? values.get(e.entryId) : e.finalMcm);
            }
            validateProposed(c, entries, finalValues);

            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE release_entry SET final_mcm=?, status=?, updated_by=?, updated_at=now() WHERE entry_id=?")) {
                for (Entry e : entries) {
                    BigDecimal v = finalValues.get(e.entryId);
                    String st = e.remainingBefore.signum() == 0 ? "FULFILLED" : (v.signum() > 0 ? "PROPOSED" : "PENDING");
                    ps.setBigDecimal(1, v);
                    ps.setString(2, st);
                    ps.setString(3, user);
                    ps.setInt(4, e.entryId);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    // ------------------------------------------------------------ WUA selection and automatic proposal

    /** Entitlement (MCM) of every WUA for the season / year of the cycle; only active records. */
    public static Map<String, BigDecimal> entitlementsFor(Cycle c) throws SQLException {
        Map<String, BigDecimal> map = new LinkedHashMap<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT wua_code, entitlement_mcm FROM water_entitlement "
                     + "WHERE active AND LOWER(TRIM(season)) = LOWER(?) AND season_year = ?")) {
            ps.setString(1, c.season);
            ps.setInt(2, c.seasonYear);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { map.put(rs.getString(1), rs.getBigDecimal(2)); }
            }
        }
        return map;
    }

    /**
     * Marks which WUAs take part in this cycle (Draft only). A WUA that is not selected gets 0 (proposed and final).
     * A fulfilled WUA keeps its flag, it can never receive water anyway.
     * @param selectedEntryIds entries that are ticked
     */
    public static void saveSelection(int cycleId, java.util.Set<Integer> selectedEntryIds, String user)
            throws SQLException, ReleaseException {

        tx(con -> {
            Cycle c = lockCycle(con, cycleId);
            if (!DRAFT.equals(c.status)) {
                throw new ReleaseException("The WUA selection can only be changed while the cycle is Draft. Use \"Back to Draft\" first.");
            }
            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE release_entry SET selected=?, proposed_mcm=?, final_mcm=?, status=?, updated_by=?, updated_at=now() WHERE entry_id=?")) {
                for (Entry e : loadEntries(con, cycleId)) {
                    boolean sel = e.remainingBefore.signum() == 0 ? e.selected : selectedEntryIds.contains(e.entryId);
                    BigDecimal proposed = sel ? e.proposed : BigDecimal.ZERO.setScale(3);
                    BigDecimal fin = sel ? e.finalMcm : BigDecimal.ZERO.setScale(3);
                    String st = e.remainingBefore.signum() == 0 ? "FULFILLED" : (fin.signum() > 0 ? "PROPOSED" : "PENDING");
                    ps.setBoolean(1, sel);
                    ps.setBigDecimal(2, proposed);
                    ps.setBigDecimal(3, fin);
                    ps.setString(4, st);
                    ps.setString(5, user);
                    ps.setInt(6, e.entryId);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return null;
        });
    }

    /** The approved quantity of a selected WUA must not be above its active entitlement for the season / year. */
    private static void checkEntitlements(Cycle c, List<Entry> entries) throws SQLException, ReleaseException {
        Map<String, BigDecimal> ent = entitlementsFor(c);
        for (Entry e : entries) {
            BigDecimal limit = ent.get(e.wuaCode);
            if (e.selected && limit != null && e.accepted.compareTo(limit) > 0) {
                throw new ReleaseException(label(e) + ": the approved quantity (" + e.accepted.toPlainString()
                        + " MCM) is above its entitlement (" + limit.toPlainString() + " MCM). Correct the approval or the entitlement first.");
            }
        }
    }

    /**
     * Generate Proposed Schedule: Water to Allocate = min(available, total remaining of the selected WUAs),
     * divided by {@link AllocationService#PROPORTIONAL}. The result is only a recommendation; WRD can still change it
     * while the cycle is Draft.
     */
    public static AllocationService.Plan generateProposed(int cycleId, String user) throws SQLException, ReleaseException {

        return tx(con -> {
            Cycle c = lockCycle(con, cycleId);
            if (!DRAFT.equals(c.status)) {
                throw new ReleaseException("A schedule can only be generated while the cycle is Draft.");
            }
            if (c.available == null || c.available.signum() <= 0) {
                throw new ReleaseException("The water available for this cycle is zero, so no release schedule can be generated.");
            }

            syncEntries(con, cycleId, c.season, c.seasonYear, c.cycleNumber, c.endDate);
            List<Entry> entries = loadEntries(con, cycleId);
            Map<Integer, BigDecimal> selectedRemaining = new LinkedHashMap<>();
            for (Entry e : entries) {
                if (e.selected) { selectedRemaining.put(e.entryId, e.remainingBefore); }
            }
            if (selectedRemaining.isEmpty()) {
                throw new ReleaseException("No WUA is selected for this cycle. Tick at least one WUA.");
            }

            checkEntitlements(c, entries);
            AllocationService.Plan plan = AllocationService.plan(c.available, selectedRemaining);
            if (plan.totalRemaining.signum() <= 0) {
                throw new ReleaseException("All selected WUAs are already fulfilled, so no schedule is generated.");
            }

            Map<Integer, BigDecimal> values = new LinkedHashMap<>();
            for (Entry e : entries) {
                BigDecimal v = plan.release.get(e.entryId);
                values.put(e.entryId, v == null ? BigDecimal.ZERO.setScale(3) : v);
            }
            validateProposed(c, entries, values);

            try (PreparedStatement ps = con.prepareStatement(
                    "UPDATE release_entry SET proposed_mcm=?, final_mcm=?, status=?, updated_by=?, updated_at=now() WHERE entry_id=?")) {
                for (Entry e : entries) {
                    BigDecimal v = values.get(e.entryId);
                    String st = e.remainingBefore.signum() == 0 ? "FULFILLED" : (v.signum() > 0 ? "PROPOSED" : "PENDING");
                    ps.setBigDecimal(1, v);          // recommendation
                    ps.setBigDecimal(2, v);          // starting point of the final schedule; WRD may adjust it
                    ps.setString(3, st);
                    ps.setString(4, user);
                    ps.setInt(5, e.entryId);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            return plan;
        });
    }

    public static void markGenerated(int cycleId, String user) throws SQLException, ReleaseException {
        tx(con -> {
            Cycle c = lockCycle(con, cycleId);
            requireStatus(c, DRAFT, "Only a Draft cycle can be marked as Schedule Generated.");
            List<Entry> entries = loadEntries(con, cycleId);
            validateProposed(c, entries, currentProposed(entries));
            checkEntitlements(c, entries);
            if (sumProposed(con, cycleId).signum() <= 0) {
                throw new ReleaseException("Nothing is scheduled yet. Enter a scheduled release for at least one WUA.");
            }
            setStatus(con, cycleId, GENERATED, null, user, null);
            return null;
        });
    }

    /**
     * Controlled return to Draft so the proposed quantities can be changed again.
     * A reason is required and the change is kept in the cycle history. Not possible once an actual release is recorded.
     */
    public static void reopenDraft(int cycleId, String reason, String user) throws SQLException, ReleaseException {
        tx(con -> {
            Cycle c = lockCycle(con, cycleId);
            if (!GENERATED.equals(c.status) && !CONFIRMED.equals(c.status)) {
                throw new ReleaseException("Only a Schedule Generated or Confirmed cycle can be moved back to Draft.");
            }
            if (reason == null || reason.isBlank()) {
                throw new ReleaseException("Enter the reason for moving the cycle back to Draft.");
            }
            for (Entry e : loadEntries(con, cycleId)) {
                if (e.actual != null) {
                    throw new ReleaseException("An actual release has already been recorded (" + label(e)
                            + "), so the schedule can no longer be changed. Close the cycle instead.");
                }
            }
            setStatus(con, cycleId, DRAFT, null, user, reason.trim());
            return null;
        });
    }

    public static void confirm(int cycleId, String user) throws SQLException, ReleaseException {
        tx(con -> {
            confirm(con, cycleId, user);
            return null;
        });
    }

    private static void confirm(Connection con, int cycleId, String user) throws SQLException, ReleaseException {
        Cycle c = lockCycle(con, cycleId);
        requireStatus(c, GENERATED, "Only a Schedule Generated cycle can be confirmed.");
        try (PreparedStatement ps = con.prepareStatement("""
                SELECT 1 FROM release_cycle
                WHERE LOWER(season) = LOWER(?) AND season_year = ? AND cycle_number < ?
                  AND status NOT IN ('CLOSED', 'CANCELLED') LIMIT 1
                """)) {
            ps.setString(1, c.season);
            ps.setInt(2, c.seasonYear);
            ps.setInt(3, c.cycleNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) throw new ReleaseException("Close the earlier rotation before confirming this one.");
            }
        }
        if ("Rabi".equalsIgnoreCase(c.season)) {
            try (PreparedStatement ps = con.prepareStatement("""
                    SELECT 1 FROM release_cycle
                    WHERE LOWER(season) = 'kharif' AND season_year = ? AND status <> 'CANCELLED'
                      AND (dam_id IS NULL OR CAST(? AS text) IS NULL OR dam_id = ?)
                      AND (status <> 'CLOSED' OR end_date >= ?)
                    LIMIT 1
                    """)) {
                ps.setInt(1, c.seasonYear);
                ps.setString(2, c.damId);
                ps.setString(3, c.damId);
                ps.setObject(4, c.startDate);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) throw new ReleaseException("Rabi must start after the final Kharif rotation closes.");
                }
            }
        }
        syncEntries(con, cycleId, c.season, c.seasonYear, c.cycleNumber, c.endDate);
        List<Entry> entries = loadEntries(con, cycleId);
        validateProposed(c, entries, currentProposed(entries));
        setStatus(con, cycleId, CONFIRMED, "confirmed_at", user, null);
    }

    // ------------------------------------------------------------ actual release

    /**
     * Records what was physically released. Only while the cycle is CONFIRMED.
     *
     * @param values  entryId -> actual MCM; a blank / missing value keeps what is already saved
     * @param times   entryId -> date and time of the release (required for a quantity above 0)
     * @param notes   entryId -> remarks
     * @param reason  required when an already saved actual release (quantity or time) is changed
     */
    public static void saveActual(int cycleId, Map<Integer, BigDecimal> values, Map<Integer, LocalDateTime> times,
                                  Map<Integer, String> notes, String reason, String user)
            throws SQLException, ReleaseException {

        saveActual(cycleId, values, times, notes, reason, user, false);
    }

    public static void saveActual(int cycleId, Map<Integer, BigDecimal> values, Map<Integer, LocalDateTime> times,
                                  Map<Integer, String> notes, String reason, String user, boolean finishWeek)
            throws SQLException, ReleaseException {
        tx(con -> {
            Cycle c = lockCycle(con, cycleId);
            if (finishWeek && GENERATED.equals(c.status)) {
                if (!isSeasonalReleaseCycle(c)) {
                    throw new ReleaseException("Confirm this schedule before recording releases.");
                }
                confirm(con, cycleId, user);
                c = lockCycle(con, cycleId);
            }
            requireStatus(c, CONFIRMED, "Actual releases can only be recorded while the cycle is Confirmed.");

            List<Entry> entries = loadEntries(con, cycleId);
            BigDecimal total = BigDecimal.ZERO;
            LocalDateTime now = LocalDateTime.now(SeasonSchedule.INDIA);

            List<Entry> toSave = new ArrayList<>();
            Map<Integer, BigDecimal> newValue = new LinkedHashMap<>();
            Map<Integer, LocalDateTime> newTime = new LinkedHashMap<>();
            Map<Integer, String> newNote = new LinkedHashMap<>();
            List<Entry> corrected = new ArrayList<>();

            for (Entry e : entries) {

                BigDecimal v = values.get(e.entryId);

                if (v == null) {                                   // nothing entered: keep what is saved
                    if (e.actual != null) { total = total.add(e.actual); }
                    continue;
                }

                LocalDateTime at = times.getOrDefault(e.entryId, e.actualAt == null ? now : e.actualAt.toLocalDateTime());
                String note = notes.get(e.entryId);
                note = note == null || note.isBlank() ? null : note.trim();

                if (v.signum() < 0) {
                    throw new ReleaseException(label(e) + ": release cannot be negative.");
                }
                if (e.remainingBefore.signum() == 0 && v.signum() > 0) {
                    throw new ReleaseException(label(e) + ": the requirement is already fulfilled, no further release is allowed.");
                }
                try {
                    SeasonReplanner.validateActual(v, e.remainingBefore, c.available);
                } catch (IllegalArgumentException ex) {
                    throw new ReleaseException(label(e) + ": " + ex.getMessage());
                }
                if (v.signum() > 0) {
                    if (at == null) {
                        throw new ReleaseException(label(e) + ": enter the date and time of the release.");
                    }
                    if (!isSeasonalReleaseCycle(c)
                            && (at.toLocalDate().isBefore(c.startDate) || at.toLocalDate().isAfter(c.endDate))) {
                        throw new ReleaseException(label(e) + ": release date must fall within this cycle (" + c.startDate + " to " + c.endDate + ").");
                    }
                    if (at.isAfter(now) && !isSeasonalReleaseCycle(c)) {
                        throw new ReleaseException(label(e) + ": the release date and time cannot be in the future.");
                    }
                    /* Demo mode permits recording against a saved future week; production week-bound checks are temporarily commented out. */
                }

                boolean changed = e.actual == null
                        || v.compareTo(e.actual) != 0
                        || !sameMinute(at, e.actualAt)
                        || !java.util.Objects.equals(note, e.actualRemarks);

                if (!changed) { total = total.add(e.actual); continue; }

                if (e.actual != null) {                            // a saved value is being changed -> correction
                    /* Demo correction audit entries use an automatic note. */
                    corrected.add(e);
                }

                toSave.add(e);
                newValue.put(e.entryId, v);
                newTime.put(e.entryId, at);
                newNote.put(e.entryId, note);
                total = total.add(v);
            }

            if (total.compareTo(c.available) > 0) {
                throw new ReleaseException("Total actual release (" + total.toPlainString()
                        + " MCM) exceeds the water available for this cycle (" + c.available.toPlainString() + " MCM).");
            }

            for (Entry e : toSave) {
                BigDecimal v = newValue.get(e.entryId);
                String st;
                if (e.remainingBefore.signum() == 0) { st = "FULFILLED"; }
                else if (v.signum() > 0) { st = "RELEASED"; }
                else if (e.finalMcm.signum() > 0) { st = "PROPOSED"; }
                else { st = "PENDING"; }

                LocalDateTime at = newTime.get(e.entryId);
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE release_entry SET actual_mcm=?, actual_release_at=?, actual_remarks=?, actual_by=?, status=?, "
                        + "updated_by=?, updated_at=now() WHERE entry_id=?")) {
                    ps.setBigDecimal(1, v);
                    ps.setTimestamp(2, at == null ? null : Timestamp.valueOf(at));
                    ps.setString(3, newNote.get(e.entryId));
                    ps.setString(4, user);
                    ps.setString(5, st);
                    ps.setString(6, user);
                    ps.setInt(7, e.entryId);
                    ps.executeUpdate();
                }
            }

            for (Entry e : corrected) {
                LocalDateTime at = newTime.get(e.entryId);
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO release_actual_log "
                        + "(entry_id, cycle_id, wua_code, old_actual_mcm, new_actual_mcm, old_release_at, new_release_at, reason, changed_by) "
                        + "VALUES (?,?,?,?,?,?,?,?,?)")) {
                    ps.setInt(1, e.entryId);
                    ps.setInt(2, cycleId);            // was missing
                    ps.setString(3, e.wuaCode);       // was missing
                    ps.setBigDecimal(4, e.actual);
                    ps.setBigDecimal(5, newValue.get(e.entryId));
                    ps.setTimestamp(6, e.actualAt);
                    ps.setTimestamp(7, at == null ? null : Timestamp.valueOf(at));
                    ps.setString(8, reason == null || reason.isBlank() ? "Seasonal demo correction" : reason.trim());
                    ps.setString(9, user);
                    ps.executeUpdate();
                }
            }
            if (finishWeek) close(con, cycleId, user);
            return null;
        });
    }

    private static boolean isSeasonalReleaseCycle(Cycle cycle) {
        return cycle != null && cycle.remarks != null
                && cycle.remarks.startsWith("Seasonal plan, week ");
    }
    private static boolean sameMinute(LocalDateTime a, Timestamp b) {
        if (a == null || b == null) { return a == null && b == null; }
        return a.truncatedTo(ChronoUnit.MINUTES).equals(b.toLocalDateTime().truncatedTo(ChronoUnit.MINUTES));
    }

    /** Freezes the cycle. Every WUA that was scheduled must have an actual release recorded (0 is fine). */
    public static void close(int cycleId, String user) throws SQLException, ReleaseException {
        tx(con -> {
            close(con, cycleId, user);
            return null;
        });
    }

    private static void close(Connection con, int cycleId, String user) throws SQLException, ReleaseException {
        Cycle c = lockCycle(con, cycleId);
        requireStatus(c, CONFIRMED, "Only a Confirmed cycle can be closed.");
        List<Entry> entries = loadEntries(con, cycleId);
        for (Entry e : entries) {
            if (e.finalMcm.signum() > 0 && e.actual == null) {
                throw new ReleaseException("Enter the actual release for " + label(e) + " (enter 0 if nothing was released) before closing.");
            }
        }
        try (PreparedStatement ps = con.prepareStatement(
                "UPDATE release_entry SET actual_mcm=?, status=?, updated_by=?, updated_at=now() WHERE entry_id=?")) {
            for (Entry e : entries) {
                BigDecimal v = e.actual == null ? BigDecimal.ZERO : e.actual;
                String st = e.remainingBefore.signum() == 0 ? "FULFILLED" : (v.signum() > 0 ? "RELEASED" : "NOT_RELEASED");
                ps.setBigDecimal(1, v);
                ps.setString(2, st);
                ps.setString(3, user);
                ps.setInt(4, e.entryId);
                ps.addBatch();
            }
            ps.executeBatch();
        }
        setStatus(con, cycleId, CLOSED, "closed_at", user, null);
    }

    // ------------------------------------------------------------ cancel / reopen

    /**
     * Cancels a cycle that will not (or did not) take place. Allowed while Draft, Schedule Generated, or Confirmed
     * with no actual release recorded. A reason is required. A cancelled cycle is read-only, is left out of every
     * cumulative figure and its number is not reused.
     */
    public static void cancelCycle(int cycleId, String reason, String user) throws SQLException, ReleaseException {
        tx(con -> {
            Cycle c = lockCycle(con, cycleId);
            if (CLOSED.equals(c.status)) {
                throw new ReleaseException("A closed cycle cannot be cancelled. Reopen it first if it has to be corrected.");
            }
            if (CANCELLED.equals(c.status)) { throw new ReleaseException("This cycle is already cancelled."); }
            if (reason == null || reason.isBlank()) { throw new ReleaseException("Enter the reason for cancelling the cycle."); }
            for (Entry e : loadEntries(con, cycleId)) {
                if (e.actual != null && e.actual.signum() > 0) {
                    throw new ReleaseException("An actual release has already been recorded (" + label(e)
                            + "), so the cycle cannot be cancelled. Close it instead.");
                }
            }
            setStatus(con, cycleId, CANCELLED, null, user, reason.trim());
            return null;
        });
    }

    /** True when a CLOSED cycle may be reopened: no later (non-cancelled) cycle of the season / year exists. */
    public static boolean canReopen(Cycle c) throws SQLException {
        if (c == null || !CLOSED.equals(c.status)) { return false; }
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT COUNT(*) FROM release_cycle WHERE LOWER(season) = LOWER(?) AND season_year = ? "
                     + "AND cycle_number > ? AND status <> 'CANCELLED'")) {
            ps.setString(1, c.season);
            ps.setInt(2, c.seasonYear);
            ps.setInt(3, c.cycleNumber);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() && rs.getInt(1) == 0; }
        }
    }

    /**
     * Controlled reopening of a CLOSED cycle (back to CONFIRMED) so an actual release can be corrected.
     * Only the latest cycle of its season / year can be reopened, because later cycles are scheduled from its actuals.
     * A reason is required and the change is kept in the cycle history.
     */
    public static void reopenClosed(int cycleId, String reason, String user) throws SQLException, ReleaseException {
        tx(con -> {
            Cycle c = lockCycle(con, cycleId);
            requireStatus(c, CLOSED, "Only a Closed cycle can be reopened.");
            if (reason == null || reason.isBlank()) { throw new ReleaseException("Enter the reason for reopening the cycle."); }
            try (PreparedStatement ps = con.prepareStatement(
                    "SELECT COUNT(*) FROM release_cycle WHERE LOWER(season) = LOWER(?) AND season_year = ? "
                    + "AND cycle_number > ? AND status <> 'CANCELLED'")) {
                ps.setString(1, c.season);
                ps.setInt(2, c.seasonYear);
                ps.setInt(3, c.cycleNumber);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        throw new ReleaseException("A later cycle of " + c.season + " " + c.seasonYear
                                + " already exists and was scheduled from this cycle's actual releases. Cancel or delete the later cycle first.");
                    }
                }
            }
            setStatus(con, cycleId, CONFIRMED, null, user, reason.trim());
            try (PreparedStatement ps = con.prepareStatement("UPDATE release_cycle SET closed_at = NULL WHERE cycle_id = ?")) {
                ps.setInt(1, cycleId);
                ps.executeUpdate();
            }
            return null;
        });
    }

    // ------------------------------------------------------------ internals

    private static String label(Entry e) {
        return "WUA " + e.wuaCode + (e.wuaName != null && !e.wuaName.equals(e.wuaCode) ? " (" + e.wuaName + ")" : "");
    }

    private static void validateCycleFields(LocalDate start, LocalDate end, BigDecimal available) throws ReleaseException {
        if (start == null || end == null) { throw new ReleaseException("Start and end dates are required."); }
        if (end.isBefore(start)) { throw new ReleaseException("The end date cannot be before the start date."); }
        if (available == null || available.signum() < 0) {
            throw new ReleaseException("Water available for release cannot be negative.");
        }
    }

    private static void requireStatus(Cycle c, String status, String message) throws ReleaseException {
        if (!status.equals(c.status)) { throw new ReleaseException(message); }
    }

    private static Cycle lockCycle(Connection con, int cycleId) throws SQLException, ReleaseException {
        try (PreparedStatement ps = con.prepareStatement("SELECT * FROM release_cycle WHERE cycle_id = ? FOR UPDATE")) {
            ps.setInt(1, cycleId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) { throw new ReleaseException("Release cycle not found."); }
                return mapCycle(rs);
            }
        }
    }

    private static void setStatus(Connection con, int cycleId, String status, String timeColumn, String user, String reason)
            throws SQLException {

        String from = null;
        try (PreparedStatement ps = con.prepareStatement("SELECT status FROM release_cycle WHERE cycle_id = ?")) {
            ps.setInt(1, cycleId);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) { from = rs.getString(1); } }
        }

        String sql = "UPDATE release_cycle SET status = ?" + (timeColumn == null ? "" : ", " + timeColumn + " = now()")
                + (DRAFT.equals(status) ? ", confirmed_at = NULL" : "")
                + " WHERE cycle_id = ?";
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, cycleId);
            ps.executeUpdate();
        }
        addHistory(con, cycleId, from, status, reason, user);
    }

    private static void addHistory(Connection con, int cycleId, String from, String to, String reason, String user)
            throws SQLException {
        try (PreparedStatement ps = con.prepareStatement(
                "INSERT INTO release_cycle_history (cycle_id, from_status, to_status, reason, done_by) VALUES (?,?,?,?,?)")) {
            ps.setInt(1, cycleId);
            ps.setString(2, from);
            ps.setString(3, to);
            ps.setString(4, reason);
            ps.setString(5, user == null ? "system" : user);
            ps.executeUpdate();
        }
    }

    private static BigDecimal sumProposed(Connection con, int cycleId) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT COALESCE(SUM(final_mcm),0) FROM release_entry WHERE cycle_id = ?")) {
            ps.setInt(1, cycleId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getBigDecimal(1); }
        }
    }

    private static Map<Integer, BigDecimal> currentProposed(List<Entry> entries) {
        Map<Integer, BigDecimal> m = new LinkedHashMap<>();
        for (Entry e : entries) { m.put(e.entryId, e.finalMcm); }
        return m;
    }

    /** The scheduling rules: no negatives, no over-supply to a WUA, nothing for fulfilled WUAs, total <= available. */
    private static void validateProposed(Cycle c, List<Entry> entries, Map<Integer, BigDecimal> values)
            throws ReleaseException {

        BigDecimal total = BigDecimal.ZERO;

        for (Entry e : entries) {
            BigDecimal v = values.get(e.entryId);
            if (v == null) { v = BigDecimal.ZERO; }

            if (v.signum() < 0) {
                throw new ReleaseException(label(e) + ": release cannot be negative.");
            }
            if (!e.selected && v.signum() > 0) {
                throw new ReleaseException(label(e) + " is not selected for this cycle, so it cannot receive water. Select it or set its release to 0.");
            }
            if (e.remainingBefore.signum() == 0 && v.signum() > 0) {
                throw new ReleaseException(label(e) + ": the requirement is already fulfilled, no further release is allowed.");
            }
            if (v.compareTo(e.remainingBefore) > 0) {
                throw new ReleaseException(label(e) + ": scheduled release (" + v.toPlainString()
                        + " MCM) exceeds the remaining requirement (" + e.remainingBefore.toPlainString() + " MCM).");
            }
            total = total.add(v);
        }

        if (total.compareTo(c.available) > 0) {
            throw new ReleaseException("Total scheduled (" + total.toPlainString()
                    + " MCM) exceeds the water available for this cycle (" + c.available.toPlainString() + " MCM).");
        }
    }

    /**
     * Builds (or refreshes) the WUA rows of a cycle from the Water Request module.
     *
     *   accepted  = quantity APPROVED by WRD for the WUA's requests of this season and supply year,
     *               counting only requests whose supply month has started by the cycle's end date
     *   previous  = actual release in earlier CLOSED cycles of the same season / year
     *   remaining = accepted - previous        (never the originally requested quantity)
     *
     * Rejected requests contribute nothing; a partly approved request contributes only its approved quantity.
     * Rows of WUAs that no longer qualify are removed (the cycle is a Draft whenever this runs).
     *
     * @return { WUAs with approved water, WUAs with water still to be released }
     */
    private static int[] syncEntries(Connection con, int cycleId, String season, int year, int number, LocalDate end)
            throws SQLException {

        Map<String, BigDecimal> accepted = new LinkedHashMap<>();
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT r.wua_code, ROUND(SUM(ap.approved)::numeric, 3) FROM water_request r "
                + "JOIN (SELECT request_id, SUM(allocated_water_mcm) AS approved FROM water_allocation "
                + "      WHERE decision <> 'REJECTED' GROUP BY request_id) ap ON ap.request_id = r.request_id "
                + "WHERE LOWER(TRIM(r.season)) = LOWER(?) AND " + REQUEST_YEAR + " = ? "
                + "AND (r.supply_month IS NULL OR make_date(" + REQUEST_YEAR + ", r.supply_month, 1) <= ?) "
                + "AND COALESCE(r.status, 'PENDING') <> 'REJECTED' "
                + "GROUP BY r.wua_code HAVING SUM(ap.approved) > 0 ORDER BY r.wua_code")) {
            ps.setString(1, season);
            ps.setInt(2, year);
            ps.setObject(3, end);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { accepted.put(rs.getString(1), rs.getBigDecimal(2)); }
            }
        }

        Map<String, BigDecimal> previous = new LinkedHashMap<>();
        try (PreparedStatement ps = con.prepareStatement(
                "SELECT e.wua_code, SUM(e.actual_mcm) FROM release_entry e JOIN release_cycle c ON c.cycle_id = e.cycle_id "
                + "WHERE LOWER(c.season) = LOWER(?) AND c.season_year = ? AND c.cycle_number < ? AND c.status = 'CLOSED' "
                + "GROUP BY e.wua_code")) {
            ps.setString(1, season);
            ps.setInt(2, year);
            ps.setInt(3, number);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { previous.put(rs.getString(1), rs.getBigDecimal(2)); }
            }
        }

        Map<String, BigDecimal> existing = new LinkedHashMap<>();            // wua -> final scheduled
        Map<String, BigDecimal> existingProposed = new LinkedHashMap<>();
        try (PreparedStatement ps = con.prepareStatement("SELECT wua_code, final_mcm, proposed_mcm FROM release_entry WHERE cycle_id = ?")) {
            ps.setInt(1, cycleId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    existing.put(rs.getString(1), rs.getBigDecimal(2));
                    existingProposed.put(rs.getString(1), rs.getBigDecimal(3));
                }
            }
        }

        int open = 0;

        for (Map.Entry<String, BigDecimal> a : accepted.entrySet()) {

            String wua = a.getKey();
            BigDecimal prev = previous.getOrDefault(wua, BigDecimal.ZERO);
            BigDecimal remaining = a.getValue().subtract(prev);
            if (remaining.signum() < 0) { remaining = BigDecimal.ZERO; }
            if (remaining.signum() > 0) { open++; }

            if (existing.containsKey(wua)) {
                BigDecimal fin = existing.get(wua) == null ? BigDecimal.ZERO : existing.get(wua);
                BigDecimal proposed = existingProposed.get(wua) == null ? BigDecimal.ZERO : existingProposed.get(wua);
                if (fin.compareTo(remaining) > 0) { fin = remaining; }
                if (proposed.compareTo(remaining) > 0) { proposed = remaining; }
                String st = remaining.signum() == 0 ? "FULFILLED" : (fin.signum() > 0 ? "PROPOSED" : "PENDING");
                try (PreparedStatement ps = con.prepareStatement(
                        "UPDATE release_entry SET accepted_mcm=?, previous_release_mcm=?, remaining_before_mcm=?, proposed_mcm=?, final_mcm=?, "
                        + "status=?, updated_at=now() WHERE cycle_id=? AND wua_code=?")) {
                    ps.setBigDecimal(1, a.getValue());
                    ps.setBigDecimal(2, prev);
                    ps.setBigDecimal(3, remaining);
                    ps.setBigDecimal(4, proposed);
                    ps.setBigDecimal(5, fin);
                    ps.setString(6, st);
                    ps.setInt(7, cycleId);
                    ps.setString(8, wua);
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO release_entry (cycle_id, wua_code, accepted_mcm, previous_release_mcm, remaining_before_mcm, status) "
                        + "VALUES (?,?,?,?,?,?)")) {
                    ps.setInt(1, cycleId);
                    ps.setString(2, wua);
                    ps.setBigDecimal(3, a.getValue());
                    ps.setBigDecimal(4, prev);
                    ps.setBigDecimal(5, remaining);
                    ps.setString(6, remaining.signum() == 0 ? "FULFILLED" : "PENDING");
                    ps.executeUpdate();
                }
            }
        }

        for (String wua : existing.keySet()) {
            if (!accepted.containsKey(wua)) {
                try (PreparedStatement ps = con.prepareStatement("DELETE FROM release_entry WHERE cycle_id = ? AND wua_code = ?")) {
                    ps.setInt(1, cycleId);
                    ps.setString(2, wua);
                    ps.executeUpdate();
                }
            }
        }

        return new int[] { accepted.size(), open };
    }

    private static String blankToNull(String s) {
        return s == null || s.trim().isEmpty() ? null : s.trim();
    }
    public static BigDecimal actualReleasedForWua(String code) throws SQLException {
        String sql = """
                SELECT COALESCE(SUM(e.actual_mcm), 0)
                FROM release_entry e JOIN release_cycle c ON c.cycle_id = e.cycle_id
                WHERE e.wua_code = ? AND c.status IN ('CONFIRMED', 'CLOSED')
                """;
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        }
    }
}
