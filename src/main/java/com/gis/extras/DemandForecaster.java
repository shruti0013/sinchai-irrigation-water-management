package com.gis.extras;

import java.util.ArrayList;
import java.util.List;

/**
 * Seasonal demand forecast for ONE WUA and ONE season type (all Kharif, or all Rabi), from its past approved quantities.
 *
 *   0 past seasons : no model - the entitlement (the maximum) is shown, confidence "none"
 *   1 past season  : the last value, range +/- 20 %
 *   2 past seasons : 60 % last + 40 % before, range +/- 15 %
 *   3 or more      : exponentially weighted average + half of the average yearly change (damped trend); the range comes from
 *                    how wrong the same method was on the earlier seasons (leave-one-out)
 *   rainfall       : if at least 4 seasons also have a rainfall figure and rainfall explains the demand reasonably (R2 >= 0.3),
 *                    the forecast is blended 50/50 with a demand-vs-rainfall line, using the expected rainfall you give
 *
 * The result is capped at the entitlement. It is an estimate for planning, and the output says how many seasons it rests on.
 */
public final class DemandForecaster {
    private DemandForecaster() { }

    public static final class Point {
        public final int year; public final double demand; public final Double rainMm;
        public Point(int year, double demand, Double rainMm) { this.year = year; this.demand = demand; this.rainMm = rainMm; }
    }
    public static final class Forecast {
        public double value, low, high, backtestMape = Double.NaN;
        public int seasons;
        public String method, confidence, note;
        public boolean usedRain;
    }

    public static Forecast forecast(List<Point> history, Double entitlement, Double expectedRainMm) {
        List<Point> h = new ArrayList<>(history);
        h.sort((a, b) -> Integer.compare(a.year, b.year));
        Forecast f = new Forecast();
        f.seasons = h.size();
        if (h.isEmpty()) {
            f.value = entitlement == null ? 0 : entitlement; f.low = f.value; f.high = f.value;
            f.method = "no history: entitlement shown"; f.confidence = "none";
            f.note = "No past season was found for this WUA, so the entitlement (the maximum) is shown.";
            return f;
        }
        double[] y = new double[h.size()];
        for (int i = 0; i < y.length; i++) { y[i] = h.get(i).demand; }

        double base = predict(y, y.length);
        f.method = y.length == 1 ? "last season" : y.length == 2 ? "weighted last two seasons" : "weighted average with damped trend";

        // leave-one-out errors of the same method
        List<Double> errs = new ArrayList<>(); double ape = 0; int apeN = 0;
        for (int t = 1; t < y.length; t++) {
            double p = predict(java.util.Arrays.copyOf(y, t), t);
            errs.add(y[t] - p);
            if (y[t] > 0) { ape += Math.abs(y[t] - p) / y[t]; apeN++; }
        }
        if (apeN > 0) { f.backtestMape = ape / apeN * 100; }

        double value = base;
        // rainfall blend
        if (expectedRainMm != null && h.size() >= 4) {
            List<double[]> xy = new ArrayList<>();
            for (Point p : h) { if (p.rainMm != null) { xy.add(new double[] { p.rainMm, p.demand }); } }
            if (xy.size() >= 4) {
                double[] fit = ols(xy);                       // intercept, slope, r2
                if (fit != null && fit[2] >= 0.3) {
                    double byRain = fit[0] + fit[1] * expectedRainMm;
                    value = 0.5 * base + 0.5 * Math.max(0, byRain);
                    f.usedRain = true;
                    f.method += " + rainfall (R2 " + String.format("%.2f", fit[2]) + ")";
                }
            }
        }
        double width;
        if (y.length >= 3 && errs.size() >= 2) {
            double ss = 0; for (double e : errs) { ss += e * e; }
            width = 1.28 * Math.sqrt(ss / errs.size());       // about an 80 % range
        } else {
            width = value * (y.length == 1 ? 0.20 : 0.15);
        }
        f.value = clamp(value, entitlement);
        f.low = clamp(value - width, entitlement);
        f.high = clamp(value + width, entitlement);
        f.confidence = y.length >= 4 ? "medium" : y.length == 3 ? "low-medium" : "low";
        f.note = "Based on " + y.length + " past season" + (y.length == 1 ? "" : "s") + ". "
                + (y.length < 4 ? "Too few seasons for a reliable forecast: treat it as an indication only." : "Range is an approximate 80 % interval.");
        return f;
    }

    private static double clamp(double v, Double cap) {
        double r = Math.max(0, v);
        return cap == null ? r : Math.min(r, cap);
    }

    /** One-step-ahead prediction from the first n values. */
    static double predict(double[] y, int n) {
        if (n == 1) { return y[0]; }
        if (n == 2) { return 0.6 * y[1] + 0.4 * y[0]; }
        double alpha = 0.5, ew = y[0];
        for (int i = 1; i < n; i++) { ew = alpha * y[i] + (1 - alpha) * ew; }
        double slope = (y[n - 1] - y[0]) / (n - 1);
        return Math.max(0, ew + 0.5 * slope);
    }

    /** Ordinary least squares y = a + b x. Returns {a, b, r2} or null if x does not vary. */
    static double[] ols(List<double[]> xy) {
        int n = xy.size(); double sx = 0, sy = 0;
        for (double[] p : xy) { sx += p[0]; sy += p[1]; }
        double mx = sx / n, my = sy / n, sxx = 0, sxy = 0, syy = 0;
        for (double[] p : xy) { sxx += (p[0] - mx) * (p[0] - mx); sxy += (p[0] - mx) * (p[1] - my); syy += (p[1] - my) * (p[1] - my); }
        if (sxx < 1e-12) { return null; }
        double b = sxy / sxx, a = my - b * mx;
        double r2 = syy < 1e-12 ? 0 : (sxy * sxy) / (sxx * syy);
        return new double[] { a, b, r2 };
    }
}
