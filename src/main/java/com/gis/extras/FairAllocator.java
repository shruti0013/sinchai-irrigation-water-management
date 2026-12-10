package com.gis.extras;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Optimised allocation: splits the water of one release cycle between WUAs using a chosen rule.
 *
 *   PROPORTIONAL : share of the remaining requirement (the rule the application already uses)
 *   EQUAL        : the same amount for everybody, nobody above their remaining requirement
 *   FAIREST      : max-min fairness - raises the lowest "% of approved water fulfilled" first, so every WUA ends the
 *                  cycle as close as possible to the same percentage
 *   TAIL_END     : like FAIREST but WUAs at the tail of the canal system (position 1) aim for a higher percentage
 *
 * Options: minRelease = every WUA gets at least this much first (if the water allows), tailBoost = how strongly the tail-end
 * is favoured (0 = not at all, 0.5 = tail-end aims for 50 % more fulfilment than the head).
 *
 * All quantities are MCM with three decimals; the total never goes above the water available and no WUA gets more than it
 * still needs. Nothing here touches the database, so it can be tested on its own.
 */
public final class FairAllocator {
    private FairAllocator() { }

    public enum Rule {
        PROPORTIONAL("Proportional to remaining requirement"),
        EQUAL("Equal share (capped at what each WUA needs)"),
        FAIREST("Fairest: equalise % of approved water fulfilled"),
        TAIL_END("Protect tail-end WUAs");

        public final String label;
        Rule(String label) { this.label = label; }

        public static Rule parse(String s) {
            if (s != null) { for (Rule r : values()) { if (r.name().equalsIgnoreCase(s.trim())) { return r; } } }
            return PROPORTIONAL;
        }
    }

    public static final class Wua {
        public final String code, name;
        public final double approved;     // approved quantity (MCM)
        public final double before;       // already released before this allocation (MCM)
        public final double position;     // 0 = head of the system ... 1 = tail end (0 if unknown)
        public Wua(String code, String name, double approved, double before, double position) {
            this.code = code; this.name = name == null ? code : name;
            this.approved = Math.max(0, approved); this.before = Math.max(0, before);
            this.position = Math.max(0, Math.min(1, position));
        }
        public double remaining() { return Math.max(0, approved - before); }
    }

    public static final class Result {
        public BigDecimal available, totalRemaining, toAllocate, unallocated;
        public Map<String, BigDecimal> release = new LinkedHashMap<>();
        public Map<String, Double> pctAfter = new LinkedHashMap<>();      // % of approved fulfilled after this allocation
        public double minPct, jain;                                         // fairness figures (see below)
    }

    public static Result allocate(Rule rule, BigDecimal available, List<Wua> all, double minRelease, double tailBoost) {
        Result res = new Result();
        double avail = available == null ? 0 : Math.max(0, available.doubleValue());
        res.available = bd(avail);

        List<Wua> use = new ArrayList<>();
        double total = 0;
        for (Wua w : all) {
            res.release.put(w.code, bd(0));
            if (w.remaining() > 1e-9) { use.add(w); total += w.remaining(); }
        }
        res.totalRemaining = bd(total);
        double toAlloc = Math.min(avail, total);
        res.toAllocate = bd(toAlloc);
        res.unallocated = res.available.subtract(res.toAllocate).max(bd(0));

        int n = use.size();
        double[] rem = new double[n], x = new double[n], before = new double[n];
        for (int i = 0; i < n; i++) { rem[i] = use.get(i).remaining(); before[i] = use.get(i).before; }

        // 1. minimum release for everybody first (scaled down if the water is not enough for all minimums)
        double rest = toAlloc;
        if (minRelease > 0 && n > 0) {
            double[] m = new double[n]; double sm = 0;
            for (int i = 0; i < n; i++) { m[i] = Math.min(minRelease, rem[i]); sm += m[i]; }
            double scale = sm <= rest ? 1 : rest / sm;
            for (int i = 0; i < n; i++) { x[i] = m[i] * scale; rem[i] -= x[i]; before[i] += x[i]; }
            rest -= sm * scale;
        }

        // 2. the rule distributes the rest
        if (rest > 1e-12 && n > 0) {
            double[] add = distribute(rule, rest, use, rem, before, tailBoost);
            for (int i = 0; i < n; i++) { x[i] += add[i]; }
        }

        // 3. round: floor to 0.001, then hand the leftover 0.001 units to the largest fractions (never above a WUA's need)
        long target = Math.round(toAlloc * 1000);
        long[] fl = new long[n]; long sum = 0;
        double[] cap = new double[n], frac = new double[n];
        for (int i = 0; i < n; i++) {
            cap[i] = use.get(i).remaining() * 1000;
            double v = Math.min(x[i] * 1000, cap[i]);
            fl[i] = (long) Math.floor(v + 1e-7);
            frac[i] = v - fl[i];
            sum += fl[i];
        }
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) { order[i] = i; }
        java.util.Arrays.sort(order, Comparator.comparingDouble((Integer i) -> frac[i]).reversed());
        for (int pass = 0; pass < 3 && sum < target; pass++) {
            for (int k = 0; k < n && sum < target; k++) {
                int i = order[k];
                if (fl[i] + 1 <= Math.floor(cap[i] + 1e-7)) { fl[i]++; sum++; }
            }
        }
        for (int i = 0; i < n; i++) { res.release.put(use.get(i).code, BigDecimal.valueOf(fl[i], 3)); }

