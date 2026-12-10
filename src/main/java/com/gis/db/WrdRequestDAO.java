package com.gis.db;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class WrdRequestDAO {

    public static List<WrdRequest> getAllRequests()
            throws SQLException {

        String sql = """
                SELECT
                    r.request_id,
                    r.request_code,
                    r.wua_code,
                    w.wua_name,
                    w.project_name,
                    w.village,
                    w.taluka,
                    r.season,
                    r.area_requested_ha,
                    r.water_demand_mcm,
                    r.crop,
                    r.supply_period,
                    r.supply_year,
                    r.supply_month,
                    r.remarks,
                    r.submitted_at,
                    r.status, ap.approved
                FROM water_request r
                JOIN wua w
                    ON r.wua_code = w.wua_code
                LEFT JOIN %s ap ON ap.request_id = r.request_id
                ORDER BY r.submitted_at DESC
                """.formatted(EntitlementRules.APPROVED_PER_REQUEST);

        List<WrdRequest> requests = new ArrayList<>();

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {

                WrdRequest row = new WrdRequest(
                        result.getInt("request_id"),
                        result.getString("request_code"),
                        result.getString("wua_code"),
                        result.getString("wua_name"),
                        result.getString("project_name"),
                        result.getString("village"),
                        result.getString("taluka"),
                        result.getString("season"),
                        result.getBigDecimal("area_requested_ha"),
                        result.getBigDecimal("water_demand_mcm"),
                        result.getString("crop"),
                        result.getString("supply_period"),
                        WaterRequestDAO.intOrNull(result, "supply_year"),
                        WaterRequestDAO.intOrNull(result, "supply_month"),
                        result.getString("remarks"),
                        result.getTimestamp("submitted_at"),
                        result.getString("status")
                );
                row.approved = result.getBigDecimal("approved");
                requests.add(row);
            }
        }

        return requests;
    }


    public static class WrdRequest {

        private final int requestId;
        private final String requestCode;
        private final String wuaCode;
        private final String wuaName;
        private final String projectName;
        private final String village;
        private final String taluka;
        private final String season;
        private final BigDecimal areaRequested;
        private final BigDecimal waterDemand;
        private final String crop;
        private final String supplyPeriod;
        private final Integer supplyYear;
        private final Integer supplyMonth;
        private final String remarks;
        private final Timestamp submittedAt;
        private final String status;
        private BigDecimal approved;

        public BigDecimal getApproved() { return approved; }


        public WrdRequest(
                int requestId,
                String requestCode,
                String wuaCode,
                String wuaName,
                String projectName,
                String village,
                String taluka,
                String season,
                BigDecimal areaRequested,
                BigDecimal waterDemand,
                String crop,
                String supplyPeriod,
                Integer supplyYear,
                Integer supplyMonth,
                String remarks,
                Timestamp submittedAt,
                String status) {

            this.requestId = requestId;
            this.requestCode = requestCode;
            this.wuaCode = wuaCode;
            this.wuaName = wuaName;
            this.projectName = projectName;
            this.village = village;
            this.taluka = taluka;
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

        public String getWuaCode() {
            return wuaCode;
        }

        public String getWuaName() {
            return wuaName;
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

        public String getSeason() {
            return season;
        }

        public BigDecimal getAreaRequested() {
            return areaRequested;
        }

        public BigDecimal getWaterDemand() {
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

        public Timestamp getSubmittedAt() {
            return submittedAt;
        }

        public String getStatus() {
            return status;
        }
    }
        // Get one request by request ID
    public static WrdRequest getRequestById(int requestId)
            throws SQLException {

        String sql = """
                SELECT
                    r.request_id,
                    r.request_code,
                    r.wua_code,
                    w.wua_name,
                    w.project_name,
                    w.village,
                    w.taluka,
                    r.season,
                    r.area_requested_ha,
                    r.water_demand_mcm,
                    r.crop,
                    r.supply_period,
                    r.supply_year,
                    r.supply_month,
                    r.remarks,
                    r.submitted_at,
                    r.status
                FROM water_request r
                JOIN wua w
                    ON r.wua_code = w.wua_code
                WHERE r.request_id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, requestId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {

                    return new WrdRequest(
                            result.getInt("request_id"),
                            result.getString("request_code"),
                            result.getString("wua_code"),
                            result.getString("wua_name"),
                            result.getString("project_name"),
                            result.getString("village"),
                            result.getString("taluka"),
                            result.getString("season"),
                            result.getBigDecimal("area_requested_ha"),
                            result.getBigDecimal("water_demand_mcm"),
                            result.getString("crop"),
                            result.getString("supply_period"),
                            WaterRequestDAO.intOrNull(result, "supply_year"),
                            WaterRequestDAO.intOrNull(result, "supply_month"),
                            result.getString("remarks"),
                            result.getTimestamp("submitted_at"),
                            result.getString("status")
                    );
                }
            }
        }

        return null;
    }


    // Calculate total amount already allocated
    public static BigDecimal getTotalAllocated(int requestId)
            throws SQLException {

        String sql = """
                SELECT COALESCE(SUM(allocated_water_mcm), 0)
                FROM water_allocation
                WHERE request_id = ?
                """;

        try (Connection connection =
                     DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setInt(1, requestId);

            try (ResultSet result = statement.executeQuery()) {

                if (result.next()) {
                    return result.getBigDecimal(1);
                }
            }
        }

        return BigDecimal.ZERO;
    }
}