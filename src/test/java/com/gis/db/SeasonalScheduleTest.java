package com.gis.db;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import junit.framework.TestCase;

public class SeasonalScheduleTest extends TestCase {
    private static BigDecimal m(String value) { return new BigDecimal(value); }
    private static List<BigDecimal> caps(String amount, int weeks) {
        List<BigDecimal> values = new ArrayList<>();
        for (int i = 0; i < weeks; i++) values.add(m(amount));
        return values;
    }
    private static BigDecimal sum(BigDecimal[] values) {
        BigDecimal total = BigDecimal.ZERO;
        for (BigDecimal value : values) total = total.add(value);
        return total;
    }

    public void testEvenSpreadKeepsSeasonTotalAndWeeklyTotalsSimilar() {
        SeasonReplanner.Result result = SeasonReplanner.plan(
                List.of(new SeasonReplanner.Need("01", m("60"), 2), new SeasonReplanner.Need("02", m("30"), 2)),
                caps("7.5", 12));
        assertEquals(m("60.000"), sum(result.amounts()[0]));
        assertEquals(m("30.000"), sum(result.amounts()[1]));
        for (BigDecimal total : result.weeklyTotals()) assertEquals(m("7.500"), total);
        assertTrue(result.warnings().isEmpty());
    }

    public void testCarryForwardAfterShortfallUsesActualNotPlan() {
        BigDecimal remaining = SeasonReplanner.remainingRequirement(m("60"), List.of(m("3")));
        assertEquals(m("57.000"), remaining);
        SeasonReplanner.Result result = SeasonReplanner.plan(List.of(new SeasonReplanner.Need("01", remaining, 2)), caps("5.182", 11));
        assertEquals(m("57.000"), sum(result.amounts()[0]));
    }

    public void testOverReleaseComparedWithWeeklyPlanIsAllowedWithinRequirementAndWater() {
        SeasonReplanner.validateActual(m("8"), m("60"), m("10"));
        try {
            SeasonReplanner.validateActual(m("61"), m("60"), m("100"));
            fail("Must not exceed remaining requirement");
        } catch (IllegalArgumentException expected) { }
    }

    public void testManualEditKeepsCellAndRebalancesOtherWeeks() {
        SeasonReplanner.Result result = SeasonReplanner.rebalanceWithFixedCell(
                List.of(new SeasonReplanner.Need("01", m("12"), 1), new SeasonReplanner.Need("02", m("12"), 2)),
                caps("4", 6), 0, 0, m("3"));
        assertEquals(m("3.000"), result.amounts()[0][0]);
        assertEquals(m("24.000"), sum(result.amounts()[0]).add(sum(result.amounts()[1])));
        for (BigDecimal week : result.weeklyTotals()) assertEquals(m("4.000"), week);
    }

    public void testShortageIsAllocatedProportionallyAcrossAllWuas() {
        SeasonReplanner.Result result = SeasonReplanner.plan(List.of(
                new SeasonReplanner.Need("high", m("20"), 1),
                new SeasonReplanner.Need("normal", m("20"), 2),
                new SeasonReplanner.Need("low", m("20"), 3)), caps("1", 6));
        assertEquals(m("2.000"), result.allocatedByWua().get("high"));
        assertEquals(m("2.000"), result.allocatedByWua().get("normal"));
        assertEquals(m("2.000"), result.allocatedByWua().get("low"));
        assertEquals(m("18.000"), result.shortfallByWua().get("high"));
        assertEquals(m("18.000"), result.shortfallByWua().get("normal"));
        assertEquals(m("18.000"), result.shortfallByWua().get("low"));
    }

    public void testFulfilledWuaReceivesNoFurtherWater() {
        SeasonReplanner.Result result = SeasonReplanner.plan(List.of(
                new SeasonReplanner.Need("done", BigDecimal.ZERO, 1),
                new SeasonReplanner.Need("open", m("6"), 2)), caps("1", 6));
        assertEquals(m("0.000"), sum(result.amounts()[0]));
        assertEquals(m("6.000"), sum(result.amounts()[1]));
    }

    public void testNoWeeksReportsEntireNeedAsUnmet() {
        SeasonReplanner.Result result = SeasonReplanner.plan(List.of(new SeasonReplanner.Need("01", m("6"), 2)), List.of());
        assertEquals(0, result.amounts()[0].length);
        assertEquals(m("6.000"), result.shortfallByWua().get("01"));
    }

    public void testSeasonEndDoesNotCreateAWeek() {
        BigDecimal[][] result = SeasonSchedule.generate(List.of(new SeasonSchedule.Demand("01", m("5"))), m("5"), 0);
        assertEquals(1, result.length);
        assertEquals(0, result[0].length);
    }

    public void testBandWarningAppearsWhenWeeklyCapacityMakesItImpossible() {
        SeasonReplanner.Result result = SeasonReplanner.plan(
                List.of(new SeasonReplanner.Need("01", m("8"), 2)), List.of(m("1"), m("1"), m("6")));
        assertEquals(m("8.000"), sum(result.weeklyTotals().toArray(BigDecimal[]::new)));
        assertFalse(result.warnings().isEmpty());
    }
}
