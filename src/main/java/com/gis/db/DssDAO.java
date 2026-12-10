package com.gis.db;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import com.gis.model.DssResult;

public class DssDAO {

    public static List<DssResult> getAnalysisResults(
            String season,
            String scenarioName) throws Exception {

        List<DssResult> results = new ArrayList<>();

        String sql = """
            WITH demand_data AS (

                SELECT
                    wua_code,
                    season,
                    SUM(water_demand_mcm) AS demand_mcm

                FROM water_request

                GROUP BY
                    wua_code,
                    season
            ),

            allocation_data AS (
                SELECT
                    e.wua_code,
                    rc.season,
                    SUM(e.actual_mcm) AS previous_release_mcm
                FROM release_entry e
                JOIN release_cycle rc
                    ON rc.cycle_id = e.cycle_id
                WHERE rc.status = 'CLOSED'
                GROUP BY
                    e.wua_code,
                    rc.season
            ),

            wua_requirements AS (

                SELECT
                    w.wua_code,
                    w.wua_name,
                    e.season,
                    e.entitlement_mcm,

                    COALESCE(d.demand_mcm, 0)
                        AS demand_mcm,

                    COALESCE(ad.previous_release_mcm, 0)
                        AS previous_release_mcm

                FROM wua w

                JOIN wua_entitlement e
                    ON w.wua_code = e.wua_code

                LEFT JOIN demand_data d
                    ON d.wua_code = w.wua_code
                    AND d.season = e.season

                LEFT JOIN allocation_data ad
                    ON ad.wua_code = w.wua_code
                    AND ad.season = e.season

                WHERE e.season = ?
            ),

            eligible AS (

                SELECT
                    *,
                    GREATEST(
                        demand_mcm - previous_release_mcm,
                        0
                    ) AS remaining_requirement_mcm

                FROM wua_requirements
            ),

            eligible_with_cap AS (

                SELECT
                    *,
                    LEAST(
                        remaining_requirement_mcm,
                        entitlement_mcm
                    ) AS eligible_requirement_mcm

                FROM eligible
            ),

            totals AS (

                SELECT
                    *,
                    SUM(eligible_requirement_mcm)
                        OVER () AS total_eligible_requirement_mcm

                FROM eligible_with_cap
            )

            SELECT
                t.wua_code,
                t.wua_name,
                t.season,
                t.entitlement_mcm,
                t.demand_mcm,
                t.previous_release_mcm,
                t.remaining_requirement_mcm,
                t.eligible_requirement_mcm,
                s.available_water_mcm,
                ROUND(
                    CASE
                        WHEN t.total_eligible_requirement_mcm = 0
                            THEN 0

                        ELSE LEAST(
                            t.eligible_requirement_mcm,
                            s.available_water_mcm
                            * t.eligible_requirement_mcm
                            / t.total_eligible_requirement_mcm
                        )
                    END,
                    3
                ) AS scenario_allocation_mcm

            FROM totals t

            JOIN water_scenario s
                ON s.season = t.season
                AND s.scenario_name = ?

            ORDER BY t.wua_code
            """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, season);
            statement.setString(2, scenarioName);

            try (ResultSet rs = statement.executeQuery()) {

                while (rs.next()) {

                    DssResult result = new DssResult();

                    result.setWuaCode(
                        rs.getString("wua_code")
                    );

                    result.setWuaName(
                        rs.getString("wua_name")
                    );

                    result.setSeason(
                        rs.getString("season")
                    );

                    result.setEntitlementMcm(
                        rs.getDouble("entitlement_mcm")
                    );

                    result.setDemandMcm(
                        rs.getDouble("demand_mcm")
                    );

                    result.setPreviousReleaseMcm(
                        rs.getDouble("previous_release_mcm")
                    );

                    result.setRemainingRequirementMcm(
                        rs.getDouble("remaining_requirement_mcm")
                    );

                    result.setEligibleRequirementMcm(
                        rs.getDouble("eligible_requirement_mcm")
                    );

                    result.setAvailableWaterMcm(
                        rs.getDouble("available_water_mcm")
                    );

                    result.setScenarioAllocationMcm(
                        rs.getDouble("scenario_allocation_mcm")
                    );

                    results.add(result);
                }
            }
        }

        return results;
    }
}