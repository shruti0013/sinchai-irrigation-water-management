<%@ page contentType="text/html;charset=UTF-8" %>
<%@ page import="com.gis.db.WaterRequestDAO.WaterRequest" %>
<%@ page import="com.gis.db.WaterRequestDAO.Allocation" %>
<%@ page import="java.util.List" %>
<%@ page import="java.sql.Timestamp" %>
<%@ page import="java.time.format.DateTimeFormatter" %>

<%!
    private String formatDate(Timestamp timestamp) {
        if (timestamp == null) {
            return "-";
        }

        DateTimeFormatter formatter =
                DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

        return timestamp.toLocalDateTime().format(formatter);
    }

    private String displayStatus(String status) {
        if (status == null) return "-";

        switch (status.toUpperCase()) {
            case "PENDING":
                return "Pending";
            case "PARTIALLY_ALLOCATED":
                return "Partly approved";
            case "FULLY_ALLOCATED":
                return "Approved";
            case "REJECTED":
                return "Rejected";
            default:
                return status;
        }
    }
%>

<%
    response.setHeader("Cache-Control", "no-store");

    String ctx = request.getContextPath();

    String username =
            (String) session.getAttribute("username");

    String role =
            (String) session.getAttribute("role");

    if (username == null) {
        response.sendRedirect(ctx + "/login.jsp?expired=1");
        return;
    }

    if (role == null || !"wua".equalsIgnoreCase(role)) {
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return;
    }

    WaterRequest waterRequest =
            (WaterRequest) request.getAttribute("waterRequest");

    java.math.BigDecimal totalAllocated =
            (java.math.BigDecimal) request.getAttribute("totalAllocated");

    java.math.BigDecimal remaining =
            (java.math.BigDecimal) request.getAttribute("remaining");

    List<Allocation> allocations =
            (List<Allocation>) request.getAttribute("allocations");

    String status = waterRequest.getStatus();
%>

<!DOCTYPE html>
<html lang="en" data-theme="dark">

