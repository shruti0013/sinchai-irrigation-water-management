package com.gis.db;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

public final class SeasonSchedule {
    public static final int WEEKS = 12;
    public static final ZoneId INDIA = ZoneId.of("Asia/Kolkata");
    public static final List<String> SEASONS = List.of("Kharif", "Rabi", "Summer");

    private SeasonSchedule() {}

    public static LocalDate start(String season, int year) {
        return LocalDate.of(year, switch (season) {
            case "Kharif" -> 6;
            case "Rabi" -> 10;
            case "Summer" -> 3;
            default -> throw new IllegalArgumentException("Choose a valid season.");
        }, 1);
    }

    public static LocalDate demandDeadline(String season, int year) {
        LocalDate start = start(season, year);
        return "Rabi".equals(season) ? start.plusMonths(1) : start;
    }

    public record Demand(String code, BigDecimal amount, BigDecimal approved, BigDecimal previous, int priority) {
        public Demand(String code, BigDecimal amount) {
            this(code, amount, amount, BigDecimal.ZERO, 2);
        }
        public Demand(String code, BigDecimal amount, BigDecimal approved, BigDecimal previous) {
            this(code, amount, approved, previous, 2);
        }
    }

    public static LocalDate end(String season, int year) {
        LocalDate start = start(season, year);
        return start.plusMonths(switch (season) {
            case "Kharif" -> 5;
            case "Rabi" -> 6;
            default -> 3;
        }).minusDays(1);
    }
    public record Input(String season, int year, String dam, BigDecimal live, BigDecimal available,
                        LocalDate releaseStart, List<Demand> demands, List<String> notes) {
        public int weeks() {
            long days = java.time.temporal.ChronoUnit.DAYS.between(releaseStart, end(season, year)) + 1;
            return (int) Math.min(WEEKS, Math.max(0, (days + 6) / 7));
        }

        public LocalDate weekEnd(int week) {
            LocalDate last = releaseStart.plusWeeks(week).plusDays(6);
            LocalDate seasonEnd = end(season, year);
            return last.isBefore(seasonEnd) ? last : seasonEnd;
        }
    }

    public static BigDecimal[][] generate(List<Demand> demands, BigDecimal available) {
        return generate(demands, available, WEEKS);
    }

    public static BigDecimal[][] generate(List<Demand> demands, BigDecimal available, int weeks) {
        if (weeks < 0) throw new IllegalArgumentException("Week count cannot be negative.");
        if (weeks == 0 || demands.isEmpty()) return new BigDecimal[demands.size()][weeks];
        BigDecimal total = available == null || available.signum() < 0 ? BigDecimal.ZERO
                : available.setScale(3, RoundingMode.DOWN);
        List<BigDecimal> caps = weeklyCaps(total, weeks);
        List<SeasonReplanner.Need> needs = demands.stream()
                .map(d -> new SeasonReplanner.Need(d.code(), d.amount(), d.priority())).toList();
        return SeasonReplanner.plan(needs, caps).amounts();
    }

    /** Maximum for an individual week: total available water divided by the 12-week plan. */
    public static BigDecimal highWeeklyCap(BigDecimal available, int weeks) {
        if (weeks <= 0) return BigDecimal.ZERO.setScale(3);
        BigDecimal total = available == null || available.signum() < 0 ? BigDecimal.ZERO
                : available.setScale(3, RoundingMode.DOWN);
        return total.divide(BigDecimal.valueOf(weeks), 3, RoundingMode.CEILING);
    }

    /** Split the season budget into weekly capacities without losing rounding units. */
    public static List<BigDecimal> weeklyCaps(BigDecimal available, int weeks) {
        if (weeks <= 0) return List.of();
        BigDecimal total = available == null || available.signum() < 0 ? BigDecimal.ZERO
                : available.setScale(3, RoundingMode.DOWN);
        BigDecimal each = total.divide(BigDecimal.valueOf(weeks), 3, RoundingMode.DOWN);
        BigDecimal remainder = total.subtract(each.multiply(BigDecimal.valueOf(weeks)));
        int extraUnits = remainder.movePointRight(3).intValueExact();
        List<BigDecimal> caps = new java.util.ArrayList<>(weeks);
        for (int week = 0; week < weeks; week++)
            caps.add(each.add(week < extraUnits ? new BigDecimal("0.001") : BigDecimal.ZERO));
        return List.copyOf(caps);
    }
}
