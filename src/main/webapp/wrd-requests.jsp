<%@ page contentType="text/html;charset=UTF-8" %>

<%@ page import="com.gis.db.WrdRequestDAO.WrdRequest" %>
<%@ page import="java.util.List" %>

<%
    response.setHeader("Cache-Control", "no-store");

    String role = (String) session.getAttribute("role");

    if (role == null || !"wrd".equalsIgnoreCase(role)) {
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return;
    }

    String ctx = request.getContextPath();

    String username = (String) session.getAttribute("username");

    List<WrdRequest> requests =
            (List<WrdRequest>) request.getAttribute("requests");
%>

<%!
    private String escapeWrd(String value) {
        return value == null ? "" : value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace(String.valueOf((char) 34), "&quot;").replace("'", "&#39;");
    }
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">

<head>

    <meta charset="UTF-8">

    <meta name="viewport"
          content="width=device-width, initial-scale=1.0">

    <title>Water Requests | SinchAI</title>

    <%@ include file="/WEB-INF/partials/head-theme.jspf" %>

    <link rel="stylesheet"
          href="<%= ctx %>/css/base.css">

    <style>

        html,
        body {
            min-height: 100%;
            overflow-y: auto;
        }

        .water-page {
            max-width: 1250px;
            margin: 0 auto;
            padding: 40px 24px 60px;
        }

        .page-header {
            margin-bottom: 30px;
        }

        .page-header h1 {
            margin: 8px 0 10px;
            font-size: 36px;
        }

        .page-header p {
            color: var(--muted);
            max-width: 700px;
        }

        .water-card {
            border: 1px solid var(--line);
            border-radius: 16px;
            padding: 28px;
            margin-bottom: 24px;
            background: var(--surface);
        }

        .water-card h2 {
            margin-top: 8px;
            margin-bottom: 8px;
        }

        .table-hint {
            margin: 0 0 22px;
            color: var(--muted);
            font-size: 14px;
        }

        .table-wrapper {
            overflow-x: auto;
        }

        .requests-table {
            width: 100%;
            border-collapse: collapse;
            min-width: 1050px;
        }

        .requests-table th,
        .requests-table td {
            padding: 14px 16px;
            border-bottom: 1px solid var(--line);
            text-align: left;
            white-space: nowrap;
        }

        .requests-table th {
            color: var(--muted);
            font-size: 12px;
            text-transform: uppercase;
            letter-spacing: 0.05em;
        }

        .requests-table tbody tr {
            transition: background 0.18s ease;
        }

        .requests-table tbody tr:hover {
            background: var(--surface-2);
        }

        .request-link {
            color: var(--outline);
            font-weight: 700;
            text-decoration: none;
            cursor: pointer;
            display: inline-block;
            transition: all 0.2s ease;
        }

        .request-link:hover {
            color: #d5ff8a;
            transform: translateY(-1px);
            text-shadow: 0 0 10px rgba(185, 231, 105, 0.45);
            text-decoration: underline;
            text-underline-offset: 4px;
        }

        .request-link:focus-visible {
            outline: 2px solid var(--outline);
            outline-offset: 4px;
            border-radius: 3px;
        }

        .status {
            display: inline-block;
            padding: 5px 9px;
            border-radius: 999px;
            font-size: 11px;
            font-weight: 700;
            letter-spacing: 0.04em;
        }

        .status-pending {
            background: rgba(220, 170, 60, 0.14);
            color: #e7c76b;
        }

        .status-partial {
            background: rgba(80, 150, 210, 0.14);
            color: #8bc4ed;
        }

        .status-full {
            background: rgba(120, 180, 70, 0.14);
            color: var(--outline);
        }

        .status-rejected {
            background: rgba(190, 60, 60, 0.14);
            color: #ff9d9d;
        }

        @media (max-width: 700px) {

            .water-page {
                padding: 25px 16px 40px;
            }

            .water-card {
                padding: 20px;
            }

            .page-header h1 {
                font-size: 28px;
            }
        }

        .decision-help {
            margin-top: 8px;
            color: var(--muted);
            font-size: 14px;
            line-height: 1.5;
        }

    </style>

  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/wrd-workspace.css?v=decision-layout-2">
  <script defer src="<%= ctx %>/js/wrd-workspace.js?v=icons-small-20261201"></script>
</head>

