package com.gis.db;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import com.gis.dam.DamSource;

/** Dam master data, reference points and the stored reservoir observations (read by the pages, written by the feed). */
public class DamDAO {

    // ------------------------------------------------------------ models

    public static class Dam {
        public String damId, damName;
        public BigDecimal liveCapacity, grossCapacity;

        /** Name and code shown once: "Reservoir 5110001" stays as it is, "Main Dam" becomes "Main Dam (5110001)". */
        public String label() {
            String name = damName == null ? "" : damName.trim();
            if (name.isEmpty()) { return damId; }
            return name.contains(damId) ? name : name + " (" + damId + ")";
        }
    }

    public static class Observation {
        public long obsId;
        public String damId;
        public Timestamp obsTime;
        public BigDecimal level, live, gross, prevLive, livePct, prevPct;
    }

    /** One reference point: reservoir level and the storage that belongs to it. */
    public static class RefPoint {
        public BigDecimal level, live, gross, prevYearLive;
    }

    // ------------------------------------------------------------ dams

    private static Dam mapDam(ResultSet rs) throws SQLException {
        Dam d = new Dam();
        d.damId = rs.getString("dam_id");
        d.damName = rs.getString("dam_name");
        d.liveCapacity = rs.getBigDecimal("live_capacity_mcm");
        d.grossCapacity = rs.getBigDecimal("gross_capacity_mcm");
        return d;
    }

