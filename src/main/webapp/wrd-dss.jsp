<%@ page contentType="text/html;charset=UTF-8" %>

<%
    String ctx = request.getContextPath();
    String username = (String) session.getAttribute("username");
    String navActive = "scenario";
    String role = (String) session.getAttribute("role");

    if (role == null || !"wrd".equalsIgnoreCase(role)) {
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return;
    }

    String selectedSeason =
        (String) request.getAttribute("selectedSeason");

    String selectedScenario =
        (String) request.getAttribute("selectedScenario");

    java.util.List<com.gis.model.DssResult> results =
        (java.util.List<com.gis.model.DssResult>)
        request.getAttribute("results");

    String error =
        (String) request.getAttribute("error");


    /* =========================
       SUMMARY VALUES
       ========================= */

    double availableWater = 0;
    double totalDemand = 0;
    double totalPreviousRelease = 0;
    double totalScenarioAllocation = 0;

    if (results != null && !results.isEmpty()) {

        availableWater =
            results.get(0).getAvailableWaterMcm();

        for (com.gis.model.DssResult r : results) {

            totalDemand +=
                r.getDemandMcm();

            totalPreviousRelease +=
                r.getPreviousReleaseMcm();

            totalScenarioAllocation +=
                r.getScenarioAllocationMcm();
        }
    }


    /* =========================
       SCENARIO COMPARISON DATA
       ========================= */

    java.util.List<com.gis.model.DssResult> normalResults =
        (java.util.List<com.gis.model.DssResult>)
        request.getAttribute("normalResults");

    java.util.List<com.gis.model.DssResult> reducedResults =
        (java.util.List<com.gis.model.DssResult>)
        request.getAttribute("reducedResults");

    java.util.List<com.gis.model.DssResult> droughtResults =
        (java.util.List<com.gis.model.DssResult>)
        request.getAttribute("droughtResults");
%>


<!DOCTYPE html>
<html lang="en">

<head>

    <meta charset="UTF-8">

    <meta name="viewport"
          content="width=device-width, initial-scale=1.0">

    <title>Water Allocation DSS | SinchAI</title>


    <style>

        body {
            font-family: Arial, sans-serif;
            margin: 0;
            padding: 30px;
            background: #111;
            color: #eee;
        }


        .container {
            max-width: 1400px;
            margin: auto;
        }


        h1 {
            margin-bottom: 8px;
        }


        h2 {
            margin-bottom: 20px;
        }


        .subtitle {
            color: #aaa;
            margin-bottom: 30px;
        }


        /* =========================
           CONTROLS
           ========================= */

        .controls {
            display: flex;
            gap: 20px;
            align-items: end;
            flex-wrap: wrap;

            padding: 20px;

            background: #1b1b1b;

            border: 1px solid #333;
            border-radius: 12px;
        }


        .field {
            display: flex;
            flex-direction: column;
            gap: 8px;
        }


        label {
            color: #aaa;
            font-size: 14px;
        }


        select {
            min-width: 180px;

            padding: 10px 12px;

            background: #111;
            color: #eee;

            border: 1px solid #444;

            border-radius: 8px;
        }


        button {
            padding: 11px 20px;

            border: none;
            border-radius: 8px;

            background: #2ecc71;
            color: #07140c;

            font-weight: bold;

            cursor: pointer;
        }


        button:hover {
            opacity: 0.9;
        }


        /* =========================
           ERROR
           ========================= */

        .error {
            margin-top: 20px;

            padding: 15px;

            background: #3a1717;

            border: 1px solid #7a3030;

            border-radius: 8px;

            color: #ffb3b3;
        }


        /* =========================
           RESULTS
           ========================= */

        .results {
            margin-top: 30px;

            overflow-x: auto;
        }


        table {
            width: 100%;

            border-collapse: collapse;

            background: #1b1b1b;
        }


        th,
        td {
            padding: 13px;

            border-bottom: 1px solid #333;

            text-align: left;
        }


        th {
            color: #aaa;

            font-size: 13px;

            white-space: nowrap;
        }


        td {
            color: #eee;
        }


        /* =========================
           SUMMARY CARDS
           ========================= */

        .summary-grid {
            display: grid;

            grid-template-columns:
                repeat(4, 1fr);

            gap: 18px;

            margin-top: 30px;
        }


        .summary-card {
            background: #1b1b1b;

            border: 1px solid #333;

            border-radius: 12px;

            padding: 20px;
        }


        .summary-label {
            color: #999;

            font-size: 14px;

            margin-bottom: 10px;
        }


        .summary-value {
            font-size: 26px;

            font-weight: 700;
        }


        .summary-unit {
            color: #888;

            font-size: 13px;

            margin-left: 4px;
        }


        /* =========================
           STATUS
           ========================= */

        .status {
            display: inline-block;

            padding: 5px 10px;

            border-radius: 20px;

            font-size: 12px;

            font-weight: 600;

            white-space: nowrap;
        }


        .status-none {
            background: #333;

            color: #aaa;
        }


        .status-full {
            background: #123d26;

            color: #6ee7a0;
        }


        .status-partial {
            background: #443516;

            color: #f4c76a;
        }


        .status-unmet {
            background: #421b1b;

            color: #ff8585;
        }


        /* =========================
           EMPTY MESSAGE
           ========================= */

        .empty {
            margin-top: 30px;

            color: #888;
        }


        /* =========================
           RESPONSIVE
           ========================= */

        @media (max-width: 900px) {

            .summary-grid {
                grid-template-columns:
                    repeat(2, 1fr);
            }
        }


        @media (max-width: 550px) {

            .summary-grid {
                grid-template-columns: 1fr;
            }
        }

    </style>

  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
