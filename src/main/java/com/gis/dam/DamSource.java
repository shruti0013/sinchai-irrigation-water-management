package com.gis.dam;

import java.math.BigDecimal;
import java.sql.Timestamp;

/**
 * Where new dam readings come from.
 *
 *   today : SimulatedDamSource  (reference points + small random level change)
 *   later : a class that calls the Pravah API and returns the same Reading
 *
 * Only the class created in DamFeedListener has to change - the database table, the dashboard and the
 * rest of the application stay exactly as they are.
 */
public interface DamSource {

    Reading next(String damId) throws Exception;

    /** One reservoir reading. */
    class Reading {
        public BigDecimal level;          // metres
        public BigDecimal live;           // MCM
        public BigDecimal gross;          // MCM
        public BigDecimal prevYearLive;   // MCM
        public Timestamp time;
    }
}