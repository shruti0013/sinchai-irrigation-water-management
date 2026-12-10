<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, java.util.HashSet, java.util.Set, com.gis.model.WaterEntitlement" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "entitlements";

    @SuppressWarnings("unchecked") List<WaterEntitlement> list = (List<WaterEntitlement>) request.getAttribute("entitlements");
    int active = 0;
    Set<String> wuas = new HashSet<>();
    for (WaterEntitlement e : list) { if (e.isActive()) active++; wuas.add(e.getWuaCode()); }
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Water Entitlement | Admin | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/admin.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/role-workspace.css?v=2">
</head>
<body data-portal-workspace class="ent-page" data-ctx="<%= ctx %>">

<%@ include file="/WEB-INF/partials/admin-header.jspf" %>

<main class="ent-main">

  <section class="ent-head">
    <div>
      <span class="eyebrow">Administration</span>
      <h1>Water Entitlement</h1> <span class="badge role-view-only">View only</span>
    </div>
  </section>

  <section class="ent-stats">
    <div class="ent-stat"><span>Total active entitlement (MCM)</span><strong><%= String.format(java.util.Locale.ROOT, "%.2f", list.stream().filter(WaterEntitlement::isActive).mapToDouble(WaterEntitlement::getEntitlementMcm).sum()) %></strong></div>
    <div class="ent-stat"><span>Active</span><strong><%= active %></strong></div>
    <div class="ent-stat"><span>Previous</span><strong><%= list.size() - active %></strong></div>
    <div class="ent-stat"><span>WUAs covered</span><strong><%= wuas.size() %></strong></div>
  </section>

  <section class="ent-card">
    <div class="ent-toolbar" data-filter="#entTable">
      <input type="search" class="js-q" placeholder="Search WUA name or code" autocomplete="off">
      <select class="js-cat" aria-label="Status">
        <option value="">All status</option><option value="active">Active</option><option value="previous">Previous</option>
      </select>
    </div>
    <p class="ent-count" data-count-for="#entTable"></p>

    <div class="ent-tablewrap">
      <table data-portal-records class="ent-table" id="entTable">
        <thead>
          <tr><th>WUA</th><th>Code</th><th>Season</th><th>Year</th><th class="num" style="text-align:right">Entitlement (MCM)</th><th>Status</th><th>Remarks</th></tr>
        </thead>
        <tbody>
        <% for (WaterEntitlement e : list) { %>
          <tr class="<%= e.isActive() ? "" : "is-off" %>"
              data-search="<%= h((e.getWuaName() + " " + e.getWuaCode()).toLowerCase()) %>"
              data-cat="<%= e.isActive() ? "active" : "previous" %>">
            <td><strong><%= h(e.getWuaName()) %></strong></td>
            <td class="code"><%= h(e.getWuaCode()) %></td>
            <td><%= h(e.getSeason()) %></td>
            <td><%= e.getSeasonYear() %></td>
            <td class="num"><%= String.format("%.3f", e.getEntitlementMcm()) %></td>
            
            <td><span class="badge <%= e.isActive() ? "ok" : "off" %>"><%= e.isActive() ? "Active" : "Previous" %></span></td>
            <td class="muted"><%= h(e.getRemarks()) %></td>
          </tr>
        <% } %>
        <% if (list.isEmpty()) { %><tr><td colspan="7" class="ent-empty">No entitlement records found.</td></tr><% } %>
        </tbody>
      </table>
    </div>
  </section>
</main>

<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/admin.js"></script>
</body>
</html>