</head>


<body class="portal-dss">
<%@ include file="/WEB-INF/partials/app-header.jspf" %>


<main class="container">


    <!-- =========================
         PAGE TITLE
         ========================= -->

    <h1>
        Water Allocation Decision Support
    </h1>


    <div class="subtitle">
        Scenario-based irrigation water analysis
    </div>


    <!-- =========================
         CONTROLS
         ========================= -->

    <form method="get"
          action="<%= request.getContextPath() %>/wrd/dss">


        <div class="controls">


            <!-- SEASON -->

            <div class="field">

                <label for="season">
                    Season
                </label>


                <select id="season"
                        name="season"
                        required>


                    <option value="">
                        Select Season
                    </option>


                    <option value="Kharif"
                        <%= "Kharif".equals(selectedSeason)
                            ? "selected" : "" %>>

                        Kharif

                    </option>


                    <option value="Rabi"
                        <%= "Rabi".equals(selectedSeason)
                            ? "selected" : "" %>>

                        Rabi

                    </option>


                    <option value="Summer"
                        <%= "Summer".equals(selectedSeason)
                            ? "selected" : "" %>>

                        Summer

                    </option>


                </select>

            </div>


            <!-- SCENARIO -->

            <div class="field">

                <label for="scenario">
                    Water Availability Scenario
                </label>


                <select id="scenario"
                        name="scenario"
                        required>


                    <option value="">
                        Select Scenario
                    </option>


                    <option value="Normal"
                        <%= "Normal".equals(selectedScenario)
                            ? "selected" : "" %>>

                        Normal

                    </option>


                    <option value="Reduced"
                        <%= "Reduced".equals(selectedScenario)
                            ? "selected" : "" %>>

                        Reduced

                    </option>


                    <option value="Drought"
                        <%= "Drought".equals(selectedScenario)
                            ? "selected" : "" %>>

                        Drought

                    </option>


                </select>

            </div>


            <!-- RUN ANALYSIS -->

            <button type="submit"
                    name="mode"
                    value="analysis">

                Run Analysis

            </button>


            <!-- COMPARE -->

            <button type="submit"
                    name="mode"
                    value="compare">

                Compare Scenarios

            </button>


        </div>

    </form>


    <!-- =========================
         ERROR
         ========================= -->

    <% if (error != null) { %>

        <div class="error">

            <%= error %>

        </div>

    <% } %>


    <!-- ================================================= -->
    <!-- SINGLE SCENARIO ANALYSIS -->
    <!-- ================================================= -->

    <% if (results != null && !results.isEmpty()) { %>


        <!-- SUMMARY CARDS -->

        <div class="summary-grid">


            <!-- AVAILABLE WATER -->

            <div class="summary-card">

                <div class="summary-label">
                    Available Water
                </div>


                <div class="summary-value">

                    <%= String.format(
                        "%.3f",
                        availableWater
                    ) %>

                    <span class="summary-unit">
                        MCM
                    </span>

                </div>

            </div>


            <!-- TOTAL DEMAND -->

            <div class="summary-card">

                <div class="summary-label">
                    Total Demand
                </div>


                <div class="summary-value">

                    <%= String.format(
                        "%.3f",
                        totalDemand
                    ) %>

                    <span class="summary-unit">
                        MCM
                    </span>

                </div>

            </div>


            <!-- PREVIOUS RELEASE -->

            <div class="summary-card">

                <div class="summary-label">
                    Previous Release
                </div>


                <div class="summary-value">

                    <%= String.format(
                        "%.3f",
                        totalPreviousRelease
                    ) %>

                    <span class="summary-unit">
                        MCM
                    </span>

                </div>

            </div>


            <!-- SCENARIO ALLOCATION -->

            <div class="summary-card">

                <div class="summary-label">
                    Scenario Allocation
                </div>


                <div class="summary-value">

                    <%= String.format(
                        "%.3f",
                        totalScenarioAllocation
                    ) %>

                    <span class="summary-unit">
                        MCM
                    </span>

                </div>

            </div>


        </div>


        <!-- =========================
             WUA-WISE RESULTS
             ========================= -->

        <div class="results">


            <h2>
                WUA-wise Analysis Results
            </h2>


            <table data-portal-records>


                <thead>

                    <tr>

                        <th>
                            WUA Code
                        </th>

                        <th>
                            WUA Name
                        </th>

                        <th>
                            Season
                        </th>

                        <th>
                            Entitlement (MCM)
                        </th>

                        <th>
                            Demand (MCM)
                        </th>

                        <th>
                            Previous Release (MCM)
                        </th>

                        <th>
                            Remaining Requirement (MCM)
                        </th>

                        <th>
                            Scenario Allocation (MCM)
                        </th>

                        <th>
                            Status
                        </th>

                    </tr>

                </thead>


                <tbody>


                <% for (
                    com.gis.model.DssResult r : results
                ) { %>


                    <%
                        String status;
                        String statusClass;

                        double demand =
                            r.getDemandMcm();

                        double remaining =
                            r.getRemainingRequirementMcm();

                        double allocation =
                            r.getScenarioAllocationMcm();


                        if (demand <= 0) {

                            status =
                                "NO DEMAND";

                            statusClass =
                                "status-none";

                        } else if (remaining <= 0) {

                            status =
                                "FULLY SATISFIED";

                            statusClass =
                                "status-full";

                        } else if (allocation >= remaining) {

                            status =
                                "FULLY SUPPORTED";

                            statusClass =
                                "status-full";

                        } else if (allocation > 0) {

                            status =
                                "PARTIALLY SUPPORTED";

                            statusClass =
                                "status-partial";

                        } else {

                            status =
                                "UNMET REQUIREMENT";

                            statusClass =
                                "status-unmet";
                        }
                    %>


                    <tr>


                        <td>
                            <%= r.getWuaCode() %>
                        </td>


                        <td>
                            <%= r.getWuaName() %>
                        </td>


                        <td>
                            <%= r.getSeason() %>
                        </td>


                        <td>

                            <%= String.format(
                                "%.3f",
                                r.getEntitlementMcm()
                            ) %>

                        </td>


                        <td>

                            <%= String.format(
                                "%.3f",
                                r.getDemandMcm()
                            ) %>

                        </td>


                        <td>

                            <%= String.format(
                                "%.3f",
                                r.getPreviousReleaseMcm()
                            ) %>

                        </td>


                        <td>

                            <%= String.format(
                                "%.3f",
                                r.getRemainingRequirementMcm()
                            ) %>

                        </td>


                        <td>

                            <%= String.format(
                                "%.3f",
                                r.getScenarioAllocationMcm()
                            ) %>

                        </td>


                        <td>

                            <span class="status <%= statusClass %>">

                                <%= status %>

                            </span>

                        </td>


                    </tr>


                <% } %>


                </tbody>


            </table>


        </div>


    <% } %>


    <!-- ================================================= -->
    <!-- SCENARIO COMPARISON -->
    <!-- ================================================= -->


    <%
        if (normalResults != null &&
            reducedResults != null &&
            droughtResults != null) {
    %>


        <div class="results">


            <h2>
                Scenario Comparison
            </h2>


            <table data-portal-records>


                <thead>

                    <tr>

                        <th>
                            WUA Code
                        </th>

                        <th>
                            WUA Name
                        </th>

                        <th>
                            Normal (MCM)
                        </th>

                        <th>
                            Reduced (MCM)
                        </th>

                        <th>
                            Drought (MCM)
                        </th>

                    </tr>

                </thead>


                <tbody>


                <%
                    for (
                        int i = 0;
                        i < normalResults.size();
                        i++
                    ) {

                        com.gis.model.DssResult normal =
                            normalResults.get(i);

                        com.gis.model.DssResult reduced =
                            reducedResults.get(i);

                        com.gis.model.DssResult drought =
                            droughtResults.get(i);
                %>


                    <tr>


                        <td>
                            <%= normal.getWuaCode() %>
                        </td>


                        <td>
                            <%= normal.getWuaName() %>
                        </td>


                        <td>

                            <%= String.format(
                                "%.3f",
                                normal.getScenarioAllocationMcm()
                            ) %>

                        </td>


                        <td>

                            <%= String.format(
                                "%.3f",
                                reduced.getScenarioAllocationMcm()
                            ) %>

                        </td>


                        <td>

                            <%= String.format(
                                "%.3f",
                                drought.getScenarioAllocationMcm()
                            ) %>

                        </td>


                    </tr>


                <%
                    }
                %>


                </tbody>


            </table>


        </div>


    <%
        }
    %>


    <!-- ================================================= -->
    <!-- EMPTY STATE -->
    <!-- ================================================= -->


    <%
        if (results == null &&
            normalResults == null &&
            reducedResults == null &&
            droughtResults == null) {
    %>


        <div class="empty">

            Select a season and water availability
            scenario to run the analysis.

        </div>


    <%
        }
    %>


</main>
<script src="<%= ctx %>/js/theme.js"></script>


</body>

</html>