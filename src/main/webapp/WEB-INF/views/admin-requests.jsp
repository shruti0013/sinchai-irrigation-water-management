<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, java.util.LinkedHashSet, java.util.Set, com.gis.db.WrdRequestDAO.WrdRequest" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "requests";

    @SuppressWarnings("unchecked") List<WrdRequest> requests = (List<WrdRequest>) request.getAttribute("requests");
    Set<String> statuses = new LinkedHashSet<>();
    Set<String> wuas = new LinkedHashSet<>();
    double demand = 0;
    for (WrdRequest r : requests) {
        if (r.getStatus() != null) statuses.add(r.getStatus());
        wuas.add(r.getWuaCode());
        if (r.getWaterDemand() != null) demand += r.getWaterDemand().doubleValue();
    }
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Water Requests | Admin | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/admin.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=request-year-filter-5"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/role-workspace.css?v=2">
</head>
<body data-portal-workspace class="ent-page" data-ctx="<%= ctx %>">

<%@ include file="/WEB-INF/partials/admin-header.jspf" %>

<main class="ent-main">

  <section class="ent-head">
    <div>
      <span class="eyebrow">Administration</span>
      <h1>Water Requests</h1> <span class="badge role-view-only">View only</span>
    </div>
  </section>

<section class="ent-card">
    <div class="ent-toolbar" data-filter="#reqTable">
      <input type="search" class="js-q" placeholder="Search WUA, request code or crop" autocomplete="off">
      <select class="js-cat" aria-label="Status">
        <option value="">All statuses</option>
        <% for (String s : statuses) { %><option value="<%= h(s.toLowerCase()) %>"><%= h(s) %></option><% } %>
      </select>
      <select class="js-year" aria-label="Year"><option value="">All years</option><% for (int y = 2026; y >= 2000; y--) { %><option value="<%= y %>"><%= y %></option><% } %></select>
    </div>
    <p class="ent-count" data-count-for="#reqTable"></p>

    <div class="ent-tablewrap">
      <table data-portal-records data-year-max="2026" class="ent-table" id="reqTable">
        <thead>
          <tr><th>Request</th><th>WUA</th><th>Season</th><th>Crop</th><th class="num" style="text-align:right">Area (ha)</th>
              <th class="num" style="text-align:right">Demand (MCM)</th><th>Year</th><th>Status</th><th>Submitted</th></tr>
        </thead>
        <tbody>
        <% for (WrdRequest r : requests) {
             String st = r.getStatus() == null ? "" : r.getStatus(); %>
          <tr data-search="<%= h((r.getRequestCode() + " " + r.getWuaName() + " " + r.getWuaCode() + " " + r.getCrop()).toLowerCase()) %>"
              data-cat="<%= h(st.toLowerCase()) %>" data-year="<%= r.getSupplyYear() == null ? "" : r.getSupplyYear() %>">
            <td class="code"><%= h(r.getRequestCode()) %></td>
            <td><strong><%= h(r.getWuaName()) %></strong> <span class="code">(<%= h(r.getWuaCode()) %>)</span></td>
            <td><%= h(r.getSeason()) %></td>
            <td><%= h(r.getCrop()) %></td>
            <td class="num"><%= r.getAreaRequested() == null ? "" : r.getAreaRequested().toPlainString() %></td>
            <td class="num"><%= r.getWaterDemand() == null ? "" : r.getWaterDemand().toPlainString() %></td>
            <td class="muted"><%= r.getSupplyYear() == null ? "" : r.getSupplyYear() %></td>
            <td><span class="badge role-status-<%= "FULLY_ALLOCATED".equals(st) ? "approved" : "PARTIALLY_ALLOCATED".equals(st) ? "partial" : "REJECTED".equals(st) ? "rejected" : "pending" %>"><%= "FULLY_ALLOCATED".equals(st) ? "Approved" : "PARTIALLY_ALLOCATED".equals(st) ? "Partly approved" : "REJECTED".equals(st) ? "Rejected" : "Pending" %></span></td>
            <td class="muted"><%= r.getSubmittedAt() == null ? "" : h(r.getSubmittedAt().toString().substring(0, 16)) %></td>
          </tr>
        <% } %>
        <% if (requests.isEmpty()) { %><tr><td colspan="9" class="ent-empty">No water requests yet.</td></tr><% } %>
        </tbody>
      </table>
    </div>
  </section>
</main>

<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/admin.js?v=request-year-filter-5"></script>
</body>
</html>
