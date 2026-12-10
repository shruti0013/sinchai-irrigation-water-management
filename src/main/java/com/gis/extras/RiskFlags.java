package com.gis.extras;

import java.util.ArrayList;
import java.util.List;

/**
 * Early warning: which WUAs are likely to finish the season SHORT of their approved quantity?
 *
 *   projected  = what the WUA can still receive = (its average release per closed cycle, or - if it has none yet - its fair share of
 *                the average cycle water) x the number of cycles still expected before the season ends, never more than it needs
 *   coverage   = projected / remaining requirement
 *   HIGH       coverage below 60 %      MEDIUM  below 90 %      LOW  otherwise      FULFILLED  nothing left to receive
 *
 * It is a simple, explainable rule - not a forecast model - and every flag carries the sentence that explains it.
 */
public final class RiskFlags {
    private RiskFlags() { }

    public static final class In {
        public String code, name;
        public double approved, releasedClosed;
        public List<Double> recentActuals = new ArrayList<>();   // actual release in the WUA's last closed cycles (newest last)
    }
    public static final class Out {
        public String code, name, level, reason;
        public double approved, released, remaining, perCycle, cyclesLeft, projected, shortfall, coverage;
    }

    public static List<Out> assess(List<In> wuas, double cyclesLeft, double avgCycleWater) {
        double totalRem = 0;
        for (In w : wuas) { totalRem += Math.max(0, w.approved - w.releasedClosed); }
        List<Out> out = new ArrayList<>();
        for (In w : wuas) {
            Out o = new Out();
            o.code = w.code; o.name = w.name; o.approved = w.approved; o.released = w.releasedClosed;
            o.remaining = Math.max(0, w.approved - w.releasedClosed);
            o.cyclesLeft = cyclesLeft;
            if (w.approved <= 0) { o.level = "NONE"; o.reason = "No approved water quantity for this season."; out.add(o); continue; }
            if (o.remaining <= 0.0005) { o.level = "FULFILLED"; o.reason = "The approved quantity has been released in full."; out.add(o); continue; }

            double avg = 0; int n = 0;
            for (double a : w.recentActuals) { avg += a; n++; }
            boolean fromHistory = n > 0 && avg > 0;
            avg = fromHistory ? avg / n : (totalRem <= 0 ? 0 : avgCycleWater * o.remaining / totalRem);
            o.perCycle = avg;
            o.projected = Math.min(o.remaining, avg * Math.max(0, cyclesLeft));
            o.shortfall = Math.max(0, o.remaining - o.projected);
            o.coverage = o.remaining <= 0 ? 1 : o.projected / o.remaining;
            o.level = o.coverage < 0.6 ? "HIGH" : o.coverage < 0.9 ? "MEDIUM" : "LOW";
            String basis = fromHistory ? String.format("its average release of %.3f MCM per closed cycle", avg)
                                       : String.format("its share of the average cycle water (%.3f MCM per cycle)", avg);
            o.reason = String.format("%.3f MCM still to receive. With %s over about %.1f more cycle(s) it can receive about %.3f MCM (%.0f %% of what it needs).",
                    o.remaining, basis, cyclesLeft, o.projected, o.coverage * 100);
            out.add(o);
        }
        out.sort((a, b) -> rank(b.level) - rank(a.level) != 0 ? rank(b.level) - rank(a.level) : Double.compare(b.shortfall, a.shortfall));
        return out;
    }

    private static int rank(String l) {
        switch (l) { case "HIGH": return 4; case "MEDIUM": return 3; case "LOW": return 2; case "FULFILLED": return 1; default: return 0; }
    }
}
