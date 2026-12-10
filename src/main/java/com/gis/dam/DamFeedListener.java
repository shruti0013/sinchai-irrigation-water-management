package com.gis.dam;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.gis.db.DamDAO;
import com.gis.db.DamDAO.Dam;
import com.gis.db.DamDAO.Observation;

import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

/**
 * Starts with the web application and stores a new reservoir observation at a fixed interval.
 *
 *   Backend source -> dam_observation table -> dashboard
 *
 * Interval (minutes): environment variable GIS_DAM_INTERVAL_MINUTES, or JVM option
 * -Dgis.dam.interval.minutes=...  (default 5).
 *
 * NEW - catch-up: on start-up, the time the application was switched off is filled with simulated readings at regular intervals
 * (see DamCatchUp), so the dashboard graph has no holes. Settings (environment variable, or JVM option in brackets):
 *   GIS_DAM_CATCHUP=false             (gis.dam.catchup)             switch the catch-up off          (default: on)
 *   GIS_DAM_CATCHUP_STEP_MINUTES=10   (gis.dam.catchup.step)        spacing of the filled readings   (default: max(interval, 10))
 *   GIS_DAM_SEED_DAYS=14              (gis.dam.seed.days)           history to create if the dam has no readings at all (default 14)
 *   GIS_DAM_CATCHUP_MAX_DAYS=30       (gis.dam.catchup.max.days)    longest gap that is filled       (default 30)
 */
@WebListener
public class DamFeedListener implements ServletContextListener {

    private ScheduledExecutorService scheduler;
    private int intervalMinutes = 5;
    private final Set<String> caughtUp = new HashSet<>();

    // Later: replace with  new PravahDamSource()  - nothing else changes.
    /** Shown next to the readings so nobody mistakes the demonstration feed for a real gauge. */
    public static final String SOURCE_LABEL = "Simulated feed";

    private final DamSource source = new SimulatedDamSource();

    @Override
    public void contextInitialized(ServletContextEvent event) {

        int minutes = intervalMinutes();
        intervalMinutes = minutes;

        scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "dam-feed");
            t.setDaemon(true);
            return t;
        });

        // First run 5 seconds after start-up (it also does the catch-up), then <minutes> after the previous run FINISHED.
        // (scheduleAtFixedRate would "catch up" with a burst of runs after the computer sleeps or the JVM pauses.)
        scheduler.scheduleWithFixedDelay(this::runOnce, 5, minutes * 60L, TimeUnit.SECONDS);
        System.out.println("[dam-feed] started, new observation every " + minutes + " minute(s).");
    }

    @Override
    public void contextDestroyed(ServletContextEvent event) {
        if (scheduler != null) {
            scheduler.shutdownNow();
            System.out.println("[dam-feed] stopped.");
        }
    }

    /** One run: a new observation for every dam that has reference points. */
    private void runOnce() {
        try {
            List<Dam> dams = DamDAO.listDams();
            for (Dam dam : dams) {
                if (DamDAO.referencePoints(dam.damId).size() < 2) { continue; }

                // once per start-up: fill the period the application was switched off
                if (caughtUp.add(dam.damId) && setting("GIS_DAM_CATCHUP", "gis.dam.catchup", "true").equalsIgnoreCase("true")) {
                    try {
                        int step = Math.max(1, intSetting("GIS_DAM_CATCHUP_STEP_MINUTES", "gis.dam.catchup.step", Math.max(intervalMinutes, 10)));
                        int added = DamCatchUp.fill(dam, step,
                                intSetting("GIS_DAM_SEED_DAYS", "gis.dam.seed.days", 14),
                                intSetting("GIS_DAM_CATCHUP_MAX_DAYS", "gis.dam.catchup.max.days", 30));
                        if (added > 0) { System.out.println("[dam-feed] catch-up: " + added + " simulated reading(s) added for " + dam.damId + "."); }
                    } catch (Exception e) {
                        System.err.println("[dam-feed] catch-up failed: " + e.getMessage());
                    }
                }

                // never store two readings close together (restarts, redeploys, a second feed thread ...)
                Observation last = DamDAO.latest(dam.damId);
                long minGapMillis = intervalMinutes * 60_000L / 2;
                if (last != null && last.obsTime != null
                        && System.currentTimeMillis() - last.obsTime.getTime() < minGapMillis) { continue; }

                DamSource.Reading reading = source.next(dam.damId);
                DamDAO.insertObservation(dam, reading);
            }
        } catch (Exception e) {
            // never let an exception escape: it would silently cancel all future runs
            System.err.println("[dam-feed] run failed: " + e.getMessage());
        }
    }

    private static String setting(String env, String prop, String fallback) {
        String v = System.getenv(env);
        if (v == null || v.isBlank()) { v = System.getProperty(prop); }
        return v == null || v.isBlank() ? fallback : v.trim();
    }

    private static int intSetting(String env, String prop, int fallback) {
        try { return Integer.parseInt(setting(env, prop, String.valueOf(fallback))); } catch (Exception e) { return fallback; }
    }

    private static int intervalMinutes() {
        String v = System.getenv("GIS_DAM_INTERVAL_MINUTES");
        if (v == null || v.isBlank()) { v = System.getProperty("gis.dam.interval.minutes"); }
        try {
            return Math.max(1, Integer.parseInt(v.trim()));
        } catch (Exception e) {
            return 5;
        }
    }
}
