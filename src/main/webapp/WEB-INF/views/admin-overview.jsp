<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, com.gis.db.UserAdminDAO.UserRow, com.gis.db.WrdRequestDAO.WrdRequest, com.gis.model.WaterEntitlement" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "overview";

    @SuppressWarnings("unchecked") List<UserRow> users = (List<UserRow>) request.getAttribute("users");
    @SuppressWarnings("unchecked") List<WrdRequest> requests = (List<WrdRequest>) request.getAttribute("requests");
    @SuppressWarnings("unchecked") List<WaterEntitlement> ents = (List<WaterEntitlement>) request.getAttribute("entitlements");
    int freeWuas = (Integer) request.getAttribute("freeWuaCount");

    int wuaAccounts = 0, wrdAccounts = 0, disabled = 0, pending = 0, activeEnt = 0;
    for (UserRow u : users) {
        if ("wua".equalsIgnoreCase(u.getRole())) wuaAccounts++;
        if ("wrd".equalsIgnoreCase(u.getRole())) wrdAccounts++;
        if (!u.isActive()) disabled++;
    }
    for (WrdRequest r : requests) { if ("pending".equalsIgnoreCase(r.getStatus())) pending++; }
    for (WaterEntitlement e : ents) { if (e.isActive()) activeEnt++; }
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Admin | SinchAI</title>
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
      <h1>Admin overview</h1>
      
    </div>
  </section>

  <section class="ent-stats role-metrics">
    <div class="ent-stat"><span>Total accounts</span><strong><%= users.size() %></strong></div>
    <div class="ent-stat"><span>WRD accounts</span><strong><%= wrdAccounts %></strong></div>
    <div class="ent-stat"><span>WUA accounts</span><strong><%= wuaAccounts %></strong></div>
    <div class="ent-stat"><span>Pending requests</span><strong><%= pending %></strong></div>
  </section>
  <div class="role-overview-grid">
    <section class="ent-card">
      <h2>Accounts by role</h2>
      <div class="role-bar-chart">
      <% int[] counts = {users.size() - wrdAccounts - wuaAccounts, wrdAccounts, wuaAccounts};
         String[] labels = {"Site admin", "WRD", "WUA"};
         int largest = Math.max(1, Math.max(counts[0], Math.max(counts[1], counts[2])));
         for (int i = 0; i < counts.length; i++) { %>
        <div><strong><%= counts[i] %></strong><i style="height:<%= counts[i] * 140 / largest %>px"></i><span><%= labels[i] %></span></div>
      <% } %>
      </div>
    </section>
    <section class="ent-card">
      <h2>Recent water requests</h2>
      <div class="ent-tablewrap"><table class="ent-table" data-portal-records id="recentRequests" data-brief-table>
        <thead><tr><th>Submitted</th><th>WUA</th><th>Request</th><th>Status</th></tr></thead>
        <tbody>
        <% for (WrdRequest r : requests.stream().limit(25).toList()) { %>
        <tr><td><%= h(r.getSubmittedAt() == null ? null : r.getSubmittedAt().toLocalDateTime().format(java.time.format.DateTimeFormatter.ofPattern("dd MMM uuuu, HH:mm", java.util.Locale.ENGLISH))) %></td><td><%= h(r.getWuaName()) %></td><td><%= h(r.getRequestCode()) %></td>
          <td><span class="badge"><%= h("FULLY_ALLOCATED".equals(r.getStatus()) ? "Approved" : "PARTIALLY_ALLOCATED".equals(r.getStatus()) ? "Partly approved" : "REJECTED".equals(r.getStatus()) ? "Rejected" : "Pending") %></span></td></tr>
        <% } %>
        </tbody>
      </table></div>
    </section>
  </div>

</main>

<script src="<%= ctx %>/js/theme.js"></script>
</body>
</html>