    public static List<Dam> listDams() throws SQLException {
        List<Dam> list = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM dam ORDER BY dam_id");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) { list.add(mapDam(rs)); }
        }
        return list;
    }

    public static Dam getDam(String damId) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT * FROM dam WHERE dam_id = ?")) {
            ps.setString(1, damId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapDam(rs) : null;
            }
        }
    }

    // ------------------------------------------------------------ reference points

    /** Lowest level first. */
    public static List<RefPoint> referencePoints(String damId) throws SQLException {
        String sql = "SELECT level_m, live_storage_mcm, gross_storage_mcm, prev_year_live_mcm "
                + "FROM dam_reference_point WHERE dam_id = ? ORDER BY level_m";
        List<RefPoint> list = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, damId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    RefPoint p = new RefPoint();
                    p.level = rs.getBigDecimal(1);
                    p.live = rs.getBigDecimal(2);
                    p.gross = rs.getBigDecimal(3);
                    p.prevYearLive = rs.getBigDecimal(4);
                    list.add(p);
                }
            }
        }
        return list;
    }

    // ------------------------------------------------------------ observations (read)

    private static Observation mapObs(ResultSet rs) throws SQLException {
        Observation o = new Observation();
        o.obsId = rs.getLong("obs_id");
        o.damId = rs.getString("dam_id");
        o.obsTime = rs.getTimestamp("obs_time");
        o.level = rs.getBigDecimal("reservoir_level_m");
        o.live = rs.getBigDecimal("live_storage_mcm");
        o.gross = rs.getBigDecimal("gross_storage_mcm");
        o.prevLive = rs.getBigDecimal("prev_year_live_storage_mcm");
        o.livePct = rs.getBigDecimal("live_storage_pct");
        o.prevPct = rs.getBigDecimal("prev_year_live_storage_pct");
        return o;
    }

    /** The newest stored observation (null if none). */
    public static Observation latest(String damId) throws SQLException {
        List<Observation> one = recent(damId, 1);
        return one.isEmpty() ? null : one.get(0);
    }

    /** Newest first. */
    public static List<Observation> recent(String damId, int limit) throws SQLException {
        String sql = "SELECT * FROM dam_observation WHERE dam_id = ? ORDER BY obs_time DESC LIMIT ?";
        List<Observation> list = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, damId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { list.add(mapObs(rs)); }
            }
        }
        return list;
    }

    /** Oldest first - the last {@code limit} observations, ready for a chart. */
    public static List<Observation> series(String damId, int limit) throws SQLException {
        List<Observation> list = recent(damId, limit);
        Collections.reverse(list);
        return list;
    }


    public static final int TREND_LATEST = 20;

    /**
     * Readings for the dashboard graph. Always real stored records (nothing is generated to fill gaps).
     *
     *   hour  : the last reading of every hour of {@code date}
     *   day   : the last reading of every day of the month that contains {@code date}
     *   month : the last reading of every month of the year that contains {@code date}
     *   year  : the last reading of every year that has data
     *   other : the newest TREND_LATEST readings
     *
     * Oldest first, ready for a chart.
     */
    public static List<Observation> seriesByPeriod(String damId, String period, LocalDate date) throws SQLException {

        String unit;
        Timestamp from = null, to = null;

        if (period == null) { period = "latest"; }
        if (date == null) { date = LocalDate.now(); }

        switch (period) {
            case "hour":
                unit = "hour";
                from = Timestamp.valueOf(date.atStartOfDay());
                to = Timestamp.valueOf(date.plusDays(1).atStartOfDay());
                break;
            case "day":
                unit = "day";
                from = Timestamp.valueOf(date.withDayOfMonth(1).atStartOfDay());
                to = Timestamp.valueOf(date.withDayOfMonth(1).plusMonths(1).atStartOfDay());
                break;
            case "month":
                unit = "month";
                from = Timestamp.valueOf(date.withDayOfYear(1).atStartOfDay());
                to = Timestamp.valueOf(date.withDayOfYear(1).plusYears(1).atStartOfDay());
                break;
            case "year":
                unit = "year";
                break;
            default:
                return series(damId, TREND_LATEST);
        }

        // unit comes from the switch above (never from the user), so it is safe inside the SQL text
        String sql = "SELECT * FROM (SELECT DISTINCT ON (date_trunc('" + unit + "', obs_time)) * FROM dam_observation "
                + "WHERE dam_id = ? " + (from == null ? "" : "AND obs_time >= ? AND obs_time < ? ")
                + "ORDER BY date_trunc('" + unit + "', obs_time), obs_time DESC) x ORDER BY obs_time";

        List<Observation> list = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            int i = 1;
            ps.setString(i++, damId);
            if (from != null) {
                ps.setTimestamp(i++, from);
                ps.setTimestamp(i++, to);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { list.add(mapObs(rs)); }
            }
        }
        return list;
    }

    /** { date of the first stored reading, date of the newest one } - nulls when the table is empty. */
    public static LocalDate[] bounds(String damId) throws SQLException {
        String sql = "SELECT MIN(obs_time), MAX(obs_time) FROM dam_observation WHERE dam_id = ?";
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, damId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && rs.getTimestamp(1) != null) {
                    return new LocalDate[] { rs.getTimestamp(1).toLocalDateTime().toLocalDate(),
                                             rs.getTimestamp(2).toLocalDateTime().toLocalDate() };
                }
            }
        }
        return new LocalDate[] { null, null };
    }

    public static int count(String damId) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement("SELECT COUNT(*) FROM dam_observation WHERE dam_id = ?")) {
            ps.setString(1, damId);
            try (ResultSet rs = ps.executeQuery()) { return rs.next() ? rs.getInt(1) : 0; }
        }
    }

    // ------------------------------------------------------------ observations (write - used only by the feed)

    /** Stores one reading. Percentages are calculated here from the storage values and the dam's live capacity. */
    public static void insertObservation(Dam dam, DamSource.Reading r) throws SQLException {

        String sql = "INSERT INTO dam_observation (dam_id, obs_time, reservoir_level_m, live_storage_mcm, "
                + "gross_storage_mcm, prev_year_live_storage_mcm, live_storage_pct, prev_year_live_storage_pct) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) ON CONFLICT (dam_id, obs_time) DO NOTHING";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, dam.damId);
            ps.setTimestamp(2, r.time);
            ps.setBigDecimal(3, r.level);
            ps.setBigDecimal(4, r.live);
            ps.setBigDecimal(5, r.gross);
            ps.setBigDecimal(6, r.prevYearLive);
            ps.setBigDecimal(7, pct(r.live, dam.liveCapacity));          // Live Storage % = live / capacity x 100
            ps.setBigDecimal(8, pct(r.prevYearLive, dam.liveCapacity));
            ps.executeUpdate();
        }
    }

    public static BigDecimal pct(BigDecimal value, BigDecimal capacity) {
        return value.multiply(BigDecimal.valueOf(100)).divide(capacity, 2, RoundingMode.HALF_UP);
    }
}