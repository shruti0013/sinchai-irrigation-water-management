package com.gis.db;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Entitlement limits for a WUA, season and supply year.
 *
 *   entitlement  = the ACTIVE record in water_entitlement (inactive / previous records are never used)
 *   at request   : requested water must fit in  entitlement - (approved quantities + still-undecided requests)
 *   at approval  : approved water must fit in   entitlement - (approved quantities of the OTHER requests)
 *
 * Releases are NOT subtracted: approval and physical release are different stages, so the same water is never
 * counted twice. A rejected request counts as 0 MCM.
 */
public final class EntitlementRules {

    private EntitlementRules() { }

    /** The year a request is for: its supply year, or (old requests) the year it was submitted. */
    static final String YEAR_EXPR = "COALESCE(r.supply_year, EXTRACT(YEAR FROM r.submitted_at)::int)";

    /** Approved quantity per decided request (0 for a rejected one); undecided requests have no row here. */
    static final String APPROVED_PER_REQUEST =
            "(SELECT request_id, SUM(CASE WHEN decision <> 'REJECTED' THEN allocated_water_mcm ELSE 0 END) AS approved "
            + " FROM water_allocation GROUP BY request_id)";

    public static class Position {
        public BigDecimal entitlement;     // null = no active entitlement
        public BigDecimal used;            // approved (+ undecided, when asked for) on the other requests

        public BigDecimal remaining() {
            if (entitlement == null) { return BigDecimal.ZERO; }
            BigDecimal r = entitlement.subtract(used);
            return r.signum() < 0 ? BigDecimal.ZERO : r;
        }
    }

    /** Serialises requests / approvals of the same WUA, season and year so two of them cannot pass the check together. */
    public static void lock(Connection con, String wuaCode, String season, int year) throws SQLException {
        try (PreparedStatement ps = con.prepareStatement("SELECT pg_advisory_xact_lock(hashtext(?))")) {
            ps.setString(1, "ent|" + wuaCode + "|" + season.trim().toLowerCase() + "|" + year);
            ps.execute();
        }
    }

    /**
     * @param countUndecided true at request time (a pending request holds back its quantity), false at approval time
     * @param excludeRequestId request to leave out (0 = none)
     */
    public static Position position(Connection con, String wuaCode, String season, int year,
                                    boolean countUndecided, int excludeRequestId) throws SQLException {

        Position p = new Position();

        try (PreparedStatement ps = con.prepareStatement(
                "SELECT entitlement_mcm FROM water_entitlement "
                + "WHERE wua_code = ? AND LOWER(TRIM(season)) = LOWER(TRIM(?)) AND season_year = ? AND active")) {
            ps.setString(1, wuaCode);
            ps.setString(2, season);
            ps.setInt(3, year);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) { p.entitlement = rs.getBigDecimal(1); }
            }
        }

        String used = countUndecided
                ? "CASE WHEN ap.request_id IS NOT NULL THEN ap.approved ELSE r.water_demand_mcm END"
                : "COALESCE(ap.approved, 0)";

        String sql = "SELECT COALESCE(SUM(" + used + "), 0) FROM water_request r "
                + "LEFT JOIN " + APPROVED_PER_REQUEST + " ap ON ap.request_id = r.request_id "
                + "WHERE r.wua_code = ? AND LOWER(TRIM(r.season)) = LOWER(TRIM(?)) AND " + YEAR_EXPR + " = ? "
                + "AND r.request_id <> ?";

        try (PreparedStatement ps = con.prepareStatement(sql)) {
            ps.setString(1, wuaCode);
            ps.setString(2, season);
            ps.setInt(3, year);
            ps.setInt(4, excludeRequestId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                p.used = rs.getBigDecimal(1);
            }
        }
        return p;
    }

    private static String m(BigDecimal v) { return v.setScale(3, RoundingMode.HALF_UP).toPlainString(); }

    /** WUA submits a request. */
    public static void checkRequest(Connection con, String wuaCode, String season, int year, BigDecimal demand)
            throws SQLException, RequestRuleException {

        Position p = position(con, wuaCode, season, year, true, 0);

        if (p.entitlement == null) {
            throw new RequestRuleException("There is no active water entitlement for " + season + " " + year
                    + ". Water cannot be requested until WRD records one.");
        }
        if (demand.compareTo(p.remaining()) > 0) {
            throw new RequestRuleException("Requested " + m(demand) + " MCM is more than the remaining entitlement of "
                    + m(p.remaining()) + " MCM for " + season + " " + year + " (entitlement " + m(p.entitlement)
                    + " MCM, already requested or approved " + m(p.used) + " MCM).");
        }
    }

    /** WRD approves (or corrects) a quantity for one request. */
    public static void checkApproval(Connection con, String wuaCode, String season, int year,
                                     int requestId, BigDecimal approved) throws SQLException, RequestRuleException {

        if (approved.signum() <= 0) { return; }

        Position p = position(con, wuaCode, season, year, false, requestId);

        if (p.entitlement == null) {
            throw new RequestRuleException("There is no active water entitlement for " + season + " " + year
                    + ", so no quantity can be approved.");
        }
        if (approved.compareTo(p.remaining()) > 0) {
            throw new RequestRuleException("Approving " + m(approved) + " MCM is more than the remaining entitlement of "
                    + m(p.remaining()) + " MCM for " + season + " " + year + " (entitlement " + m(p.entitlement)
                    + " MCM, already approved on other requests " + m(p.used) + " MCM).");
        }
    }

    // ------------------------------------------------------------ read-only helpers for the pages

    /** For the WRD details page: how much entitlement is left for this request's WUA / season / year. */
    public static Position forRequest(String wuaCode, String season, int year, int requestId) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection()) {
            return position(con, wuaCode, season, year, false, requestId);
        }
    }

    /** One line of the WUA's entitlement balance: { season, year, entitlement, requested-or-approved, remaining }. */
    public static List<String[]> balances(String wuaCode) throws SQLException {
        List<String[]> rows = new ArrayList<>();
        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     "SELECT season, season_year FROM water_entitlement WHERE wua_code = ? AND active "
                     + "ORDER BY season_year DESC, season")) {
            ps.setString(1, wuaCode);
            List<String[]> keys = new ArrayList<>();
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) { keys.add(new String[] { rs.getString(1), String.valueOf(rs.getInt(2)) }); }
            }
            for (String[] k : keys) {
                Position p = position(con, wuaCode, k[0], Integer.parseInt(k[1]), true, 0);
                rows.add(new String[] { k[0], k[1], m(p.entitlement), m(p.used), m(p.remaining()) });
            }
        }
        return rows;
    }
}
