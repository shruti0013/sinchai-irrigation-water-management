<%@ page contentType="text/html;charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="java.time.format.DateTimeFormatter" %>
<%@ page import="com.gis.db.WaterRequestDAO.WuaInfo" %>
<%@ page import="com.gis.db.WaterRequestDAO.WaterRequest" %>
<%@ page import="java.util.List" %>

<%

    DateTimeFormatter dateFormatter =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    response.setHeader("Cache-Control", "no-store");

    String role = (String) session.getAttribute("role");

    if (role == null || !"wua".equalsIgnoreCase(role)) {
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return;
    }

    String ctx = request.getContextPath();

    WuaInfo wuaInfo =
            (WuaInfo) request.getAttribute("wuaInfo");
    String requestAreaHa = wuaInfo == null || wuaInfo.getAreaHa() == null ? "" : wuaInfo.getAreaHa().toPlainString();

    List<WaterRequest> requests =
            (List<WaterRequest>) request.getAttribute("requests");

    String flashOk = (String) request.getAttribute("flashOk");
    String flashErr = (String) request.getAttribute("flashErr");

    @SuppressWarnings("unchecked")
    List<String[]> balances = (List<String[]>) request.getAttribute("balances");

    java.time.LocalDate portalToday = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
    int thisYear = portalToday.getYear();
%>

<!DOCTYPE html>
<html lang="en" data-theme="dark">

