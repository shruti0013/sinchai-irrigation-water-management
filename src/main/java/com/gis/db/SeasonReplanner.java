package com.gis.db;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Pure, deterministic seasonal release planning. Amounts are MCM, rounded to 0.001. */
public final class SeasonReplanner {
    public static final BigDecimal WEEKLY_BAND = new BigDecimal("0.15");
    public static final int SCALE = 3;
    private static final BigDecimal UNIT = new BigDecimal("0.001");

    private SeasonReplanner() { }

    public static BigDecimal remainingRequirement(BigDecimal approved, List<BigDecimal> actuals) {
        if (approved == null || approved.signum() < 0 || actuals == null)
            throw new IllegalArgumentException("Approved demand and actual releases are required.");
        BigDecimal released = BigDecimal.ZERO;
        for (BigDecimal actual : actuals) {
            if (actual == null || actual.signum() < 0) throw new IllegalArgumentException("Actual releases cannot be negative.");
            released = released.add(actual);
        }
        return approved.subtract(released).max(BigDecimal.ZERO).setScale(SCALE, RoundingMode.HALF_UP);
    }

    /** Actual may exceed its weekly plan, but never the remaining approved requirement or water cap. */
    public static void validateActual(BigDecimal actual, BigDecimal remainingRequirement, BigDecimal weeklyAvailable) {
        BigDecimal value = amount(actual);
        if (value.compareTo(amount(remainingRequirement)) > 0)
            throw new IllegalArgumentException("Actual release exceeds the remaining approved requirement.");
        if (value.compareTo(amount(weeklyAvailable)) > 0)
            throw new IllegalArgumentException("Actual release exceeds water available for the week.");
    }

    public record Need(String wuaCode, BigDecimal remainingMcm, int priority) {
        public Need {
            if (wuaCode == null || wuaCode.isBlank()) throw new IllegalArgumentException("WUA code is required.");
            if (remainingMcm == null || remainingMcm.signum() < 0) throw new IllegalArgumentException("Remaining demand cannot be negative.");
            if (priority < 1 || priority > 3) throw new IllegalArgumentException("Priority must be 1 (High), 2 (Normal), or 3 (Low).");
            remainingMcm = remainingMcm.setScale(SCALE, RoundingMode.HALF_UP);
        }
    }

    public record Result(BigDecimal[][] amounts, List<BigDecimal> weeklyTotals,
                         Map<String, BigDecimal> allocatedByWua,
                         Map<String, BigDecimal> shortfallByWua, List<String> warnings) { }

    /** Allocate season water in proportion to each WUA's remaining requirement, then spread it across weeks. */
    public static Result plan(List<Need> needs, List<BigDecimal> weeklyAvailable) {
        if (needs == null || weeklyAvailable == null) throw new IllegalArgumentException("Needs and weekly availability are required.");
        int weeks = weeklyAvailable.size();
        BigDecimal[][] matrix = new BigDecimal[needs.size()][weeks];
        for (BigDecimal[] row : matrix) java.util.Arrays.fill(row, zero());
        if (weeks == 0 || needs.isEmpty()) return result(needs, matrix, weeklyAvailable, List.of());

        BigDecimal totalNeed = needs.stream().map(Need::remainingMcm).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalAvailable = weeklyAvailable.stream().map(SeasonReplanner::validCap).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal total = totalNeed.min(totalAvailable).setScale(SCALE, RoundingMode.DOWN);
        BigDecimal[] rowTargets = allocateProportionally(needs, total);
        BigDecimal[] columnTargets = evenColumns(weeklyAvailable, total);

        BigDecimal[] columnLeft = columnTargets.clone();
        for (int row : rowOrder(needs)) {
            BigDecimal[] spread = evenColumns(java.util.Arrays.asList(columnLeft), rowTargets[row]);
            for (int week = 0; week < weeks; week++) {
                matrix[row][week] = spread[week];
                columnLeft[week] = columnLeft[week].subtract(spread[week]);
            }
        }
        // Fill any rounding gaps while preserving both row targets and weekly caps.
        for (int week = 0; week < weeks; week++) {
            BigDecimal used = BigDecimal.ZERO;
            for (BigDecimal[] row : matrix) used = used.add(row[week]);
            BigDecimal capLeft = columnTargets[week].subtract(used).max(BigDecimal.ZERO);
            for (int row : rowOrder(needs)) {
                BigDecimal rowUsed = BigDecimal.ZERO;
                for (BigDecimal value : matrix[row]) rowUsed = rowUsed.add(value);
                BigDecimal rowLeft = rowTargets[row].subtract(rowUsed).max(BigDecimal.ZERO);
                BigDecimal add = capLeft.min(rowLeft);
                if (add.signum() > 0) {
                    matrix[row][week] = matrix[row][week].add(add);
                    capLeft = capLeft.subtract(add);
                }
            }
        }
        return result(needs, matrix, weeklyAvailable, bandWarnings(columnTargets));
    }

