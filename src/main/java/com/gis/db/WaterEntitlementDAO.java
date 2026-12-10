package com.gis.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import com.gis.model.WaterEntitlement;

public class WaterEntitlementDAO {

    private static final String SELECT_BASE =
        "SELECT e.entitlement_id, e.wua_code, " +
        "w.wua_name, e.season, e.season_year, " +
        "e.entitlement_mcm, e.unit, e.remarks, e.active " +
        "FROM water_entitlement e " +
        "JOIN wua w ON e.wua_code = w.wua_code ";

    // Turns a unique-violation (SQLState 23505) into a clear exception.
    private static SQLException translate(SQLException e) {
        return "23505".equals(e.getSQLState())
                ? new DuplicateEntitlementException(e)
                : e;
    }

    private static WaterEntitlement map(ResultSet rs) throws SQLException {
        WaterEntitlement e = new WaterEntitlement();
        e.setEntitlementId(rs.getInt("entitlement_id"));
        e.setWuaCode(rs.getString("wua_code"));
        e.setWuaName(rs.getString("wua_name"));
        e.setSeason(rs.getString("season"));
        e.setSeasonYear(rs.getInt("season_year"));
        e.setEntitlementMcm(rs.getDouble("entitlement_mcm"));
        e.setUnit(rs.getString("unit"));
        e.setRemarks(rs.getString("remarks"));
        e.setActive(rs.getBoolean("active"));
        return e;
    }