<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">

    <title>Water Requests | SinchAI</title>

    <%@ include file="/WEB-INF/partials/head-theme.jspf" %>

    <link rel="stylesheet" href="<%= ctx %>/css/base.css">

    <style>
        .water-page {
            max-width: 1200px;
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
            margin-top: 0;
            margin-bottom: 22px;
        }

        /* WUA information */

        .profile-grid {
            display: grid;
            grid-template-columns: repeat(2, minmax(0, 1fr));
            gap: 16px;
        }

        .profile-item {
            padding: 15px 16px;
            border: 1px solid var(--line);
            border-radius: 10px;
            background: var(--surface-2);
        }

        .profile-item span {
            display: block;
            font-size: 12px;
            color: var(--muted);
            margin-bottom: 5px;
            text-transform: uppercase;
            letter-spacing: 0.06em;
        }

        .profile-item strong {
            font-size: 15px;
        }

        /* Messages */

        .message {
            padding: 14px 16px;
            border-radius: 10px;
            margin-bottom: 20px;
            border: 1px solid var(--line);
        }

        .success-message {
            background: rgba(120, 180, 70, 0.12);
            color: var(--outline);
        }

        .error-message {
            background: rgba(180, 60, 60, 0.12);
            color: #ffb4b4;
        }

        /* Form */

        .request-form {
            max-width: 700px;
        }

        .form-grid {
            display: grid;
            grid-template-columns: 1fr 1fr;
            gap: 18px;
        }

        .form-group {
            margin-bottom: 4px;
        }

        .form-group.full {
            grid-column: 1 / -1;
        }

        .form-group label {
            display: block;
            margin-bottom: 7px;
            font-size: 14px;
            font-weight: 600;
        }

        .form-group input,
        .form-group select,
        .form-group textarea {
            width: 100%;
            box-sizing: border-box;
            padding: 11px 12px;
            border: 1px solid var(--line);
            border-radius: 9px;
            background: var(--surface-2);
            color: var(--text);
            font: inherit;
        }

        .form-group textarea {
            resize: vertical;
            min-height: 100px;
        }

        .form-group input:focus,
        .form-group select:focus,
        .form-group textarea:focus {
            outline: none;
            border-color: var(--outline);
        }

        .submit-btn {
            margin-top: 8px;
        }

        /* Table */

        .table-wrapper {
            overflow-x: auto;
        }

        .requests-table {
            width: 100%;
            border-collapse: collapse;
            min-width: 850px;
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

        .requests-table tbody tr:hover {
            background: var(--surface-2);
        }

       .request-link {
            color: var(--outline);
            font-weight: 700;
            text-decoration: none;
            cursor: pointer;
            transition: all 0.2s ease;
            display: inline-block;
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

            .profile-grid,
            .form-grid {
                grid-template-columns: 1fr;
            }

            .form-group.full {
                grid-column: auto;
            }

            .page-header h1 {
                font-size: 28px;
            }

            .table-hint {
                margin-top: -10px;
                margin-bottom: 22px;
                color: var(--muted);
                font-size: 14px;
            }
        }
    </style>
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=request-year-filter-5"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/role-workspace.css?v=3">
</head>

<body data-portal-workspace>

<header class="site-header">

    <%@ include file="/WEB-INF/partials/brand.jspf" %>

    <div class="header-actions">

        <nav class="site-nav">
            <a class="nav-link" href="<%= ctx %>/dashboard.jsp">
                Workspace
            </a>

            <a class="nav-link" href="<%= ctx %>/map.jsp">
                Map
            </a>

            <a class="nav-link active" href="<%= ctx %>/wua/requests">
                Water Requests
            </a>

            <a class="nav-link"
            href="<%= ctx %>/wua/entitlements">
                Water Entitlement
            </a>
            <a class="nav-link" href="<%= ctx %>/wua/releases">
                My Schedule
            </a>
        </nav>

        <%@ include file="/WEB-INF/partials/theme-toggle.jspf" %>

        <div class="user-chip">
            <small>Signed in &middot; WUA</small>
            <strong><%= session.getAttribute("username") %></strong>
        </div>

        <a class="btn btn-ghost btn-sm"
           href="<%= ctx %>/logout">
            Logout
        </a>

    </div>

</header>


<main class="water-page">

    <section class="page-header">
        <span class="eyebrow">Water management</span>

        <h1>Water Requests <% if (wuaInfo != null && wuaInfo.getWuaName() != null) { %> &middot; <%= wuaInfo.getWuaName().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") %><% } %></h1>


    </section>


    <!-- Messages -->

    <% if (flashOk != null) { %>
        <div class="message success-message" role="status"><%= flashOk.replace("<", "&lt;") %></div>
    <% } %>

    <% if (flashErr != null) { %>
        <div class="message error-message" role="alert"><%= flashErr.replace("<", "&lt;") %></div>
    <% } %>


    <!-- WUA PROFILE -->

    <details class="role-support"><summary>WUA and entitlement details</summary>
<section class="water-card">

        <span class="eyebrow">WUA profile</span>

        <h2>WUA Information</h2>

        <div class="profile-grid">

            <div class="profile-item">
                <span>WUA Name</span>
                <strong><%= wuaInfo.getWuaName() %></strong>
            </div>

            <div class="profile-item">
                <span>WUA Code</span>
                <strong><%= wuaInfo.getWuaCode() %></strong>
            </div>

            <div class="profile-item">
                <span>Project</span>
                <strong><%= wuaInfo.getProjectName() %></strong>
            </div>

            <div class="profile-item">
                <span>Project ID</span>
                <strong><%= wuaInfo.getProjectId() %></strong>
            </div>

            <div class="profile-item">
                <span>Village</span>
                <strong><%= wuaInfo.getVillage() %></strong>
            </div>

            <div class="profile-item">
                <span>Taluka</span>
                <strong><%= wuaInfo.getTaluka() %></strong>
            </div>

            <div class="profile-item">
                <span>WUA Area</span>
                <strong><%= wuaInfo.getAreaHa() %> ha</strong>
            </div>

        </div>

    </section>


    <!-- WATER DEMAND FORM -->

    <% if (balances != null && !balances.isEmpty()) { %>
    <section class="water-card">

        <span class="eyebrow">Entitlement</span>

        <h2>Water available to request</h2>

        <div class="table-wrapper">
            <table data-portal-records class="requests-table">
                <thead>
                    <tr>
                        <th>Season</th>
                        <th>Year</th>
                        <th>Entitlement (MCM)</th>
                        <th>Requested / approved (MCM)</th>
                        <th>Remaining (MCM)</th>
                    </tr>
                </thead>
                <tbody>
                <% for (String[] b : balances) { %>
                    <tr>
                        <td><%= b[0] %></td>
                        <td><%= b[1] %></td>
                        <td><%= b[2] %></td>
                        <td><%= b[3] %></td>
                        <td><strong><%= b[4] %></strong></td>
                    </tr>
                <% } %>
                </tbody>
            </table>
        </div>

    </section>
    <% } %>
    </details>
<section class="water-card">

        <span class="eyebrow">New request</span>

        <h2>New water request</h2>


        <form action="<%= ctx %>/wua/requests"
              method="post"
              class="request-form"
              data-busy-text="Submitting...">

            <input type="hidden" name="csrf" value="<%= request.getAttribute("csrf") == null ? "" : request.getAttribute("csrf") %>">

            <div class="form-grid role-request-fields">

                <div class="form-group role-season">
                    <label for="season">
                        Season *
                    </label>

                    <select id="season" name="season" required>
                        <option value="">Select season</option>
                        <option value="Kharif">Kharif</option>
                        <option value="Rabi">Rabi</option>
                        <option value="Summer">Summer</option>
                    </select>
                </div>


                <div class="form-group role-area">
                    <label for="areaRequested">
                        Area Requested (ha) *
                    </label>

                    <input type="number"
                           id="areaRequested"
                           name="areaRequested"
                           min="0.01"
                           max="500000"
                           step="0.01"
                           value="<%= requestAreaHa %>"
                           readonly
                           required>
                </div>


                <div class="form-group role-demand">
                    <label for="waterDemand">
                        Water Demand (MCM) *
                    </label>

                    <input type="number"
                           id="waterDemand"
                           name="waterDemand"
                           min="0.001"
                           max="100000"
                           step="0.001"
                           required>
                </div>


                <div class="form-group role-crop">
                    <label for="crop">
                        Crop / Crop Category *
                    </label>

                    <select class="ent-input" id="crop" name="crop" required>
                      <option value="">Select crop</option>
                      <% for (String cropChoice : "Banana,Bajra,Chickpea,Cotton,Groundnut,Jowar,Maize,Onion,Paddy,Pigeon pea,Potato,Safflower,Sesame,Soybean,Sugarcane,Sunflower,Vegetables,Wheat".split(",")) { %>
                        <option value="<%= cropChoice %>"><%= cropChoice %></option>
                      <% } %>
                    </select>
                </div>


                <div class="form-group role-year">
                    <label for="supplyYear">
                        Season start year *
                    </label>

                    <select class="ent-input" id="supplyYear" name="supplyYear" required>
            <% String portalSelectedYear = String.valueOf(thisYear);
               for (int portalYear = thisYear; portalYear >= 2000; portalYear--) { %>
              <option value="<%= portalYear %>" <%= String.valueOf(portalYear).equals(portalSelectedYear) ? "selected" : "" %>><%= portalYear %></option>
            <% } %>
          </select>
                </div>


                <div class="form-group role-period"><label for="requestPeriod">Supply period</label><input id="requestPeriod" type="text" value="Choose a season" readonly aria-live="polite"></div>
<div class="form-group role-remarks">
                    <label for="remarks">
                        Remarks
                    </label>

                    <input id="remarks" name="remarks" type="text" maxlength="500" placeholder="Optional">
                </div>

            </div>


            <p id="requestBalance" class="role-request-balance" aria-live="polite"></p>
            <div hidden id="requestBalances">
            <% if (balances != null) for (String[] balance : balances) { %>
              <span data-season="<%= balance[0].replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;") %>" data-year="<%= Integer.parseInt(balance[1]) %>" data-entitled="<%= new java.math.BigDecimal(balance[2]) %>" data-used="<%= new java.math.BigDecimal(balance[3]) %>" data-remaining="<%= new java.math.BigDecimal(balance[4]) %>"></span>
            <% } %>
            </div>
            <div class="role-form-actions"><button type="reset" class="btn btn-ghost">Reset</button>
            <button type="submit"
                    class="btn btn-primary submit-btn">
                Submit request
            </button></div>

        </form>

    </section>




    <!-- MY REQUESTS -->

    <section class="water-card">

        <span class="eyebrow">Request history</span>

        <h2>My Requests</h2>



        <% if (requests == null || requests.isEmpty()) { %>

            <p>
                No water requests submitted yet.
            </p>

        <% } else { %>

            <div class="table-wrapper">

                <table data-portal-records data-year-max="<%= thisYear %>" class="requests-table">

                    <thead>
                        <tr>
                            <th>Request</th>
                            <th>Season</th>
                            <th>Year</th>
                            <th>Area (ha)</th>
                            <th>Demand (MCM)</th>
                            <th>Crop</th>
                            <th>Status</th>
                            <th>Submitted</th>
                        </tr>
                    </thead>

                    <tbody>

                    <% for (WaterRequest r : requests) { %>

                        <tr class="row-link" tabindex="0"
                            data-href="<%= ctx %>/wua/request-details?id=<%= r.getRequestId() %>">

                            <td>
                                <span class="request-code"><%= r.getRequestCode() %></span>
                            </td>

                            <td>
                                <%= r.getSeason() %>
                            </td>

                            <td>
                                <%= r.getSupplyYear() == null ? "" : r.getSupplyYear() %>
                            </td>

                            <td>
                                <%= r.getAreaRequested() %>
                            </td>

                            <td>
                                <%= r.getWaterDemand() %>
                            </td>

                            <td>
                                <%= r.getCrop() %>
                            </td>

                            <td>

                                <%
                                    String status = r.getStatus();
                                    String statusClass = "status-pending";

                                    if ("PARTIALLY_ALLOCATED".equals(status)) {
                                        statusClass = "status-partial";
                                    } else if ("FULLY_ALLOCATED".equals(status)) {
                                        statusClass = "status-full";
                                    } else if ("REJECTED".equals(status)) {
                                        statusClass = "status-rejected";
                                    }
                                %>

                                <span class="status <%= statusClass %>">
                                    <%= "FULLY_ALLOCATED".equals(status) ? "Approved" : ("PARTIALLY_ALLOCATED".equals(status) ? "Partly approved" : ("REJECTED".equals(status) ? "Rejected" : "Pending")) %>
                                </span>

                            </td>

                            <td>
                                <%= r.getSubmittedAt() == null
                                    ? "-"
                                    : r.getSubmittedAt()
                                            .toLocalDateTime()
                                            .format(dateFormatter) %>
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
<script src="<%= ctx %>/js/rowlink.js"></script>

<script>
(() => {
  const season = document.getElementById('season');
  const year = document.getElementById('supplyYear');
  if (!season || !year) return;
  const output = document.getElementById('requestBalance');
  const periodField = document.getElementById('requestPeriod');
  const balances = Array.from(document.querySelectorAll('#requestBalances span'));
  function updateBalance() {
    const windows = {
      Kharif: {start: [1, 6], end: [31, 10]},
      Rabi: {start: [1, 10], end: [31, 3]},
      Summer: {start: [1, 3], end: [31, 5]}
    };
    const window = windows[season.value];
    const startYear = Number(year.value);
    const endYear = startYear + (season.value === 'Rabi' ? 1 : 0);
    const date = (day, month, dateYear) =>
      String(day).padStart(2, '0') + '-' + String(month).padStart(2, '0') + '-' + dateYear;
    periodField.value = window
      ? date(window.start[0], window.start[1], startYear) + ' - ' + date(window.end[0], window.end[1], endYear)
      : 'Choose a season';
    const selected = balances.find(item => item.dataset.season.toLowerCase() === season.value.toLowerCase()
      && item.dataset.year === year.value);
    output.textContent = selected
      ? 'Entitlement ' + selected.dataset.entitled + ' MCM · Requested or approved ' + selected.dataset.used
         + ' MCM · Available to request ' + selected.dataset.remaining + ' MCM'
      : season.value ? 'No active entitlement for the selected season and year.' : '';
  }
  season.addEventListener('change', updateBalance);
  year.addEventListener('change', updateBalance);
  season.form.addEventListener('reset', () => setTimeout(updateBalance, 0));
  updateBalance();
})();
</script>
</body>
</html>