    /** Keep one edited WUA/week cell exact; regenerate the remaining matrix under row demand and weekly caps. */
    public static Result rebalanceWithFixedCell(List<Need> needs, List<BigDecimal> weeklyAvailable,
                                                int fixedRow, int fixedWeek, BigDecimal fixedAmount) {
        Map<Integer, Map<Integer, BigDecimal>> fixed = new LinkedHashMap<>();
        fixed.put(fixedRow, Map.of(fixedWeek, fixedAmount));
        return rebalanceWithFixedCells(needs, weeklyAvailable, fixed);
    }

    /** Keep all user-edited cells exact, then rebalance every other cell within demand and weekly caps. */
    public static Result rebalanceWithFixedCells(List<Need> needs, List<BigDecimal> weeklyAvailable,
                                                 Map<Integer, Map<Integer, BigDecimal>> fixedCells) {
        if (needs == null || weeklyAvailable == null || fixedCells == null)
            throw new IllegalArgumentException("Needs, weekly availability, and edited cells are required.");
        int rows = needs.size(), weeks = weeklyAvailable.size();
        BigDecimal[] rowFixed = new BigDecimal[rows], weekFixed = new BigDecimal[weeks];
        java.util.Arrays.fill(rowFixed, zero());
        java.util.Arrays.fill(weekFixed, zero());
        Map<Integer, Map<Integer, BigDecimal>> fixed = new LinkedHashMap<>();
        for (Map.Entry<Integer, Map<Integer, BigDecimal>> row : fixedCells.entrySet()) {
            int r = row.getKey();
            if (r < 0 || r >= rows) throw new IllegalArgumentException("Choose a valid WUA row.");
            Map<Integer, BigDecimal> cells = new LinkedHashMap<>();
            for (Map.Entry<Integer, BigDecimal> cell : row.getValue().entrySet()) {
                int w = cell.getKey();
                if (w < 0 || w >= weeks) throw new IllegalArgumentException("Choose a valid week.");
                BigDecimal value = amount(cell.getValue());
                cells.put(w, value);
                rowFixed[r] = rowFixed[r].add(value);
                weekFixed[w] = weekFixed[w].add(value);
            }
            fixed.put(r, cells);
        }
        for (int r = 0; r < rows; r++) {
            if (rowFixed[r].compareTo(needs.get(r).remainingMcm()) > 0)
                throw new IllegalArgumentException("Edited values exceed the remaining requirement for WUA " + needs.get(r).wuaCode() + ".");
        }
        for (int w = 0; w < weeks; w++) {
            if (weekFixed[w].compareTo(validCap(weeklyAvailable.get(w))) > 0)
                throw new IllegalArgumentException("Edited values exceed the available water for week " + (w + 1) + ".");
        }
        List<Need> residualNeeds = new ArrayList<>(needs);
        List<BigDecimal> residualCaps = new ArrayList<>(weeklyAvailable);
        for (int r = 0; r < rows; r++) {
            Need old = residualNeeds.get(r);
            residualNeeds.set(r, new Need(old.wuaCode(), old.remainingMcm().subtract(rowFixed[r]), old.priority()));
        }
        boolean partialFixedColumn = false;
        for (int w = 0; w < weeks; w++) {
            int fixedCount = 0;
            for (int r = 0; r < rows; r++) if (fixed.getOrDefault(r, Map.of()).containsKey(w)) fixedCount++;
            residualCaps.set(w, fixedCount == rows
                    ? zero()
                    : validCap(residualCaps.get(w)).subtract(weekFixed[w]));
            if (fixedCount > 0 && fixedCount < rows) partialFixedColumn = true;
        }
        // Re-run the same proportional and even-week allocator used for Generate Plan.
        // The former max-flow fallback had no fairness objective: it could fill one
        // later week to its cap and leave another week unusually low.
        Result residual = plan(residualNeeds, residualCaps);
        BigDecimal[][] regenerated = residual.amounts();
        long[][] flow = null;
        int firstRow = 1, firstWeek = firstRow + rows, sink = firstWeek + weeks;
        if (partialFixedColumn) {
            int source = 0;
            long[][] capacity = new long[sink + 1][sink + 1];
            flow = new long[sink + 1][sink + 1];
            long[] weekCapUnits = new long[weeks];
            long targetTotal = 0;
            for (int row = 0; row < rows; row++) {
                BigDecimal rowTotal = BigDecimal.ZERO;
                for (BigDecimal value : regenerated[row]) rowTotal = rowTotal.add(value);
                long units = rowTotal.movePointRight(SCALE).longValueExact();
                capacity[source][firstRow + row] = units;
                targetTotal += units;
            }
            for (int week = 0; week < weeks; week++) {
                BigDecimal target = residual.weeklyTotals().get(week);
                BigDecimal cap = validCap(residualCaps.get(week));
                weekCapUnits[week] = cap.movePointRight(SCALE).longValueExact();
                capacity[firstWeek + week][sink] = Math.min(target.movePointRight(SCALE).longValueExact(), weekCapUnits[week]);
            }
            for (int row = 0; row < rows; row++) for (int week = 0; week < weeks; week++)
                if (!fixed.getOrDefault(row, Map.of()).containsKey(week)) capacity[firstRow + row][firstWeek + week] = targetTotal;
            long sent = sendFlow(capacity, flow, source, sink);
            if (sent < targetTotal) {
                for (int week = 0; week < weeks; week++) capacity[firstWeek + week][sink] = weekCapUnits[week];
                sendFlow(capacity, flow, source, sink);
            }
        }
        BigDecimal[][] combined = new BigDecimal[rows][weeks];
        for (int row = 0; row < rows; row++) {
            for (int week = 0; week < weeks; week++) {
                combined[row][week] = fixed.getOrDefault(row, Map.of()).containsKey(week)
                        ? fixed.get(row).get(week)
                        : flow == null ? regenerated[row][week]
                        : BigDecimal.valueOf(flow[firstRow + row][firstWeek + week], SCALE);
            }
        }
        return result(needs, combined, weeklyAvailable, residual.warnings());
    }

