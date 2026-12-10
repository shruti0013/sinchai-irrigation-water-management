package com.gis.db;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Release scheduling calculation, kept apart from the database code so the allocation rule can be replaced later
 * (for example by an operational rotation rule) without touching anything else.
 *
 *   Water to Allocate = min( water available for the cycle, total remaining requirement of the selected WUAs )
 *   The part of the available water that is not allocated stays unallocated; no WUA gets more than it still needs.
 */
public final class AllocationService {

    private AllocationService() { }

    public static final int SCALE = 3;                      // MCM, three decimals everywhere in the application

    /** How the water to allocate is divided between the selected WUAs. Replace this to change the formula. */
    public interface Rule {
        /** @param remaining id -> remaining requirement (selected WUAs only, all above zero)
         *  @return id -> proposed release; the sum must not exceed toAllocate and no value may exceed its remaining */
        Map<Integer, BigDecimal> split(BigDecimal toAllocate, Map<Integer, BigDecimal> remaining);
    }

    /** Result of one calculation. */
    public static final class Plan {
        public BigDecimal available = BigDecimal.ZERO;
        public BigDecimal totalRemaining = BigDecimal.ZERO;     // of the selected WUAs
        public BigDecimal toAllocate = BigDecimal.ZERO;
        public BigDecimal unallocated = BigDecimal.ZERO;        // available - toAllocate
        public Map<Integer, BigDecimal> release = new LinkedHashMap<>();
    }

    /** Proposed Release = Water to Allocate x (WUA remaining / total remaining of the selected WUAs). */
    public static final Rule PROPORTIONAL = (toAllocate, remaining) -> {

        Map<Integer, BigDecimal> out = new LinkedHashMap<>();
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal r : remaining.values()) { total = total.add(r); }

        if (total.signum() <= 0 || toAllocate.signum() <= 0) {          // nothing to divide, never divide by zero
            for (Integer id : remaining.keySet()) { out.put(id, zero()); }
            return out;
        }

        // round every share DOWN so the sum can never pass the water to allocate ...
        Map<Integer, BigDecimal> exact = new LinkedHashMap<>();
        BigDecimal given = BigDecimal.ZERO;
        for (Map.Entry<Integer, BigDecimal> e : remaining.entrySet()) {
            BigDecimal share = toAllocate.multiply(e.getValue()).divide(total, 12, RoundingMode.HALF_UP);
            BigDecimal floor = share.setScale(SCALE, RoundingMode.DOWN);
            if (floor.compareTo(e.getValue()) > 0) { floor = e.getValue(); }
            exact.put(e.getKey(), share);
            out.put(e.getKey(), floor);
            given = given.add(floor);
        }

        // ... then hand the few leftover 0.001 units to the largest fractions (still never above a WUA's remaining)
        BigDecimal unit = BigDecimal.ONE.movePointLeft(SCALE);
        BigDecimal left = toAllocate.subtract(given);
        List<Integer> order = new ArrayList<>(out.keySet());
        order.sort(Comparator.comparing((Integer id) -> exact.get(id).subtract(out.get(id))).reversed());
        for (Integer id : order) {
            if (left.compareTo(unit) < 0) { break; }
            if (out.get(id).add(unit).compareTo(remaining.get(id)) <= 0) {
                out.put(id, out.get(id).add(unit));
                left = left.subtract(unit);
            }
        }
        return out;
    };

    public static Plan plan(BigDecimal available, Map<Integer, BigDecimal> selectedRemaining) {
        return plan(available, selectedRemaining, PROPORTIONAL);
    }

    public static Plan plan(BigDecimal available, Map<Integer, BigDecimal> selectedRemaining, Rule rule) {

        Plan p = new Plan();
        p.available = available == null || available.signum() < 0 ? zero() : available.setScale(SCALE, RoundingMode.HALF_UP);

        Map<Integer, BigDecimal> usable = new LinkedHashMap<>();       // a fulfilled WUA (remaining 0) gets nothing
        for (Map.Entry<Integer, BigDecimal> e : selectedRemaining.entrySet()) {
            BigDecimal r = e.getValue() == null ? BigDecimal.ZERO : e.getValue();
            if (r.signum() > 0) {
                usable.put(e.getKey(), r);
                p.totalRemaining = p.totalRemaining.add(r);
            } else {
                p.release.put(e.getKey(), zero());
            }
        }

        p.totalRemaining = p.totalRemaining.setScale(SCALE, RoundingMode.HALF_UP);
        p.toAllocate = p.available.min(p.totalRemaining);
        p.unallocated = p.available.subtract(p.toAllocate);
        p.release.putAll(rule.split(p.toAllocate, usable));
        return p;
    }

    private static BigDecimal zero() { return BigDecimal.ZERO.setScale(SCALE); }
}
