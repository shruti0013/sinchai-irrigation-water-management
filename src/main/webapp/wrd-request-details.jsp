<%@ page contentType="text/html;charset=UTF-8" %>
<%@ page import="java.time.format.DateTimeFormatter" %>
<%@ page import="com.gis.db.WrdRequestDAO.WrdRequest" %>
<%@ page import="com.gis.db.WaterRequestDAO.Allocation" %>
<%@ page import="java.util.List" %>
<%@ page import="com.gis.db.WaterRequestDAO.Correction" %>
<%@ page import="com.gis.db.EntitlementRules" %>

<%
     DateTimeFormatter dateFormatter =
            DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    response.setHeader("Cache-Control", "no-store");

    String role = (String) session.getAttribute("role");

    if (role == null || !"wrd".equalsIgnoreCase(role)) {
        response.sendError(HttpServletResponse.SC_FORBIDDEN);
        return;
    }

    String ctx = request.getContextPath();
    String username = (String) session.getAttribute("username");

    WrdRequest waterRequest =
            (WrdRequest) request.getAttribute("waterRequest");

    java.math.BigDecimal totalAllocated =
            (java.math.BigDecimal) request.getAttribute("totalAllocated");

    java.math.BigDecimal remaining =
            (java.math.BigDecimal) request.getAttribute("remaining");

    List<Allocation> allocations =
            (List<Allocation>) request.getAttribute("allocations");

    List<Correction> corrections =
            (List<Correction>) request.getAttribute("corrections");

    EntitlementRules.Position entitlement =
            (EntitlementRules.Position) request.getAttribute("entitlement");

    String flashOk = (String) request.getAttribute("flashOk");
    String flashErr = (String) request.getAttribute("flashErr");
    String csrf = (String) request.getAttribute("csrf");

    String reqStatus = waterRequest.getStatus();
    String statusText = "FULLY_ALLOCATED".equals(reqStatus) ? "Approved"
            : ("PARTIALLY_ALLOCATED".equals(reqStatus) ? "Partly approved"
            : ("REJECTED".equals(reqStatus) ? "Rejected" : "Pending"));
%>

<!DOCTYPE html>
<html lang="en" data-theme="dark">