    /** Small transportation flow used only when fixed cells do not cover a whole week. */
    private static long sendFlow(long[][] capacity, long[][] flow, int source, int sink) {
        long total = 0;
        int nodes = capacity.length;
        while (true) {
            int[] parent = new int[nodes];
            java.util.Arrays.fill(parent, -1);
            parent[source] = source;
            int[] queue = new int[nodes];
            int head = 0, tail = 0;
            queue[tail++] = source;
            while (head < tail && parent[sink] < 0) {
                int from = queue[head++];
                for (int to = 0; to < nodes; to++) {
                    if (parent[to] >= 0 || capacity[from][to] - flow[from][to] <= 0) continue;
                    parent[to] = from;
                    queue[tail++] = to;
                    if (to == sink) break;
                }
            }
            if (parent[sink] < 0) return total;
            long add = Long.MAX_VALUE;
            for (int node = sink; node != source; node = parent[node])
                add = Math.min(add, capacity[parent[node]][node] - flow[parent[node]][node]);
            for (int node = sink; node != source; node = parent[node]) {
                int from = parent[node];
                flow[from][node] += add;
                flow[node][from] -= add;
            }
            total += add;
        }
    }

    private static BigDecimal[] allocateProportionally(List<Need> needs, BigDecimal total) {
        BigDecimal[] out = new BigDecimal[needs.size()];
        java.util.Arrays.fill(out, zero());
        Map<Integer, BigDecimal> remaining = new LinkedHashMap<>();
        for (int i = 0; i < needs.size(); i++) remaining.put(i, needs.get(i).remainingMcm());
        AllocationService.Plan plan = AllocationService.plan(total, remaining);
        for (int i = 0; i < needs.size(); i++) out[i] = plan.release.getOrDefault(i, zero());
        return out;
    }