        // 4. fairness figures over every WUA with an approved quantity
        double sp = 0, sp2 = 0, min = Double.POSITIVE_INFINITY; int cnt = 0;
        for (Wua w : all) {
            if (w.approved <= 0) { continue; }
            double p = Math.min(1, (w.before + res.release.get(w.code).doubleValue()) / w.approved);
            res.pctAfter.put(w.code, p * 100);
            sp += p; sp2 += p * p; cnt++; min = Math.min(min, p);
        }
        res.minPct = cnt == 0 ? 0 : min * 100;
        res.jain = cnt == 0 || sp2 == 0 ? 1 : (sp * sp) / (cnt * sp2);      // Jain's index: 1 = everybody equal
        return res;
    }

    private static double[] distribute(Rule rule, double rest, List<Wua> use, double[] rem, double[] before, double tailBoost) {
        int n = use.size();
        double[] x = new double[n];
        double sumRem = 0;
        for (double r : rem) { sumRem += r; }
        if (sumRem <= 1e-12) { return x; }
        rest = Math.min(rest, sumRem);

        if (rule == Rule.PROPORTIONAL) {
            for (int i = 0; i < n; i++) { x[i] = rest * rem[i] / sumRem; }
            return x;
        }
        if (rule == Rule.EQUAL) {                                    // water-filling on equal amounts
            double lo = 0, hi = 0;
            for (double r : rem) { hi = Math.max(hi, r); }
            for (int it = 0; it < 200; it++) {
                double mid = (lo + hi) / 2, s = 0;
                for (int i = 0; i < n; i++) { s += Math.min(mid, rem[i]); }
                if (s < rest) { lo = mid; } else { hi = mid; }
            }
            for (int i = 0; i < n; i++) { x[i] = Math.min(hi, rem[i]); }
            return fit(x, rest);
        }
        // FAIREST / TAIL_END: find the target level L so that every WUA reaches  min(1, L * weight)  of its approved quantity
        double[] w = new double[n], app = new double[n];
        double minW = Double.POSITIVE_INFINITY;
        for (int i = 0; i < n; i++) {
            w[i] = rule == Rule.TAIL_END ? 1 + Math.max(0, tailBoost) * use.get(i).position : 1;
            app[i] = use.get(i).approved;
            minW = Math.min(minW, w[i]);
        }
        double lo = 0, hi = 1 / minW;
        for (int it = 0; it < 200; it++) {
            double mid = (lo + hi) / 2, s = 0;
            for (int i = 0; i < n; i++) { s += need(mid * w[i], app[i], before[i], rem[i]); }
            if (s < rest) { lo = mid; } else { hi = mid; }
        }
        for (int i = 0; i < n; i++) { x[i] = need(hi * w[i], app[i], before[i], rem[i]); }
        return fit(x, rest);
    }

    private static double need(double fraction, double approved, double before, double remaining) {
        return Math.max(0, Math.min(remaining, Math.min(1, fraction) * approved - before));
    }

    /** Scales tiny numerical differences away so the amounts add up to exactly the water to distribute. */
    private static double[] fit(double[] x, double rest) {
        double s = 0;
        for (double v : x) { s += v; }
        if (s > 0 && Math.abs(s - rest) > 1e-12) { double k = rest / s; for (int i = 0; i < x.length; i++) { x[i] *= k; } }
        return x;
    }

    private static BigDecimal bd(double v) { return BigDecimal.valueOf(Math.round(v * 1000), 3).setScale(3, RoundingMode.HALF_UP); }
}