<head>

    <meta charset="UTF-8">

    <meta name="viewport"
          content="width=device-width, initial-scale=1.0">

    <title><%= waterRequest.getRequestCode() %> | SinchAI</title>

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
            max-width: 750px;
        }

        .back-link {
            display: inline-block;
            margin-bottom: 16px;
            color: var(--muted);
            text-decoration: none;
            transition: color 0.2s ease;
        }

        .back-link:hover {
            color: var(--outline);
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
            margin-bottom: 22px;
        }

        /* Request information */

        .info-grid {
            display: grid;
            grid-template-columns: repeat(2, minmax(0, 1fr));
            gap: 14px;
        }

        .info-item {
            padding: 15px 16px;
            border: 1px solid var(--line);
            border-radius: 10px;
            background: var(--surface-2);
        }

        .info-item span {
            display: block;
            margin-bottom: 5px;
            font-size: 12px;
            color: var(--muted);
            text-transform: uppercase;
            letter-spacing: 0.05em;
        }

        .info-item strong {
            font-size: 15px;
        }

        .info-item.full {
            grid-column: 1 / -1;
        }

        /* Allocation summary */

        .summary-grid {
            display: grid;
            grid-template-columns: repeat(3, minmax(0, 1fr));
            gap: 16px;
        }

        .summary-item {
            padding: 20px;
            border: 1px solid var(--line);
            border-radius: 12px;
            background: var(--surface-2);
        }

        .summary-item span {
            display: block;
            color: var(--muted);
            font-size: 12px;
            text-transform: uppercase;
            letter-spacing: 0.05em;
            margin-bottom: 8px;
        }

        .summary-item strong {
            font-size: 24px;
        }

        /* Allocation history */

        .history-table-wrapper {
            overflow-x: auto;
        }

        .history-table {
            width: 100%;
            border-collapse: collapse;
            min-width: 750px;
        }

        .history-table th,
        .history-table td {
            padding: 14px 16px;
            border-bottom: 1px solid var(--line);
            text-align: left;
        }

        .history-table th {
            color: var(--muted);
            font-size: 12px;
            text-transform: uppercase;
            letter-spacing: 0.05em;
        }

        .history-table tbody tr:hover {
            background: var(--surface-2);
        }

        /* Allocation form */

        .allocation-form {
            max-width: 650px;
        }

        .form-group {
            margin-bottom: 18px;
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
            min-height: 100px;
            resize: vertical;
        }

        .form-group input:focus,
        .form-group select:focus,
        .form-group textarea:focus {
            outline: none;
            border-color: var(--outline);
        }

        .form-note {
            margin-top: -8px;
            margin-bottom: 18px;
            color: var(--muted);
            font-size: 13px;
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

        :root[data-theme="light"] .error-message {
            color: #8a1c1c;
        }

        .reason-text {
            max-width: 340px;
            white-space: normal;
        }

        /* Complete message */

        .complete-box {
            border-color: rgba(120, 180, 70, 0.35);
        }

        .complete-box p {
            color: var(--muted);
        }

        .complete-value {
            color: var(--outline);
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

            .info-grid,
            .summary-grid {
                grid-template-columns: 1fr;
            }

            .info-item.full {
                grid-column: auto;
            }
        }

        .page-eyebrow {
            margin-top: 4px;
            margin-bottom: 8px;
        }

    </style>

  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/wrd-workspace.css?v=decision-layout-2">
  <script defer src="<%= ctx %>/js/wrd-workspace.js?v=decision-layout-2"></script>
</head>


<body data-wrd-view="request-detail">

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


    <!-- PAGE HEADER -->

    <section class="page-header">

        <a class="back-link"
            href="<%= ctx %>/wrd/requests">
            &larr; Back to Water Requests
        </a>

        <div class="page-eyebrow">
            <span class="eyebrow">
                Water request
            </span>
        </div>

        <h1>
            <%= waterRequest.getRequestCode() %>
            <span class="outline">Details.</span>
        </h1>

        <p>
            Review the WUA's water requirement and approve the quantity that can be scheduled for release.
        </p>

    </section>


    <% if (flashOk != null) { %>
        <div class="message success-message" role="status"><%= flashOk.replace("<", "&lt;") %></div>
    <% } %>

    <% if (flashErr != null) { %>
        <div class="message error-message" role="alert"><%= flashErr.replace("<", "&lt;") %></div>
    <% } %>


    <!-- REQUEST INFORMATION -->

    <section class="water-card wrd-request-facts">

        <span class="eyebrow">
            WUA submission
        </span>

        <h2>
            Request Information
        </h2>

        <div class="info-grid">

            <div class="info-item wrd-secondary-fact">
                <span>Request</span>
                <strong>
                    <%= waterRequest.getRequestCode() %>
                </strong>
            </div>

            <div class="info-item">
                <span>WUA Name</span>
                <strong>
                    <%= waterRequest.getWuaName() %>
                </strong>
            </div>

            <div class="info-item">
                <span>WUA Code</span>
                <strong>
                    <%= waterRequest.getWuaCode() %>
                </strong>
            </div>

            <div class="info-item wrd-secondary-fact">
                <span>Project</span>
                <strong>
                    <%= waterRequest.getProjectName() %>
                </strong>
            </div>

            <div class="info-item wrd-secondary-fact">
                <span>Village</span>
                <strong>
                    <%= waterRequest.getVillage() %>
                </strong>
            </div>

            <div class="info-item wrd-secondary-fact">
                <span>Taluka</span>
                <strong>
                    <%= waterRequest.getTaluka() %>
                </strong>
            </div>

            <div class="info-item">
                <span>Season</span>
                <strong>
                    <%= waterRequest.getSeason() %>
                </strong>
            </div>

            <div class="info-item">
                <span>Area Requested</span>
                <strong>
                    <%= waterRequest.getAreaRequested() %> ha
                </strong>
            </div>

            <div class="info-item">
                <span>Water Demand</span>
                <strong>
                    <%= waterRequest.getWaterDemand() %> MCM
                </strong>
            </div>

            <div class="info-item">
                <span>Crop</span>
                <strong>
                    <%= waterRequest.getCrop() %>
                </strong>
            </div>

            <div class="info-item">
                <span>Supply Period</span>
                <strong>
                    <%= waterRequest.getSupplyLabel() %>
                </strong>
            </div>

            <div class="info-item wrd-secondary-fact">
                <span>Status</span>
                <strong>
                    <%= statusText %>
                </strong>
            </div>

            <div class="info-item full wrd-secondary-fact">
                <span>Remarks</span>
                <strong>
                    <%= waterRequest.getRemarks() == null
                        ? "-"
                        : waterRequest.getRemarks() %>
                </strong>
            </div>

            <div class="info-item full">
                <span>Submitted</span>
                <strong>
                    <%= waterRequest.getSubmittedAt() == null
        ? "-"
        : waterRequest.getSubmittedAt()
                .toLocalDateTime()
                .format(dateFormatter) %>
                </strong>
            </div>

        </div>

    </section>


    <!-- ALLOCATION SUMMARY -->

    <section class="water-card wrd-request-approval">

        <span class="eyebrow">
            Approval status
        </span>

        <h2>
            Approval Summary
        </h2>

        <% if (entitlement != null && entitlement.entitlement != null) {
            java.math.BigDecimal cap = entitlement.entitlement;
            java.math.BigDecimal currentApproved = totalAllocated == null
                ? java.math.BigDecimal.ZERO : totalAllocated;
            java.math.BigDecimal usedIncludingCurrent = entitlement.used.add(currentApproved);
            java.math.BigDecimal remainingAfterCurrent = entitlement.remaining().subtract(currentApproved);
            if (remainingAfterCurrent.signum() < 0) remainingAfterCurrent = java.math.BigDecimal.ZERO;
            int percent = cap.signum() == 0 ? 0 : usedIncludingCurrent.multiply(java.math.BigDecimal.valueOf(100))
                .divide(cap, 0, java.math.RoundingMode.HALF_UP).intValue();
        %>
        <div class="wrd-drawer-entitlement">
          <div><span>Entitlement</span><strong><%= cap.setScale(3, java.math.RoundingMode.HALF_UP) %></strong></div>
          <div><span>Other approvals</span><strong><%= entitlement.used.setScale(3, java.math.RoundingMode.HALF_UP) %></strong></div>
          <div><span>Remaining</span><strong><%= remainingAfterCurrent.setScale(3, java.math.RoundingMode.HALF_UP) %></strong></div>
          <progress max="100" value="<%= Math.max(0, Math.min(100, percent)) %>" aria-label="Entitlement used"></progress>
        </div>
        <% } %>
        <div class="summary-grid">

            <div class="summary-item">

                <span>
                    Requested
                </span>

                <strong>
                    <%= waterRequest.getWaterDemand() %>
                    <small>MCM</small>
                </strong>

            </div>


            <div class="summary-item">

                <span>
                    Approved quantity
                </span>

                <strong>
                    <%= totalAllocated %>
                    <small>MCM</small>
                </strong>

            </div>


            <% if (entitlement != null) { %>
            <div class="summary-item">

                <span>
                    Entitlement left
                    (<%= waterRequest.getSeason() %>)
                </span>

                <strong>
                    <%= entitlement.entitlement == null ? "none" : entitlement.remaining().setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %>
                    <small>MCM</small>
                </strong>

            </div>
            <% } %>


            <div class="summary-item">

                <span>
                    Not approved
                </span>

                <strong class="complete-value">
                    <%= remaining %>
                    <small>MCM</small>
                </strong>

            </div>

        </div>

    </section>


    <!-- ALLOCATION HISTORY -->

    <section class="water-card">

        <span class="eyebrow">
            Decision record
        </span>

        <h2>
            WRD decision
        </h2>

        <% if (allocations == null || allocations.isEmpty()) { %>

            <p>
                No decision has been made yet.
            </p>

        <% } else { %>

            <div class="history-table-wrapper">

                <table data-portal-records class="history-table">

                    <thead>

                        <tr>
                            <th>Date</th>
                            <th>Approved (MCM)</th>
                            <th>Decision</th>
                            <th>Remarks</th>
                            <th>WRD user</th>
                        </tr>

                    </thead>

                    <tbody>

                    <% for (Allocation allocation : allocations) { %>

                        <tr>

                            <td>
                                <%= allocation.getAllocatedAt() == null
                                    ? "-"
                                    : allocation.getAllocatedAt()
                                            .toLocalDateTime()
                                            .format(dateFormatter) %>
                            </td>

                            <td>
                                <%= allocation.getAllocatedWater() %>
                            </td>

                            <td>
                                <%= "FULLY_ALLOCATED".equals(allocation.getDecision()) ? "Approved in full"
                                    : ("PARTIALLY_ALLOCATED".equals(allocation.getDecision()) ? "Partly approved"
                                    : ("REJECTED".equals(allocation.getDecision()) ? "Rejected" : allocation.getDecision())) %>
                            </td>

                            <td>
                                <%= allocation.getRemarks() == null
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


    <% if (corrections != null && !corrections.isEmpty()) { %>

    <section class="water-card">

        <span class="eyebrow">
            Correction history
        </span>

        <h2>
            Corrections
        </h2>

        <div class="history-table-wrapper">

            <table data-portal-records class="history-table">

                <thead>
                    <tr>
                        <th>Date</th>
                        <th>Previous</th>
                        <th>New</th>
                        <th>Reason</th>
                        <th>Corrected by</th>
                    </tr>
                </thead>

                <tbody>

                <% for (Correction c : corrections) { %>
                    <tr>
                        <td><%= c.getCorrectedAt() == null ? "-" : c.getCorrectedAt().toLocalDateTime().format(dateFormatter) %></td>
                        <td><%= c.getPreviousDecision() %> &middot; <%= c.getPreviousApproved() %> MCM</td>
                        <td><%= c.getNewDecision() %> &middot; <%= c.getNewApproved() %> MCM</td>
                        <td class="reason-text"><%= c.getReason().replace("<", "&lt;") %></td>
                        <td><%= c.getCorrectedBy() %></td>
                    </tr>
                <% } %>

                </tbody>

            </table>

        </div>

    </section>

    <% } %>


    <% if (allocations == null || allocations.isEmpty()) { %>

        <section class="water-card">

            <span class="eyebrow">
                WRD ACTION
            </span>

            <h2>
                Approve Quantity
            </h2>

            <p class="form-note">
                Requested quantity:
                <strong>
                    <%= remaining %> MCM
                </strong>
            </p>


            <form method="post"
                action="<%= ctx %>/wrd/allocate"
                class="allocation-form"
                data-busy-text="Saving decision..."
                data-confirm-global="Record this decision? A decision is final; it can only be changed later through a recorded correction.">

                <input type="hidden" name="csrf" value="<%= csrf == null ? "" : csrf %>">

                <input type="hidden"
                    name="requestId"
                    value="<%= waterRequest.getRequestId() %>">


                <!-- ALLOCATION AMOUNT -->

                <div class="form-group">

                    <label for="amount">
                        Approved quantity (MCM)
                    </label>

                    <input
                        type="number"
                        id="amount"
                        name="allocatedWater"
                        step="0.001"
                        min="0"
                        max="<%= remaining %>"
                        required>

                </div>


                <!-- DECISION -->

                <div class="form-group wrd-decision-field">

                    <label for="decision">
                        Decision
                    </label>

                    <select id="decision"
                            name="decision"
                            required>

                        <option value="">
                            Select decision
                        </option>

                        <option value="PARTIALLY_ALLOCATED">
                            Approve a part
                        </option>

                        <option value="FULLY_ALLOCATED">
                            Approve full quantity
                        </option>

                        <option value="REJECTED">
                            Reject
                        </option>

                    </select>

                </div>


                <!-- REMARKS / REASON -->

                <div class="form-group">

                    <label>Remarks / Reason</label>

                    <textarea
                        id="remarks"
                        name="remarks"
                        data-required-when="decision=REJECTED"
                        maxlength="500"
                        placeholder="Reason (required if the request is rejected)."
                    ></textarea>

                </div>


                <button type="submit"
                        class="btn btn-primary wrd-original-submit">

                    Submit Decision
                    <span aria-hidden="true">&rarr;</span>

                </button>

            </form>

        </section>


        <!-- Small helper script -->

        <script>

            const decision = document.getElementById("decision");
            const amount = document.getElementById("amount");
            const remarks = document.getElementById("remarks");

            function updateDecision() {
                const partial = decision.value === "PARTIALLY_ALLOCATED";
                amount.closest(".form-group").hidden = !partial;
                amount.readOnly = !partial;
                amount.required = partial;
                if (!partial) amount.value = decision.value === "FULLY_ALLOCATED" ? amount.max : "0";
                remarks.required = decision.value === "REJECTED";
            }
            decision.addEventListener("change", updateDecision);
            updateDecision();
        </script>


    <% } else { %>

        <section class="water-card complete-box">

            <span class="eyebrow">
                APPROVAL STATUS
            </span>

            <h2>
                Decision Recorded
            </h2>

            <p>
                A decision has already been recorded for this request. It is final; further releases are scheduled in the Release Cycle module.
            </p>

            <p><strong>Approved:</strong> <strong class="complete-value"><%= totalAllocated %> MCM</strong></p>

        </section>


        <section class="water-card">

            <span class="eyebrow">
                WRD ACTION
            </span>

            <h2>
                Correct Decision
            </h2>

            <p class="form-note">
                Only for a mistake. The reason, date and your user name are recorded.
            </p>

            <form method="post"
                  action="<%= ctx %>/wrd/correct-decision"
                  class="allocation-form"
                  onsubmit="return confirm('Record this correction?');">

                <input type="hidden" name="csrf" value="<%= csrf == null ? "" : csrf %>">
                <input type="hidden" name="requestId" value="<%= waterRequest.getRequestId() %>">

                <div class="form-group">

                    <label for="cDecision">
                        Corrected decision
                    </label>

                    <select id="cDecision" name="decision" required>
                        <option value="">Select decision</option>
                        <option value="PARTIALLY_ALLOCATED">Approve a part</option>
                        <option value="FULLY_ALLOCATED">Approve full quantity</option>
                        <option value="REJECTED">Reject</option>
                    </select>

                </div>

                <div class="form-group">

                    <label for="cAmount">
                        Approved quantity (MCM)
                    </label>

                    <input type="number"
                           id="cAmount"
                           name="allocatedWater"
                           step="0.001"
                           min="0"
                           max="<%= waterRequest.getWaterDemand() %>">

                </div>

                <div class="form-group">

                    <label for="cReason">
                        Reason for correction
                    </label>

                    <textarea id="cReason"
                              name="reason"
                              required
                              maxlength="500"></textarea>

                </div>

                <button type="submit" class="btn btn-primary">
                    Record correction
                    <span aria-hidden="true">&rarr;</span>
                </button>

            </form>

        </section>

    <% } %>


</main>

<script>
    const correctedDecision = document.getElementById("cDecision");
    if (correctedDecision) {
        const correctedAmount = document.getElementById("cAmount");
        function updateCorrection() {
            const partial = correctedDecision.value === "PARTIALLY_ALLOCATED";
            correctedAmount.closest(".form-group").hidden = !partial;
            correctedAmount.disabled = !partial;
            correctedAmount.required = partial;
        }
        correctedDecision.addEventListener("change", updateCorrection);
        updateCorrection();
    }
</script>

<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/main.js"></script>

</body>
</html>
