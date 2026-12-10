package com.gis.dam;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.util.List;
import java.util.Random;

import com.gis.db.DamDAO;
import com.gis.db.DamDAO.Observation;
import com.gis.db.DamDAO.RefPoint;

/**
 * Imitates a live feed in the simplest possible way:
 *   1. take the latest stored level
 *   2. move it up or down by a small random step
 *   3. keep it inside the range of the reference points
 *   4. linear interpolation between the two neighbouring reference points gives live storage,
 *      gross storage and the previous-year value
 */
public class SimulatedDamSource implements DamSource {

    private static final double MAX_STEP_METRES = 0.04;      // "slightly increase or decrease"
    private static final Random RNG = new Random();

    @Override
    public Reading next(String damId) throws Exception {

        List<RefPoint> pts = DamDAO.referencePoints(damId);          // sorted by level, lowest first
        if (pts.size() < 2) {
            throw new IllegalStateException("Dam " + damId + " needs at least two reference points.");
        }
        Observation last = DamDAO.latest(damId);
        return compute(pts, last == null ? null : last.level.doubleValue());
    }

    /** The whole simulation step, without any database access (so it can be tested on its own). */
    static Reading compute(List<RefPoint> pts, Double lastLevel) {

        double min = pts.get(0).level.doubleValue();
        double max = pts.get(pts.size() - 1).level.doubleValue();

        double level = lastLevel == null ? min + (max - min) * 0.3 : lastLevel;

        // 1-2. slightly up or down
        level += (RNG.nextDouble() * 2 - 1) * MAX_STEP_METRES;

        // 3. stay inside the reference range (bounce back from the ends)
        if (level > max) { level = max - (level - max); }
        if (level < min) { level = min + (min - level); }
        level = Math.max(min, Math.min(max, level));
        level = Math.round(level * 100.0) / 100.0;                   // 2 decimals like the real data

        // 4. interpolate between the two neighbouring reference points
        int i = 0;
        while (i < pts.size() - 2 && level > pts.get(i + 1).level.doubleValue()) { i++; }
        RefPoint a = pts.get(i);
        RefPoint b = pts.get(i + 1);
        double t = (level - a.level.doubleValue()) / (b.level.doubleValue() - a.level.doubleValue());

        Reading r = new Reading();
        r.level = BigDecimal.valueOf(level).setScale(2, RoundingMode.HALF_UP);
        r.live = lerp(a.live, b.live, t);
        r.gross = lerp(a.gross, b.gross, t);
        r.prevYearLive = lerp(a.prevYearLive, b.prevYearLive, t);
        r.time = new Timestamp(System.currentTimeMillis());
        return r;
    }

    private static BigDecimal lerp(BigDecimal from, BigDecimal to, double t) {
        double v = from.doubleValue() + (to.doubleValue() - from.doubleValue()) * t;
        return BigDecimal.valueOf(v).setScale(3, RoundingMode.HALF_UP);
    }
}