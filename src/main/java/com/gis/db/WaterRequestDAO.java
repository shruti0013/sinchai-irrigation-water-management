package com.gis.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class WaterRequestDAO {

    static Integer intOrNull(ResultSet rs, String column) throws SQLException {
        int v = rs.getInt(column);
        return rs.wasNull() ? null : v;
    }

    // Get WUA master information
    public static WuaInfo getWuaInfo(String wuaCode) throws SQLException {

        String sql = """
                SELECT wua_code, wua_name, project_id, project_name,
                       village, taluka, area_ha
                FROM wua
                WHERE wua_code = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, wuaCode);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    return new WuaInfo(
                            result.getString("wua_code"),
                            result.getString("wua_name"),
                            result.getString("project_id"),
                            result.getString("project_name"),
                            result.getString("village"),
                            result.getString("taluka"),
                            result.getBigDecimal("area_ha")
                    );
                }
            }
        }

        return null;
    }


    // Create a new water-demand request.
    // The request is checked against the WUA's active entitlement for the season and supply year
    // (cumulatively: earlier approved / still pending requests of the same season and year count too).
    public static int createRequest(
            String wuaCode,
            String season,
            double areaRequested,
            double waterDemand,
            String crop,
            int supplyYear,
            String remarks) throws SQLException, RequestRuleException {

        boolean seasonOk = false;
        for (String ok : SupplyPeriod.SEASONS) {
            if (ok.equalsIgnoreCase(season == null ? "" : season.trim())) { season = ok; seasonOk = true; }
        }
        if (!seasonOk) {
            throw new RequestRuleException("Choose Kharif, Rabi or Summer as the season.");
        }

        java.time.LocalDate today = java.time.LocalDate.now(SeasonSchedule.INDIA);
        if (supplyYear < 2000 || supplyYear > today.getYear()) {
            throw new RequestRuleException("Choose a season start year from 2000 through " + today.getYear()
                    + ". Future years are not allowed.");
        }
        java.time.LocalDate start = SeasonSchedule.start(season, supplyYear);
        int supplyMonth = start.getMonthValue();

        String sql = """
                INSERT INTO water_request
                (wua_code, season, area_requested_ha,
                 water_demand_mcm, crop, supply_period,
                 supply_year, supply_month, remarks)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                RETURNING request_id
                """;

        try (Connection connection = DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {
                EntitlementRules.lock(connection, wuaCode, season, supplyYear);
                EntitlementRules.checkRequest(connection, wuaCode, season, supplyYear,
                        java.math.BigDecimal.valueOf(waterDemand));

                int id = -1;

                try (PreparedStatement statement = connection.prepareStatement(sql)) {

                    statement.setString(1, wuaCode);
                    statement.setString(2, season);
                    statement.setDouble(3, areaRequested);
                    statement.setDouble(4, waterDemand);
                    statement.setString(5, crop);
                    statement.setString(6, SupplyPeriod.label(supplyMonth, supplyYear, null));
                    statement.setInt(7, supplyYear);
                    statement.setInt(8, supplyMonth);
                    statement.setString(9, remarks);

                    try (ResultSet result = statement.executeQuery()) {
                        if (result.next()) { id = result.getInt("request_id"); }
                    }
                }

                connection.commit();
                return id;

            } catch (SQLException | RequestRuleException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }


    // Get all requests belonging to one WUA
    public static List<WaterRequest> getRequestsForWua(String wuaCode)
            throws SQLException {

        String sql = """
                SELECT
                    request_id,
                    request_code,
                    season,
                    area_requested_ha,
                    water_demand_mcm,
                    crop,
                    supply_period,
                    supply_year,
                    supply_month,
                    remarks,
                    submitted_at,
                    status
                FROM water_request
                WHERE wua_code = ?
                ORDER BY submitted_at DESC
                """;

        List<WaterRequest> requests = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, wuaCode);

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    requests.add(new WaterRequest(
                            result.getInt("request_id"),
                            result.getString("request_code"),
                            result.getString("season"),
                            result.getBigDecimal("area_requested_ha"),
                            result.getBigDecimal("water_demand_mcm"),
                            result.getString("crop"),
                            result.getString("supply_period"),
                            intOrNull(result, "supply_year"),
                            intOrNull(result, "supply_month"),
                            result.getString("remarks"),
                            result.getTimestamp("submitted_at"),
                            result.getString("status")
                    ));
                }
            }
        }

        return requests;
    }


    // Small data class for WUA information
    public static class WuaInfo {

        private final String wuaCode;
        private final String wuaName;
        private final String projectId;
        private final String projectName;
        private final String village;
        private final String taluka;
        private final java.math.BigDecimal areaHa;

        public WuaInfo(
                String wuaCode,
                String wuaName,
                String projectId,
                String projectName,
                String village,
                String taluka,
                java.math.BigDecimal areaHa) {

            this.wuaCode = wuaCode;
            this.wuaName = wuaName;
            this.projectId = projectId;
            this.projectName = projectName;
            this.village = village;
            this.taluka = taluka;
            this.areaHa = areaHa;
        }

        public String getWuaCode() {
            return wuaCode;
        }

        public String getWuaName() {
            return wuaName;
        }

        public String getProjectId() {
            return projectId;
        }

        public String getProjectName() {
            return projectName;
        }

        public String getVillage() {
            return village;
        }

        public String getTaluka() {
            return taluka;
        }

        public java.math.BigDecimal getAreaHa() {
            return areaHa;
        }
    }


    // Data class for a water request
    public static class WaterRequest {

        private final int requestId;
        private final String requestCode;
        private final String season;
        private final java.math.BigDecimal areaRequested;
        private final java.math.BigDecimal waterDemand;
        private final String crop;
        private final String supplyPeriod;
        private final Integer supplyYear;
        private final Integer supplyMonth;
        private final String remarks;
        private final java.sql.Timestamp submittedAt;
        private final String status;

        public WaterRequest(
                int requestId,
                String requestCode,
                String season,
                java.math.BigDecimal areaRequested,
                java.math.BigDecimal waterDemand,
                String crop,
                String supplyPeriod,
                Integer supplyYear,
                Integer supplyMonth,
                String remarks,
                java.sql.Timestamp submittedAt,
                String status) {

            this.requestId = requestId;
            this.requestCode = requestCode;
            this.season = season;
            this.areaRequested = areaRequested;
            this.waterDemand = waterDemand;
            this.crop = crop;
            this.supplyPeriod = supplyPeriod;
            this.supplyYear = supplyYear;
            this.supplyMonth = supplyMonth;
            this.remarks = remarks;
            this.submittedAt = submittedAt;
            this.status = status;
        }

        public int getRequestId() {
            return requestId;
        }

        public String getRequestCode() {
            return requestCode;
        }

        public String getSeason() {
            return season;
        }

        public java.math.BigDecimal getAreaRequested() {
            return areaRequested;
        }

        public java.math.BigDecimal getWaterDemand() {
            return waterDemand;
        }

        public String getCrop() {
            return crop;
        }

        public String getSupplyPeriod() {
            return supplyPeriod;
        }

        public Integer getSupplyYear() {
            return supplyYear;
        }

        public Integer getSupplyMonth() {
            return supplyMonth;
        }

        /** "December 2027" - the period the water is requested for (not the submission date). */
        public String getSupplyLabel() {
            return SupplyPeriod.label(supplyMonth, supplyYear, supplyPeriod);
        }

        public String getRemarks() {
            return remarks;
        }

        public java.sql.Timestamp getSubmittedAt() {
            return submittedAt;
        }

        public String getStatus() {
            return status;
        }
    }

    // Get ONE request belonging to the logged-in WUA
    // The wuaCode check is important for security.
    public static WaterRequest getRequestForWua(
            int requestId,
            String wuaCode) throws SQLException {

        String sql = """
                SELECT
                    request_id,
                    request_code,
                    season,
                    area_requested_ha,
                    water_demand_mcm,
                    crop,
                    supply_period,
                    supply_year,
                    supply_month,
                    remarks,
                    submitted_at,
                    status
                FROM water_request
                WHERE request_id = ?
                  AND wua_code = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, requestId);
            statement.setString(2, wuaCode);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    return new WaterRequest(
                            result.getInt("request_id"),
                            result.getString("request_code"),
                            result.getString("season"),
                            result.getBigDecimal("area_requested_ha"),
                            result.getBigDecimal("water_demand_mcm"),
                            result.getString("crop"),
                            result.getString("supply_period"),
                            intOrNull(result, "supply_year"),
                            intOrNull(result, "supply_month"),
                            result.getString("remarks"),
                            result.getTimestamp("submitted_at"),
                            result.getString("status")
                    );
                }
            }
        }

        return null;
    }


    // Calculate total water allocated so far
    public static java.math.BigDecimal getTotalAllocated(
            int requestId) throws SQLException {

        String sql = """
                SELECT COALESCE(SUM(allocated_water_mcm), 0)
                FROM water_allocation
                WHERE request_id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, requestId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    return result.getBigDecimal(1);
                }
            }
        }

        return java.math.BigDecimal.ZERO;
    }

    /** Total WRD-approved demand across a WUA's requests, excluding rejected allocations. */
    public static java.math.BigDecimal approvedForWua(String wuaCode) throws SQLException {
        String sql = "SELECT COALESCE(SUM(a.allocated_water_mcm), 0) "
                + "FROM water_request r JOIN water_allocation a ON a.request_id = r.request_id "
                + "WHERE r.wua_code = ? AND a.decision <> 'REJECTED'";
        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, wuaCode);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getBigDecimal(1) : java.math.BigDecimal.ZERO;
            }
        }
    }


    // Allocation history
    public static List<Allocation> getAllocationHistory(
            int requestId) throws SQLException {

        String sql = """
                SELECT
                    allocation_id,
                    allocated_water_mcm,
                    decision,
                    remarks,
                    allocated_at,
                    wrd_user
                FROM water_allocation
                WHERE request_id = ?
                ORDER BY allocated_at DESC
                """;

        List<Allocation> allocations = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, requestId);

            try (ResultSet result = statement.executeQuery()) {

                while (result.next()) {

                    allocations.add(new Allocation(
                            result.getInt("allocation_id"),
                            result.getBigDecimal("allocated_water_mcm"),
                            result.getString("decision"),
                            result.getString("remarks"),
                            result.getTimestamp("allocated_at"),
                            result.getString("wrd_user")
                    ));
                }
            }
        }

        return allocations;
    }


    // Data class for an allocation record
    public static class Allocation {

        private final int allocationId;
        private final java.math.BigDecimal allocatedWater;
        private final String decision;
        private final String remarks;
        private final java.sql.Timestamp allocatedAt;
        private final String wrdUser;

        public Allocation(
                int allocationId,
                java.math.BigDecimal allocatedWater,
                String decision,
                String remarks,
                java.sql.Timestamp allocatedAt,
                String wrdUser) {

            this.allocationId = allocationId;
            this.allocatedWater = allocatedWater;
            this.decision = decision;
            this.remarks = remarks;
            this.allocatedAt = allocatedAt;
            this.wrdUser = wrdUser;
        }

        public int getAllocationId() {
            return allocationId;
        }

        public java.math.BigDecimal getAllocatedWater() {
            return allocatedWater;
        }

        public String getDecision() {
            return decision;
        }

        public String getRemarks() {
            return remarks;
        }

        public java.sql.Timestamp getAllocatedAt() {
            return allocatedAt;
        }

        public String getWrdUser() {
            return wrdUser;
        }
    }
    // ============================================================
    // Controlled correction of a WRD decision
    // The original decision stays final; a correction needs a reason
    // and is recorded in allocation_correction.
    // ============================================================

    public static class Correction {
        private final String previousDecision;
        private final java.math.BigDecimal previousApproved;
        private final String newDecision;
        private final java.math.BigDecimal newApproved;
        private final String reason;
        private final String correctedBy;
        private final java.sql.Timestamp correctedAt;

        public Correction(String previousDecision, java.math.BigDecimal previousApproved, String newDecision,
                          java.math.BigDecimal newApproved, String reason, String correctedBy,
                          java.sql.Timestamp correctedAt) {
            this.previousDecision = previousDecision;
            this.previousApproved = previousApproved;
            this.newDecision = newDecision;
            this.newApproved = newApproved;
            this.reason = reason;
            this.correctedBy = correctedBy;
            this.correctedAt = correctedAt;
        }

        public String getPreviousDecision() { return previousDecision; }
        public java.math.BigDecimal getPreviousApproved() { return previousApproved; }
        public String getNewDecision() { return newDecision; }
        public java.math.BigDecimal getNewApproved() { return newApproved; }
        public String getReason() { return reason; }
        public String getCorrectedBy() { return correctedBy; }
        public java.sql.Timestamp getCorrectedAt() { return correctedAt; }
    }

    public static List<Correction> getCorrections(int requestId) throws SQLException {

        String sql = """
                SELECT previous_decision, previous_approved_mcm, new_decision, new_approved_mcm,
                       reason, corrected_by, corrected_at
                FROM allocation_correction
                WHERE request_id = ?
                ORDER BY corrected_at DESC, correction_id DESC
                """;

        List<Correction> list = new ArrayList<>();

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setInt(1, requestId);

            try (ResultSet rs = statement.executeQuery()) {
                while (rs.next()) {
                    list.add(new Correction(
                            rs.getString(1), rs.getBigDecimal(2), rs.getString(3), rs.getBigDecimal(4),
                            rs.getString(5), rs.getString(6), rs.getTimestamp(7)));
                }
            }
        }
        return list;
    }

    /**
     * @param newDecision REJECTED, PARTIALLY_ALLOCATED or FULLY_ALLOCATED
     * @param newApproved ignored for REJECTED (0) and FULLY_ALLOCATED (the requested quantity)
     */
    public static void correctDecision(int requestId, String newDecision, double newApproved,
                                       String reason, String wrdUser) throws SQLException, RequestRuleException {

        if (reason == null || reason.isBlank()) {
            throw new RequestRuleException("Enter the reason for the correction.");
        }
        reason = reason.trim();
        newDecision = newDecision == null ? "" : newDecision.trim().toUpperCase();

        try (Connection connection = DatabaseConnection.getConnection()) {

            connection.setAutoCommit(false);

            try {

                // ---- the request (locked) --------------------------------------------------------
                double demand;
                String wua, season;
                int year;

                try (PreparedStatement ps = connection.prepareStatement("""
                        SELECT water_demand_mcm, wua_code, season,
                               COALESCE(supply_year, EXTRACT(YEAR FROM submitted_at)::int)
                        FROM water_request WHERE request_id = ? FOR UPDATE
                        """)) {
                    ps.setInt(1, requestId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) { throw new RequestRuleException("Water request not found."); }
                        demand = rs.getDouble(1);
                        wua = rs.getString(2);
                        season = rs.getString(3);
                        year = rs.getInt(4);
                    }
                }

                // ---- the recorded decision ---------------------------------------------------------
                int allocationId;
                String oldDecision;
                java.math.BigDecimal oldApproved;

                try (PreparedStatement ps = connection.prepareStatement("""
                        SELECT allocation_id, decision, allocated_water_mcm FROM water_allocation
                        WHERE request_id = ? ORDER BY allocated_at DESC, allocation_id DESC LIMIT 1
                        """)) {
                    ps.setInt(1, requestId);
                    try (ResultSet rs = ps.executeQuery()) {
                        if (!rs.next()) { throw new RequestRuleException("No decision has been recorded for this request yet."); }
                        allocationId = rs.getInt(1);
                        oldDecision = rs.getString(2);
                        oldApproved = rs.getBigDecimal(3);
                    }
                }

                // ---- the new decision -----------------------------------------------------------------
                java.math.BigDecimal approved;

                if ("REJECTED".equals(newDecision)) {
                    approved = java.math.BigDecimal.ZERO;
                } else if ("FULLY_ALLOCATED".equals(newDecision)) {
                    approved = java.math.BigDecimal.valueOf(demand);
                } else if ("PARTIALLY_ALLOCATED".equals(newDecision)) {
                    approved = java.math.BigDecimal.valueOf(newApproved);
                    if (approved.signum() <= 0 || approved.compareTo(java.math.BigDecimal.valueOf(demand)) >= 0) {
                        throw new RequestRuleException("A partial approval must be more than 0 and less than the requested "
                                + java.math.BigDecimal.valueOf(demand).setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() + " MCM.");
                    }
                } else {
                    throw new RequestRuleException("Choose the corrected decision.");
                }
                approved = approved.setScale(3, java.math.RoundingMode.HALF_UP);

                if (newDecision.equals(oldDecision) && approved.compareTo(oldApproved) == 0) {
                    throw new RequestRuleException("Nothing has changed. Change the decision or the approved quantity.");
                }

                // ---- entitlement -------------------------------------------------------------------
                EntitlementRules.lock(connection, wua, season, year);
                EntitlementRules.checkApproval(connection, wua, season, year, requestId, approved);

                // ---- water already scheduled or released must stay covered ----------------------------
                EntitlementRules.Position others = EntitlementRules.position(connection, wua, season, year, false, requestId);
                java.math.BigDecimal totalAfter = others.used.add(approved);

                try (PreparedStatement ps = connection.prepareStatement("""
                        SELECT COALESCE(SUM(CASE
                                 WHEN c.status = 'CLOSED' THEN COALESCE(e.actual_mcm, 0)
                                 WHEN c.status IN ('SCHEDULE_GENERATED', 'CONFIRMED') THEN GREATEST(COALESCE(e.actual_mcm, 0), e.final_mcm)
                                 ELSE 0 END), 0)
                        FROM release_entry e JOIN release_cycle c ON c.cycle_id = e.cycle_id
                        WHERE e.wua_code = ? AND LOWER(c.season) = LOWER(?) AND c.season_year = ?
                        """)) {
                    ps.setString(1, wua);
                    ps.setString(2, season);
                    ps.setInt(3, year);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        java.math.BigDecimal committed = rs.getBigDecimal(1);
                        if (totalAfter.compareTo(committed) < 0) {
                            throw new RequestRuleException("This correction would leave "
                                    + totalAfter.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString()
                                    + " MCM approved for " + season + " " + year + ", but "
                                    + committed.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString()
                                    + " MCM is already scheduled or released in release cycles.");
                        }
                    }
                }

                // ---- apply + record -----------------------------------------------------------------------
                try (PreparedStatement ps = connection.prepareStatement(
                        "UPDATE water_allocation SET allocated_water_mcm = ?, decision = ? WHERE allocation_id = ?")) {
                    ps.setBigDecimal(1, approved);
                    ps.setString(2, newDecision);
                    ps.setInt(3, allocationId);
                    ps.executeUpdate();
                }

                String status = "REJECTED".equals(newDecision) ? "REJECTED"
                        : (approved.compareTo(java.math.BigDecimal.valueOf(demand)) >= 0 ? "FULLY_ALLOCATED" : "PARTIALLY_ALLOCATED");

                try (PreparedStatement ps = connection.prepareStatement(
                        "UPDATE water_request SET status = ? WHERE request_id = ?")) {
                    ps.setString(1, status);
                    ps.setInt(2, requestId);
                    ps.executeUpdate();
                }

                try (PreparedStatement ps = connection.prepareStatement("""
                        INSERT INTO allocation_correction
                        (request_id, previous_decision, previous_approved_mcm, new_decision, new_approved_mcm, reason, corrected_by)
                        VALUES (?, ?, ?, ?, ?, ?, ?)
                        """)) {
                    ps.setInt(1, requestId);
                    ps.setString(2, oldDecision);
                    ps.setBigDecimal(3, oldApproved);
                    ps.setString(4, newDecision);
                    ps.setBigDecimal(5, approved);
                    ps.setString(6, reason);
                    ps.setString(7, wrdUser);
                    ps.executeUpdate();
                }

                connection.commit();

            } catch (SQLException | RequestRuleException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }


    public static void allocateWater(
        int requestId,
        double allocatedWater,
        String decision,
        String remarks,
        String wrdUser) throws SQLException, RequestRuleException {

    String lockSql = """
            SELECT water_demand_mcm, wua_code, season,
                   COALESCE(supply_year, EXTRACT(YEAR FROM submitted_at)::int) AS season_year
            FROM water_request
            WHERE request_id = ?
            FOR UPDATE
            """;

    /*
     * Only actual allocations count here.
     * REJECTED records always contribute 0 MCM.
     */
    String totalSql = """
            SELECT COALESCE(SUM(allocated_water_mcm), 0)
            FROM water_allocation
            WHERE request_id = ?
              AND decision <> 'REJECTED'
            """;

    String insertSql = """
            INSERT INTO water_allocation
            (request_id, allocated_water_mcm, decision, remarks, wrd_user)
            VALUES (?, ?, ?, ?, ?)
            """;

    String updateSql = """
            UPDATE water_request
            SET status = ?
            WHERE request_id = ?
            """;


    try (Connection connection = DatabaseConnection.getConnection()) {

        connection.setAutoCommit(false);

        try {

            // ================================================
            // 1. Get the request and lock it
            // ================================================

            double demand;
            String reqWua;
            String reqSeason;
            int reqYear;

            try (PreparedStatement statement =
                         connection.prepareStatement(lockSql)) {

                statement.setInt(1, requestId);

                try (ResultSet result = statement.executeQuery()) {

                    if (!result.next()) {
                        throw new RequestRuleException(
                                "Water request not found.");
                    }

                    demand = result.getDouble("water_demand_mcm");
                    reqWua = result.getString("wua_code");
                    reqSeason = result.getString("season");
                    reqYear = result.getInt("season_year");
                }
            }


            // ================================================
            // 2. Get ACTUAL amount already allocated
            // ================================================

            double alreadyAllocated;

            try (PreparedStatement statement =
                         connection.prepareStatement(totalSql)) {

                statement.setInt(1, requestId);

                try (ResultSet result = statement.executeQuery()) {

                    result.next();

                    alreadyAllocated = result.getDouble(1);
                }
            }


            // ================================================
            // 3. Calculate remaining demand
            // ================================================

            // ---- ONE final decision per request: partial releases are handled in the Release Cycle module ----
            try (PreparedStatement st = connection.prepareStatement(
                    "SELECT COUNT(*) FROM water_allocation WHERE request_id = ?")) {
                st.setInt(1, requestId);
                try (ResultSet rs2 = st.executeQuery()) {
                    rs2.next();
                    if (rs2.getInt(1) > 0) {
                        throw new RequestRuleException(
                                "A decision has already been recorded for this request. It is final.");
                    }
                }
            }

            double remaining = demand - alreadyAllocated;


            // ================================================
            // 4. Validate decision
            // ================================================

            if (decision == null || decision.isBlank()) {

                throw new RequestRuleException(
                        "Decision is required.");
            }

            decision = decision.trim().toUpperCase();


            // ================================================
            // 5. REJECTED
            // ================================================
            /*
             * Rejection NEVER allocates water.
             *
             * Even if the user enters 5 MCM,
             * it will be stored as 0 MCM.
             */

            if ("REJECTED".equals(decision)) {

                allocatedWater = 0.0;

            }


            // ================================================
            // 6. PARTIALLY ALLOCATED
            // ================================================
            /*
             * Example:
             *
             * Demand = 4 MCM
             * Remaining = 4 MCM
             * WRD can provide only 2 MCM
             *
             * Decision = PARTIALLY_ALLOCATED
             * Allocation = 2 MCM
             *
             * Result:
             * Allocated = 2 MCM
             * Remaining = 2 MCM
             */

            else if ("PARTIALLY_ALLOCATED".equals(decision)) {

                if (allocatedWater <= 0) {

                    throw new RequestRuleException(
                            "A partial approval must be greater than 0 MCM.");
                }

                if (allocatedWater >= remaining) {

                    throw new RequestRuleException(
                            "A partial approval must be less than "
                            + "the requested quantity. "
                            + "Use Approve full quantity to approve "
                            + "the whole request.");
                }

            }


            // ================================================
            // 7. FULLY ALLOCATED
            // ================================================
            /*
             * Fully Allocate means:
             *
             * allocated amount == remaining amount
             *
             * Example:
             *
             * Remaining = 2 MCM
             * Allocation = 2 MCM
             *
             * Valid.
             *
             * But:
             *
             * Remaining = 2 MCM
             * Allocation = 1 MCM
             *
             * Invalid as FULLY_ALLOCATED.
             */

            else if ("FULLY_ALLOCATED".equals(decision)) {

                if (remaining <= 0) {

                    throw new RequestRuleException(
                            "This request is already fully allocated.");
                }

                if (allocatedWater != remaining) {

                    throw new RequestRuleException(
                            "Approving the full quantity means approving the "
                            + "entire request. Requested = "
                            + remaining + " MCM.");
                }

            }


            // ================================================
            // 8. Invalid decision
            // ================================================

            else {

                throw new RequestRuleException(
                        "Invalid allocation decision.");
            }


            // ================================================
            // 8b. Entitlement: the approved quantity must fit in the
            //     WUA's remaining entitlement for this season and
            //     supply year. Releases are NOT subtracted again.
            // ================================================

            if (!"REJECTED".equals(decision)) {

                EntitlementRules.lock(connection, reqWua, reqSeason, reqYear);

                EntitlementRules.checkApproval(
                        connection, reqWua, reqSeason, reqYear,
                        requestId,
                        java.math.BigDecimal.valueOf(allocatedWater));
            }


            // ================================================
            // 9. Save allocation history
            // ================================================

            try (PreparedStatement statement =
                         connection.prepareStatement(insertSql)) {

                statement.setInt(1, requestId);

                /*
                 * For REJECTED this is automatically 0.0.
                 */
                statement.setDouble(2, allocatedWater);

                statement.setString(3, decision);

                statement.setString(4, remarks);

                statement.setString(5, wrdUser);

                statement.executeUpdate();
            }


            // ================================================
            // 10. Calculate new actual allocation
            // ================================================

            double newTotal =
                    alreadyAllocated + allocatedWater;


            // ================================================
            // 11. Determine new request status
            // ================================================

            String newStatus;


            if ("REJECTED".equals(decision)) {

                /*
                 * Rejection does not remove any water
                 * that was already allocated earlier.
                 */

                if (alreadyAllocated == 0) {

                    newStatus = "REJECTED";

                } else if (newTotal >= demand) {

                    newStatus = "FULLY_ALLOCATED";

                } else {

                    newStatus = "PARTIALLY_ALLOCATED";
                }

            }


            else if (newTotal >= demand) {

                newStatus = "FULLY_ALLOCATED";

            }


            else if (newTotal > 0) {

                newStatus = "PARTIALLY_ALLOCATED";

            }


            else {

                newStatus = "PENDING";
            }


            // ================================================
            // 12. Update water request status
            // ================================================

            try (PreparedStatement statement =
                         connection.prepareStatement(updateSql)) {

                statement.setString(1, newStatus);

                statement.setInt(2, requestId);

                statement.executeUpdate();
            }


            // ================================================
            // 13. Commit
            // ================================================

            connection.commit();


        } catch (Exception e) {

            connection.rollback();

            throw e;
        }
    }
}
}