<head>

    <meta charset="UTF-8">

    <meta name="viewport"
          content="width=device-width, initial-scale=1">

    <title>
        <%= waterRequest.getRequestCode() %> | SinchAI
    </title>

    <%@ include file="/WEB-INF/partials/head-theme.jspf" %>

    <link rel="stylesheet"
          href="<%= ctx %>/css/base.css">

    <style>

        .details-page {
            max-width: 1180px;
            margin: 0 auto;
            padding: 55px 28px 80px;
        }

        .details-top {
            margin-bottom: 32px;
        }

       .back-link {
            display: block;
            width: fit-content;
            margin-bottom: 28px;
            color: var(--muted);
            text-decoration: none;
            transition: color .2s ease;
        }

        .back-link:hover {
            color: var(--text);
        }

        .eyebrow {
            display: inline-flex;
            align-items: center;
            gap: 10px;
            color: var(--accent);
            font-size: 13px;
            font-weight: 700;
            letter-spacing: 3px;
            text-transform: uppercase;
        }

        .eyebrow::before {
            content: "";
            width: 9px;
            height: 9px;
            border-radius: 50%;
            background: var(--accent);
            display: inline-block;
        }

        .details-top h1 {
            margin: 12px 0 10px;
            font-size: clamp(36px, 5vw, 58px);
            line-height: 1;
        }

        .details-top p {
            color: var(--muted);
            font-size: 17px;
            line-height: 1.6;
            max-width: 760px;
        }

        .card {
            background: var(--surface);
            border: 1px solid var(--border);
            border-radius: 22px;
            padding: 32px;
            margin-bottom: 28px;
        }

        .card-label {
            display: inline-flex;
            align-items: center;
            gap: 10px;
            color: var(--accent);
            font-size: 13px;
            font-weight: 700;
            letter-spacing: 3px;
            text-transform: uppercase;
        }

        .card-label::before {
            content: "";
            width: 9px;
            height: 9px;
            border-radius: 50%;
            background: var(--accent);
        }

        .card h2 {
            margin: 10px 0 28px;
            font-size: 30px;
        }

        .info-grid {
            display: grid;
            grid-template-columns: repeat(2, minmax(0, 1fr));
            gap: 18px;
        }

        .info-box {
            background: var(--surface-2);
            border-radius: 14px;
            padding: 18px;
        }

        .info-label {
            display: block;
            margin-bottom: 8px;
            color: var(--muted);
            font-size: 12px;
            letter-spacing: 1.5px;
            text-transform: uppercase;
        }

        .info-value {
            font-size: 16px;
            font-weight: 700;
            word-break: break-word;
        }

        .status-badge {
            display: inline-flex;
            align-items: center;
            padding: 7px 12px;
            border-radius: 999px;
            background: rgba(185, 231, 105, 0.12);
            color: var(--accent);
            font-size: 12px;
            font-weight: 800;
            letter-spacing: .5px;
        }

        .allocation-grid {
            display: grid;
            grid-template-columns: repeat(3, minmax(0, 1fr));
            gap: 20px;
        }

        .allocation-box {
            background: var(--surface-2);
            border-radius: 16px;
            padding: 24px;
        }

        .allocation-box .label {
            display: block;
            color: var(--muted);
            font-size: 12px;
            letter-spacing: 1.5px;
            text-transform: uppercase;
            margin-bottom: 12px;
        }

        .allocation-box .value {
            font-size: 27px;
            font-weight: 800;
        }

        .allocation-box.remaining .value {
            color: var(--muted);
        }

        .history-wrapper {
            overflow-x: auto;
        }

        .history-table {
            width: 100%;
            border-collapse: collapse;
        }

        .history-table th,
        .history-table td {
            padding: 16px 14px;
            border-bottom: 1px solid var(--border);
            text-align: left;
            white-space: nowrap;
        }

        .history-table th {
            color: var(--muted);
            font-size: 12px;
            letter-spacing: 1px;
            text-transform: uppercase;
        }

        .history-table td {
            font-size: 14px;
        }

        .empty-history {
            color: var(--muted);
            margin: 0;
        }

        @media (max-width: 760px) {

            .details-page {
                padding: 35px 18px 60px;
            }

            .card {
                padding: 22px;
            }

            .info-grid,
            .allocation-grid {
                grid-template-columns: 1fr;
            }

        }

    </style>

  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
</head>

<body>

<header class="site-header">

    <%@ include file="/WEB-INF/partials/brand.jspf" %>

    <div class="header-actions">

        <nav class="site-nav">

            <a class="nav-link"
               href="<%= ctx %>/dashboard.jsp">
                Workspace
            </a>

            <a class="nav-link"
               href="<%= ctx %>/map.jsp">
                Map
            </a>

            <a class="nav-link active"
               href="<%= ctx %>/wua/requests">
                Water Requests
            </a>

            <a class="nav-link"
            href="<%= ctx %>/wua/entitlements">
                Water Entitlement
            </a>
            <a class="nav-link" href="<%= ctx %>/wua/releases">
                Water Release
            </a>
        </nav>

        <%@ include file="/WEB-INF/partials/theme-toggle.jspf" %>

        <div class="user-chip">

            <small>
                Signed in &middot; WUA
            </small>

            <strong>
                <%= username %>
            </strong>

        </div>

        <a class="btn btn-ghost btn-sm"
           href="<%= ctx %>/logout">
            Logout
        </a>

    </div>

</header>