    // All WUAs for the "Add entitlement" dropdown: {wua_code, wua_name}
    public static List<String[]> getWuaOptions() throws SQLException {

        List<String[]> list = new ArrayList<>();

        String sql = "SELECT wua_code, wua_name FROM wua ORDER BY wua_name, wua_code";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(new String[] { rs.getString("wua_code"), rs.getString("wua_name") });
            }
        }

        return list;
    }

    // Get all entitlement records
    public static List<WaterEntitlement> getAllEntitlements() throws SQLException {

        List<WaterEntitlement> list = new ArrayList<>();

        String sql = SELECT_BASE.replace("e.active ", "e.active, COALESCE(u.approved, 0) AS approved ")
                + "LEFT JOIN (SELECT r.wua_code, LOWER(TRIM(r.season)) AS season, "
                + EntitlementRules.YEAR_EXPR + " AS season_year, SUM(ap.approved) AS approved "
                + "FROM water_request r JOIN " + EntitlementRules.APPROVED_PER_REQUEST
                + " ap ON ap.request_id = r.request_id GROUP BY 1, 2, 3) u "
                + "ON u.wua_code = e.wua_code AND u.season = LOWER(TRIM(e.season)) "
                + "AND u.season_year = e.season_year ORDER BY e.season_year DESC, e.wua_code";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                WaterEntitlement record = map(rs);
                record.setApprovedMcm(rs.getBigDecimal("approved"));
                list.add(record);
            }
        }

        return list;
    }

    // Add a new entitlement
    public static void addEntitlement(WaterEntitlement entitlement)
            throws SQLException {

        String sql =
            "INSERT INTO water_entitlement " +
            "(wua_code, season, season_year, entitlement_mcm, " +
            "unit, remarks, active) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, entitlement.getWuaCode());
            ps.setString(2, entitlement.getSeason());
            ps.setInt(3, entitlement.getSeasonYear());
            ps.setDouble(4, entitlement.getEntitlementMcm());
            ps.setString(5, entitlement.getUnit());
            ps.setString(6, entitlement.getRemarks());
            ps.setBoolean(7, entitlement.isActive());

            ps.executeUpdate();

        } catch (SQLException e) {
            throw translate(e);
        }
    }

    // Get one entitlement by ID
    public static WaterEntitlement getById(int id) throws SQLException {

        String sql = SELECT_BASE + "WHERE e.entitlement_id = ?";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, id);

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return map(rs);
                }
            }
        }

        return null;
    }

    // Update an existing entitlement
    //
    // Protects water that WRD has already approved: an entitlement cannot be lowered below the approved quantity,
    // and a record that approved requests depend on cannot be moved to another WUA / season / year or switched off.
    public static void updateEntitlement(WaterEntitlement entitlement)
            throws SQLException, RequestRuleException {

        String sql =
            "UPDATE water_entitlement SET " +
            "wua_code = ?, " +
            "season = ?, " +
            "season_year = ?, " +
            "entitlement_mcm = ?, " +
            "unit = ?, " +
            "remarks = ?, " +
            "active = ? " +
            "WHERE entitlement_id = ?";

        try (Connection con = DatabaseConnection.getConnection()) {

            con.setAutoCommit(false);

            try {
                WaterEntitlement old = null;
                try (PreparedStatement ps = con.prepareStatement(SELECT_BASE + "WHERE e.entitlement_id = ?")) {
                    ps.setInt(1, entitlement.getEntitlementId());
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) { old = map(rs); }
                    }
                }
                if (old == null) {
                    throw new RequestRuleException("This entitlement no longer exists. Go back to the list and reload it.");
                }

                // same lock the request / approval code uses, so nothing is approved while this is checked
                EntitlementRules.lock(con, old.getWuaCode(), old.getSeason(), old.getSeasonYear());

                if (old.isActive()) {
                    EntitlementRules.Position p = EntitlementRules.position(
                            con, old.getWuaCode(), old.getSeason(), old.getSeasonYear(), false, 0);
                    java.math.BigDecimal approved = p.used == null ? java.math.BigDecimal.ZERO : p.used;
                    boolean same = old.getWuaCode().equals(entitlement.getWuaCode())
                            && old.getSeason().trim().equalsIgnoreCase(entitlement.getSeason().trim())
                            && old.getSeasonYear() == entitlement.getSeasonYear();

                    if (approved.signum() > 0 && (!same || !entitlement.isActive())) {
                        throw new RequestRuleException("WRD has already approved " + approved.setScale(3,
                                java.math.RoundingMode.HALF_UP).toPlainString() + " MCM against this entitlement, so it cannot be "
                                + "moved to another WUA, season or year or marked as previous. Add a new entitlement instead.");
                    }
                    if (same && entitlement.isActive()
                            && java.math.BigDecimal.valueOf(entitlement.getEntitlementMcm()).compareTo(approved) < 0) {
                        throw new RequestRuleException("The entitlement cannot be lower than the " + approved.setScale(3,
                                java.math.RoundingMode.HALF_UP).toPlainString() + " MCM that WRD has already approved.");
                    }
                }

                try (PreparedStatement ps = con.prepareStatement(sql)) {

                    ps.setString(1, entitlement.getWuaCode());
                    ps.setString(2, entitlement.getSeason());
                    ps.setInt(3, entitlement.getSeasonYear());
                    ps.setDouble(4, entitlement.getEntitlementMcm());
                    ps.setString(5, entitlement.getUnit());
                    ps.setString(6, entitlement.getRemarks());
                    ps.setBoolean(7, entitlement.isActive());
                    ps.setInt(8, entitlement.getEntitlementId());

                    ps.executeUpdate();
                }

                con.commit();

            } catch (SQLException e) {
                con.rollback();
                throw translate(e);
            } catch (RequestRuleException | RuntimeException e) {
                con.rollback();
                throw e;
            }
        }
    }

    // Get entitlement records for one WUA
    public static List<WaterEntitlement> getByWuaCode(String wuaCode)
            throws SQLException {

        List<WaterEntitlement> list = new ArrayList<>();

        String sql = SELECT_BASE +
            "WHERE e.wua_code = ? " +
            "ORDER BY e.season_year DESC, e.season";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, wuaCode);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(map(rs));
                }
            }
        }

        return list;
    }
}