package com.gis.controller;

import java.math.BigDecimal;

import com.gis.model.WaterEntitlement;

/**
 * One place for the entitlement form rules, used by the "add" and the "edit" servlets,
 * so the two screens can never accept different things.
 */
final class EntitlementInput {

    private EntitlementInput() { }

    /** Result: either a ready entitlement or a message for the user. */
    static final class Result {
        final WaterEntitlement value;
        final String error;
        Result(WaterEntitlement v, String e) { value = v; error = e; }
    }

    /** Interface kept tiny so the helper stays independent of the servlet API. */
    interface Source {
        String get(String name);
    }

    static Result read(Source in) {

        String wuaCode = clean(in.get("wuaCode"));
        String season = WebUtil.canonicalSeason(in.get("season"));
        String yearText = clean(in.get("seasonYear"));
        String mcmText = clean(in.get("entitlementMcm"));
        String remarks = WebUtil.clean(in.get("remarks"));

        if (wuaCode.isEmpty() || clean(in.get("season")).isEmpty() || yearText.isEmpty() || mcmText.isEmpty()) {
            return fail("Please fill all required fields.");
        }
        if (season == null) {
            return fail("Choose Kharif, Rabi or Summer as the season.");
        }

        int year;
        try {
            year = Integer.parseInt(yearText);
        } catch (NumberFormatException e) {
            return fail("Season year must be a valid year.");
        }
        if (!WebUtil.yearOk(year)) {
            return fail("Season year must be between " + WebUtil.FIRST_YEAR + " and "
                    + (WebUtil.currentYear() + WebUtil.YEARS_AHEAD) + ".");
        }

        BigDecimal mcm;
        try {
            mcm = WebUtil.dec(mcmText);
        } catch (NumberFormatException e) {
            return fail("The entitlement must be a valid number (for example 100 or 12.5).");
        }
        if (mcm == null || mcm.signum() < 0) {
            return fail("Water entitlement cannot be negative.");
        }
        if (mcm.signum() == 0) {
            return fail("Water entitlement must be more than zero. Mark the record as previous (inactive) instead.");
        }
        if (mcm.compareTo(WebUtil.MAX_MCM) > 0) {
            return fail("Water entitlement cannot be more than " + WebUtil.MAX_MCM.toPlainString() + " MCM.");
        }
        if (remarks.length() > WebUtil.MAX_REMARKS) {
            return fail("Remarks cannot be longer than " + WebUtil.MAX_REMARKS + " characters.");
        }

        WaterEntitlement e = new WaterEntitlement();
        e.setWuaCode(wuaCode);
        e.setSeason(season);
        e.setSeasonYear(year);
        e.setEntitlementMcm(mcm.doubleValue());
        e.setUnit("MCM");                                   // the application works in MCM only; the form fixes the unit
        e.setRemarks(remarks);
        e.setActive("true".equalsIgnoreCase(in.get("active")));
        return new Result(e, null);
    }

    private static Result fail(String msg) { return new Result(null, msg); }

    private static String clean(String s) { return s == null ? "" : s.trim(); }
}