<body data-wrd-view="requests">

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
               href="<%= ctx %>/wrd/requests">
                Water Requests
            </a>

            <a class="nav-link"
                href="<%= ctx %>/wrd/entitlements">
                    Water Entitlement
                </a>
            <a class="nav-link" href="<%= ctx %>/wrd/dam">
                Dam Data
            </a>
            <a class="nav-link" href="<%= ctx %>/wrd/releases">
                Release Cycles
            </a>
        </nav>

        <%@ include file="/WEB-INF/partials/theme-toggle.jspf" %>

        <div class="user-chip">

            <small>
                Signed in &middot; WRD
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


<main class="water-page">

    <header class="wrd-title"><h1>Water Requests</h1><div data-wrd-export=".requests-table"></div></header>
    <div class="wrd-request-filters" hidden></div>
    <div class="wrd-split">
    <section class="water-card">
        <% if (requests == null || requests.isEmpty()) { %>

            <p>
                No water requests have been submitted yet.
            </p>

        <% } else { %>

            <div class="table-wrapper">

                <table data-portal-records class="requests-table">

                    <thead>

                        <tr>
                            <th>Request</th>
                            <th>WUA</th>
                            
                            <th>Season</th>
                            <th>Supply period</th>
                            <th>Area (ha)</th>
                            <th>Asked (MCM)</th><th>Approved (MCM)</th>
                            <th>Crop</th>
                            <th>Status</th>
                            <th>Submitted</th>
                        </tr>

                    </thead>

                    <tbody>

                    <% for (WrdRequest r : requests) { %>

                        <tr class="row-link" tabindex="0"
                            data-href="<%= ctx %>/wrd/request-details?id=<%= r.getRequestId() %>">

                            <td>

                                <a class="request-code" href="<%= ctx %>/wrd/request-details?id=<%= r.getRequestId() %>"><%= escapeWrd(r.getRequestCode()) %></a>

                            </td>

                            <td>
                                <strong title="<%= escapeWrd(r.getWuaName()) %>"><%= escapeWrd(r.getWuaName().replaceFirst("(?i)[ ]+Water User Association$", "")) %></strong>
                                <small class="wrd-row-note">Code <%= escapeWrd(r.getWuaCode()) %></small>
                            </td>

                            <td>
                                <%= escapeWrd(r.getSeason()) %>
                            </td>

                            <td>
                                <%= escapeWrd(r.getSupplyLabel()) %>
                            </td>

                            <td>
                                <%= r.getAreaRequested() %>
                            </td>

                            <td>
                                <strong><%= r.getWaterDemand() %></strong>
                            </td>
                            <td data-approved-cell><%= r.getApproved() == null || "REJECTED".equals(r.getStatus()) ? "&mdash;" : r.getApproved().setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td>

                            <td>
                                <%= escapeWrd(r.getCrop()) %>
                            </td>

                            <td>

                                <%
                                    String status = r.getStatus();

                                    String statusClass =
                                            "status-pending";

                                    if ("PARTIALLY_ALLOCATED"
                                            .equals(status)) {

                                        statusClass =
                                                "status-partial";

                                    } else if ("FULLY_ALLOCATED"
                                            .equals(status)) {

                                        statusClass =
                                                "status-full";

                                    } else if ("REJECTED"
                                            .equals(status)) {

                                        statusClass =
                                                "status-rejected";
                                    }
                                %>

                                <span class="status <%= statusClass %>">
                                    <%= "FULLY_ALLOCATED".equals(status) ? "Approved" : ("PARTIALLY_ALLOCATED".equals(status) ? "Partly approved" : ("REJECTED".equals(status) ? "Rejected" : "Pending")) %>
                                </span>

                            </td>

                            <td>
                                <% if (r.getSubmittedAt() != null) {
                                   java.time.LocalDateTime submitted = r.getSubmittedAt().toLocalDateTime(); %>
                                   <%= submitted.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM uuuu", java.util.Locale.ENGLISH)) %>
                                   <small class="wrd-row-note"><%= submitted.toLocalTime().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm")) %></small>
                                <% } %>
                            </td>

                        </tr>

                    <% } %>

                    </tbody>

                </table>

            </div>

        <% } %>

    </section>

    <aside class="wrd-drawer" hidden>
      <header><div><strong>Water request</strong> <span data-drawer-status></span></div><button type="button" data-close-request aria-label="Close water request">&times;</button></header>
      <iframe title="Water request details"></iframe>
    </aside>
    </div>
</main>

<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/main.js"></script>


</body>
</html>