    private static BigDecimal[] evenColumns(List<BigDecimal> caps, BigDecimal total) {
        BigDecimal[] out = new BigDecimal[caps.size()];
        java.util.Arrays.fill(out, zero());
        List<Integer> active = new ArrayList<>();
        for (int i = 0; i < caps.size(); i++) if (validCap(caps.get(i)).signum() > 0) active.add(i);
        BigDecimal left = total;
        while (left.signum() > 0 && !active.isEmpty()) {
            BigDecimal each = left.divide(BigDecimal.valueOf(active.size()), SCALE, RoundingMode.DOWN);
            if (each.signum() == 0) each = UNIT;
            List<Integer> next = new ArrayList<>();
            BigDecimal given = BigDecimal.ZERO;
            BigDecimal remainingThisRound = left;
            for (int i : active) {
                BigDecimal room = validCap(caps.get(i)).subtract(out[i]);
                BigDecimal add = room.min(each).min(remainingThisRound);
                out[i] = out[i].add(add);
                given = given.add(add);
                remainingThisRound = remainingThisRound.subtract(add);
                if (room.compareTo(add) > 0) next.add(i);
            }
            left = left.subtract(given);
            if (given.signum() == 0) break;
            active = next;
        }
        return out;
    }

    private static Result result(List<Need> needs, BigDecimal[][] matrix, List<BigDecimal> caps, List<String> priorWarnings) {
        List<BigDecimal> totals = new ArrayList<>();
        Map<String, BigDecimal> allocated = new LinkedHashMap<>(), shortfall = new LinkedHashMap<>();
        for (int row = 0; row < needs.size(); row++) {
            BigDecimal sum = BigDecimal.ZERO;
            for (BigDecimal v : matrix[row]) sum = sum.add(v);
            allocated.put(needs.get(row).wuaCode(), sum.setScale(SCALE, RoundingMode.HALF_UP));
            BigDecimal unmet = needs.get(row).remainingMcm().subtract(sum).max(BigDecimal.ZERO);
            if (unmet.signum() > 0) shortfall.put(needs.get(row).wuaCode(), unmet.setScale(SCALE, RoundingMode.HALF_UP));
        }
        for (int week = 0; week < (matrix.length == 0 ? caps.size() : matrix[0].length); week++) {
            BigDecimal sum = BigDecimal.ZERO;
            for (BigDecimal[] row : matrix) sum = sum.add(row[week]);
            totals.add(sum.setScale(SCALE, RoundingMode.HALF_UP));
        }
        List<String> warnings = new ArrayList<>(priorWarnings);
        BigDecimal total = totals.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal average = totals.isEmpty() ? BigDecimal.ZERO : total.divide(BigDecimal.valueOf(totals.size()), SCALE, RoundingMode.HALF_UP);
        if (average.signum() > 0) {
            BigDecimal low = average.multiply(BigDecimal.ONE.subtract(WEEKLY_BAND));
            BigDecimal high = average.multiply(BigDecimal.ONE.add(WEEKLY_BAND));
            for (int i = 0; i < totals.size(); i++) {
                if (totals.get(i).compareTo(low) < 0 || totals.get(i).compareTo(high) > 0)
                    warnings.add("Week " + (i + 1) + " is outside the 15% weekly band because availability or demand limits the balance.");
            }
        }
        return new Result(matrix, List.copyOf(totals), Map.copyOf(allocated), Map.copyOf(shortfall), List.copyOf(warnings));
    }

    private static List<String> bandWarnings(BigDecimal[] totals) { return List.of(); }
    private static List<Integer> rowOrder(List<Need> needs) {
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < needs.size(); i++) order.add(i);
        return order;
    }
    private static BigDecimal validCap(BigDecimal n) { return n == null || n.signum() < 0 ? zero() : n.setScale(SCALE, RoundingMode.DOWN); }
    private static BigDecimal amount(BigDecimal n) { if (n == null || n.signum() < 0) throw new IllegalArgumentException("Release amount cannot be negative."); return n.setScale(SCALE, RoundingMode.HALF_UP); }
    private static BigDecimal zero() { return BigDecimal.ZERO.setScale(SCALE); }
}
