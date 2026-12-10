<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List" %>
<%@ page import="com.gis.model.WaterEntitlement" %>
<%
    response.setHeader("Cache-Control", "no-store");

    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");

    if (username == null) { response.sendRedirect(ctx + "/login.jsp?expired=1"); return; }
    if (!"wua".equalsIgnoreCase(role)) { response.sendError(HttpServletResponse.SC_FORBIDDEN); return; }

    String navActive = "entitlements";

    String wuaCode = (String) request.getAttribute("wuaCode");
    @SuppressWarnings("unchecked")
    List<WaterEntitlement> entitlements = (List<WaterEntitlement>) request.getAttribute("entitlements");
    String error = (String) request.getAttribute("error");

    String wuaName = (entitlements != null && !entitlements.isEmpty()) ? entitlements.get(0).getWuaName() : null;
    boolean any = entitlements != null && !entitlements.isEmpty();
    @SuppressWarnings("unchecked") List<String[]> balances = (List<String[]>) request.getAttribute("balances");
    boolean anyActive = false;
    if (any) { for (WaterEntitlement e : entitlements) { if (e.isActive()) { anyActive = true; } } }
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Water Entitlement | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/role-workspace.css?v=3">
</head>
<body data-portal-workspace class="ent-page" data-ctx="<%= ctx %>">

<%@ include file="/WEB-INF/partials/app-header.jspf" %>

<main class="ent-main">

  <section class="ent-head">
    <div>
      <span class="eyebrow">Water management</span>
      <h1>Water Entitlement<% if (wuaName != null) { %> &middot; <%= h(wuaName) %><% } %></h1>

    </div>
  </section>

  <% if (error != null) { %>
    <div class="ent-alert err" role="alert"><%= h(error) %></div>
  <% } %>

  <% if (anyActive) { %>
  <% if (balances != null && !balances.isEmpty()) { %>
  <p class="role-balance-season">Latest balance · <%= h(balances.get(0)[0]) %> <%= h(balances.get(0)[1]) %></p>
  <section class="ent-stats role-metrics role-entitlement">
    <div class="ent-stat"><span>Entitlement (MCM)</span><strong id="roleEntitled"><%= h(balances.get(0)[2]) %></strong></div>
    <div class="ent-stat"><span>Requested or approved (MCM)</span><strong id="roleUsed"><%= h(balances.get(0)[3]) %></strong></div>
    <div class="ent-stat"><span>Available to request (MCM)</span><strong id="roleRemaining"><%= h(balances.get(0)[4]) %></strong></div>
  </section>
  <% } %>
  <% } %>

  <section class="ent-card">
    <h2>My entitlement records</h2>


    <div class="ent-tablewrap">
      <table data-portal-records class="ent-table" style="min-width:560px">
        <thead>
          <tr>
            <th>Season</th><th>Year</th>
            <th style="text-align:right">Entitlement (MCM)</th>
            <th>Status</th><th>Remarks</th>
          </tr>
        </thead>
        <tbody>
        <% if (any) { for (WaterEntitlement e : entitlements) { %>
          <tr class="<%= e.isActive() ? "" : "is-off" %>">
            <td><strong><%= h(e.getSeason()) %></strong></td>
            <td><%= e.getSeasonYear() %></td>
            <td class="num"><%= String.format("%.3f", e.getEntitlementMcm()) %></td>

            <td><span class="badge <%= e.isActive() ? "ok" : "off" %>"><%= e.isActive() ? "Active" : "Previous" %></span></td>
            <td class="muted"><%= h(e.getRemarks()) %></td>
          </tr>
        <% } } else { %>
          <tr><td colspan="5" class="ent-empty">No water entitlement has been assigned to your WUA yet.</td></tr>
        <% } %>
        </tbody>
      </table>
    </div>
  </section>

</main>
<script src="<%= ctx %>/js/theme.js"></script>
</body>
</html>