<main class="details-page">

    <section class="details-top">

        <a class="back-link"
        href="<%= ctx %>/wua/requests">
            &larr; Back to My Requests
        </a>

        <div class="eyebrow">
            Water Request
        </div>

        <h1>
            <%= waterRequest.getRequestCode() %> Details.
        </h1>

        <p>
            View your water requirement and the quantity approved by WRD.
        </p>

    </section>


    <!-- REQUEST INFORMATION -->

    <section class="card">

        <div class="card-label">
            WUA Submission
        </div>

        <h2>
            Request Information
        </h2>

        <div class="info-grid">

            <div class="info-box">
                <span class="info-label">Request</span>
                <span class="info-value">
                    <%= waterRequest.getRequestCode() %>
                </span>
            </div>

            <div class="info-box">
                <span class="info-label">Season</span>
                <span class="info-value">
                    <%= waterRequest.getSeason() %>
                </span>
            </div>

            <div class="info-box">
                <span class="info-label">Area Requested</span>
                <span class="info-value">
                    <%= waterRequest.getAreaRequested() %> ha
                </span>
            </div>

            <div class="info-box">
                <span class="info-label">Water Demand</span>
                <span class="info-value">
                    <%= waterRequest.getWaterDemand() %> MCM
                </span>
            </div>

            <div class="info-box">
                <span class="info-label">Crop / Category</span>
                <span class="info-value">
                    <%= waterRequest.getCrop() %>
                </span>
            </div>

            <div class="info-box">
                <span class="info-label">Supply Period</span>
                <span class="info-value">
                    <%= waterRequest.getSupplyLabel() %>
                </span>
            </div>

            <div class="info-box">
                <span class="info-label">Submitted</span>
                <span class="info-value">
                    <%= formatDate(waterRequest.getSubmittedAt()) %>
                </span>
            </div>

            <div class="info-box">
                <span class="info-label">Status</span>

                <span class="status-badge">
                    <%= displayStatus(status) %>
                </span>

            </div>

            <div class="info-box"
                 style="grid-column: 1 / -1;">

                <span class="info-label">
                    Remarks
                </span>

                <span class="info-value">

                    <%= waterRequest.getRemarks() == null
                            || waterRequest.getRemarks().isBlank()
                            ? "-"
                            : waterRequest.getRemarks() %>

                </span>

            </div>

        </div>

    </section>


    <!-- ALLOCATION SUMMARY -->

    <section class="card">

        <div class="card-label">
            Approval Status
        </div>

        <h2>
            Water Approval
        </h2>

        <div class="allocation-grid">

            <div class="allocation-box">

                <span class="label">
                    Requested
                </span>

                <span class="value">
                    <%= waterRequest.getWaterDemand() %> MCM
                </span>

            </div>

            <div class="allocation-box">

                <span class="label">
                    Approved quantity
                </span>

                <span class="value">
                    <%= totalAllocated %> MCM
                </span>

            </div>

            <div class="allocation-box remaining">

                <span class="label">
                    Not approved
                </span>

                <span class="value">
                    <%= remaining %> MCM
                </span>

            </div>

        </div>

    </section>


    <!-- ALLOCATION HISTORY -->

    <section class="card">

        <div class="card-label">
            Decision record
        </div>

        <h2>
            WRD decision
        </h2>

        <% if (allocations == null || allocations.isEmpty()) { %>

            <p class="empty-history">
                WRD has not made a decision yet.
            </p>

        <% } else { %>

            <div class="history-wrapper">

                <table data-portal-records class="history-table">

                    <thead>

                        <tr>
                            <th>Date</th>
                            <th>Approved (MCM)</th>
                            <th>Decision</th>
                            <th>Remarks</th>
                            <th>WRD User</th>
                        </tr>

                    </thead>

                    <tbody>

                    <% for (Allocation allocation : allocations) { %>

                        <tr>

                            <td>
                                <%= formatDate(allocation.getAllocatedAt()) %>
                            </td>

                            <td>
                                <%= allocation.getAllocatedWater() %>
                            </td>

                            <td>
                                <%= displayStatus(allocation.getDecision()) %>
                            </td>

                            <td>
                                <%= allocation.getRemarks() == null
                                        || allocation.getRemarks().isBlank()
                                        ? "-"
                                        : allocation.getRemarks() %>
                            </td>

                            <td>
                                <%= allocation.getWrdUser() %>
                            </td>

                        </tr>

                    <% } %>

                    </tbody>

                </table>

            </div>

        <% } %>

    </section>

</main>


<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/main.js"></script>

</body>
</html>