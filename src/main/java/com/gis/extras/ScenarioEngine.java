package com.gis.extras;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What-if runs for one season. A scenario says "if the water available in each remaining cycle is X % of normal, and WRD
 * splits it with rule R, how much of every WUA's approved quantity is delivered by the end of the season?"
 *
 * Nothing is stored or changed in the real release cycles - the run only reads the starting position of every WUA
 * (approved quantity and what has already been released) and plays the remaining cycles forward.
 */
public final class ScenarioEngine {
    private ScenarioEngine() { }

    public static final class Scenario {
        public long id;
        public String name = "Scenario", kind = "custom", notes = "";
        public double supplyFactorPct = 100;        // water per cycle as % of the normal water per cycle
        public String perCycleFactors = "";         // optional: "100,100,80,60" overrides supplyFactorPct cycle by cycle
        public int cycles = 4;                      // remaining cycles in the season
        public double baseWaterPerCycle = 0;        // MCM in a normal cycle; 0 = just enough: total remaining / cycles
        public FairAllocator.Rule rule = FairAllocator.Rule.PROPORTIONAL;
        public double efficiencyPct = 100;          // share of the scheduled water that is really delivered (losses)
        public double minRelease = 0, tailBoost = 0;
    }

    public static final class Row {
        public String code, name;
        public double approved, before, scheduled, actual, finalReleased, remaining, pct;
    }
    public static final class CycleRow {
        public int no;
        public double factorPct;
        public BigDecimal available, allocated, unallocated;
    }
    public static final class Result {
        public Scenario scenario;
        public double baseWater;
        public List<Row> wuas = new ArrayList<>();
        public List<CycleRow> cycles = new ArrayList<>();
        public double totalApproved, totalDelivered, totalRemaining, overallPct, minPct, jain;
        public int fulfilled, partial, nothing;
    }

    public static double[] parseFactors(String s) {
        if (s == null || s.trim().isEmpty()) { return new double[0]; }
        String[] p = s.split("[,;\\s]+");
        List<Double> out = new ArrayList<>();
        for (String x : p) {
            try { if (!x.isEmpty()) { out.add(Math.max(0, Double.parseDouble(x))); } } catch (NumberFormatException ignore) { /* skip */ }
        }
        double[] a = new double[out.size()];
        for (int i = 0; i < a.length; i++) { a[i] = out.get(i); }
        return a;
    }

    public static Result run(Scenario s, List<FairAllocator.Wua> start) {
        Result r = new Result();
        r.scenario = s;
        int cycles = Math.max(0, s.cycles);
        double totalRem = 0;
        for (FairAllocator.Wua w : start) { totalRem += w.remaining(); }
        r.baseWater = s.baseWaterPerCycle > 0 ? s.baseWaterPerCycle : (cycles == 0 ? 0 : totalRem / cycles);
        double[] f = parseFactors(s.perCycleFactors);
        double eff = Math.max(0, Math.min(100, s.efficiencyPct)) / 100.0;

        Map<String, double[]> state = new LinkedHashMap<>();            // code -> {before, scheduled, actual}
        for (FairAllocator.Wua w : start) { state.put(w.code, new double[] { w.before, 0, 0 }); }

        for (int k = 1; k <= cycles; k++) {
            double factor = f.length >= k ? f[k - 1] : (f.length > 0 ? f[f.length - 1] : s.supplyFactorPct);
            BigDecimal avail = BigDecimal.valueOf(Math.round(r.baseWater * factor / 100.0 * 1000), 3);
            List<FairAllocator.Wua> now = new ArrayList<>();
            for (FairAllocator.Wua w : start) { now.add(new FairAllocator.Wua(w.code, w.name, w.approved, state.get(w.code)[0], w.position)); }
            FairAllocator.Result a = FairAllocator.allocate(s.rule, avail, now, s.minRelease, s.tailBoost);
            CycleRow cr = new CycleRow();
            cr.no = k; cr.factorPct = factor; cr.available = a.available; cr.allocated = a.toAllocate; cr.unallocated = a.unallocated;
            r.cycles.add(cr);
            for (Map.Entry<String, BigDecimal> e : a.release.entrySet()) {
                double[] st = state.get(e.getKey());
                double sched = e.getValue().doubleValue();
                double act = Math.round(sched * eff * 1000) / 1000.0;
                st[1] += sched; st[2] += act; st[0] += act;
            }
        }

        double sp = 0, sp2 = 0, min = Double.POSITIVE_INFINITY; int cnt = 0;
        for (FairAllocator.Wua w : start) {
            double[] st = state.get(w.code);
            Row row = new Row();
            row.code = w.code; row.name = w.name; row.approved = w.approved; row.before = w.before;
            row.scheduled = st[1]; row.actual = st[2];
            row.finalReleased = Math.min(w.approved, st[0]);
            row.remaining = Math.max(0, w.approved - st[0]);
            row.pct = w.approved <= 0 ? 0 : Math.min(100, row.finalReleased / w.approved * 100);
            r.wuas.add(row);
            r.totalApproved += w.approved; r.totalDelivered += row.finalReleased; r.totalRemaining += row.remaining;
            if (w.approved > 0) {
                double p = row.pct / 100; sp += p; sp2 += p * p; cnt++; min = Math.min(min, p);
                if (row.remaining <= 0.0005) { r.fulfilled++; } else if (row.finalReleased > 0) { r.partial++; } else { r.nothing++; }
            }
        }
        r.overallPct = r.totalApproved <= 0 ? 0 : r.totalDelivered / r.totalApproved * 100;
        r.minPct = cnt == 0 ? 0 : min * 100;
        r.jain = cnt == 0 || sp2 == 0 ? 1 : (sp * sp) / (cnt * sp2);
        return r;
    }

    /** Difference B - A in % fulfilled, per WUA code (positive = B is better). */
    public static Map<String, Double> difference(Result a, Result b) {
        Map<String, Double> pa = new LinkedHashMap<>();
        for (Row x : a.wuas) { pa.put(x.code, x.pct); }
        Map<String, Double> out = new LinkedHashMap<>();
        for (Row x : b.wuas) { out.put(x.code, x.pct - pa.getOrDefault(x.code, 0.0)); }
        return out;
    }
}
