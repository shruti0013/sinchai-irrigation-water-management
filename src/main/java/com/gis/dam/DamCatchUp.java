package com.gis.dam;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

import com.gis.db.DamDAO;
import com.gis.db.DamDAO.Dam;
import com.gis.db.DamDAO.Observation;
import com.gis.db.DamDAO.RefPoint;
import com.gis.db.DatabaseConnection;

/**
 * Fills the holes in the dam history.
 *
 * Why the dashboard graph has gaps: the simulated feed only runs while Tomcat is running. Every time the application is stopped,
 * no readings are stored, and the graph (which tells the truth about missing data) shows a break.
 *
 * What a live feed would do: ask the Pravah API for the readings of the missing period. The simulator does the same in its own way:
 * when the application starts it plays the missing period forward with exactly the same random-walk step and interpolation as the
 * normal feed, at regular intervals. Real stored readings are never changed - only missing times are added.
 */
public final class DamCatchUp {
    private DamCatchUp() { }

    /** Pure planning step (no database): readings at from+step, from+2*step ... up to the last whole step before 'to'. */
    static List<DamSource.Reading> plan(List<RefPoint> pts, Double lastLevel, long fromMillis, long toMillis, int stepMinutes, int maxRows) {
        List<DamSource.Reading> out = new ArrayList<>();
        long step = Math.max(1, stepMinutes) * 60_000L;
        Double level = lastLevel;
        for (long t = fromMillis + step; t <= toMillis - step / 2 && out.size() < maxRows; t += step) {
            DamSource.Reading r = SimulatedDamSource.compute(pts, level);
            r.time = new Timestamp(t);
            level = r.level.doubleValue();
            out.add(r);
        }
        return out;
    }

    /**
     * Adds the missing readings of one dam. Returns how many rows were added.
     *   seedDays : if the dam has NO readings at all, create this many days of history (0 = none)
     *   maxDays  : never go back further than this when there are older readings
     */
    public static int fill(Dam dam, int stepMinutes, int seedDays, int maxDays) throws SQLException {
        List<RefPoint> pts = DamDAO.referencePoints(dam.damId);
        if (pts.size() < 2) { return 0; }
        long now = System.currentTimeMillis();
        Observation last = DamDAO.latest(dam.damId);
        long from;
        Double level;
        if (last == null || last.obsTime == null) {
            if (seedDays <= 0) { return 0; }
            from = now - seedDays * 86_400_000L;
            level = null;
        } else {
            from = Math.max(last.obsTime.getTime(), now - maxDays * 86_400_000L);
            level = last.level == null ? null : last.level.doubleValue();
            if (now - last.obsTime.getTime() < 2L * stepMinutes * 60_000L) { return 0; }       // no real gap
        }
        List<DamSource.Reading> rows = plan(pts, level, from, now, stepMinutes, 40_000);
        if (rows.isEmpty()) { return 0; }

        String sql = "INSERT INTO dam_observation (dam_id, obs_time, reservoir_level_m, live_storage_mcm, gross_storage_mcm, "
                + "prev_year_live_storage_mcm, live_storage_pct, prev_year_live_storage_pct) VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT (dam_id, obs_time) DO NOTHING";
        try (Connection con = DatabaseConnection.getConnection()) {
            con.setAutoCommit(false);
            try (PreparedStatement ps = con.prepareStatement(sql)) {
                int n = 0;
                for (DamSource.Reading r : rows) {
                    ps.setString(1, dam.damId);
                    ps.setTimestamp(2, r.time);
                    ps.setBigDecimal(3, r.level);
                    ps.setBigDecimal(4, r.live);
                    ps.setBigDecimal(5, r.gross);
                    ps.setBigDecimal(6, r.prevYearLive);
                    ps.setBigDecimal(7, DamDAO.pct(r.live, dam.liveCapacity));
                    ps.setBigDecimal(8, DamDAO.pct(r.prevYearLive, dam.liveCapacity));
                    ps.addBatch();
                    if (++n % 500 == 0) { ps.executeBatch(); }
                }
                ps.executeBatch();
                con.commit();
            } catch (SQLException e) {
                con.rollback();
                throw e;
            }
        }
        return rows.size();
    }
}
