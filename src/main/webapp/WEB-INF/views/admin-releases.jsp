<%@ page contentType="text/html;charset=UTF-8" %>
<%@ page import="java.util.List, java.util.Map, java.math.BigDecimal, com.gis.db.ReleaseDAO.Entry, com.gis.db.ReleaseDAO, com.gis.db.ReleaseDAO.Cycle" %>
<%
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "releases";
    @SuppressWarnings("unchecked") List<Cycle> cycles = (List<Cycle>) request.getAttribute("cycles");
    @SuppressWarnings("unchecked") Map<Integer,List<Entry>> entries = (Map<Integer,List<Entry>>) request.getAttribute("entries");
    List<Cycle> visibleCycles = cycles.stream().filter(c -> ReleaseDAO.CONFIRMED.equals(c.status) || ReleaseDAO.CLOSED.equals(c.status)).toList();
    BigDecimal scheduled = visibleCycles.stream().map(c -> c.totalProposed).reduce(BigDecimal.ZERO, BigDecimal::add);
    BigDecimal released = visibleCycles.stream().map(c -> c.totalActual).reduce(BigDecimal.ZERO, BigDecimal::add);
%>
<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Release Cycles | SinchAI</title>
<%@ include file="/WEB-INF/partials/head-theme.jspf" %>
<link rel="stylesheet" href="<%= ctx %>/css/base.css">
<link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
<link rel="stylesheet" href="<%= ctx %>/css/teal-portal.css?v=icons-2">
<link rel="stylesheet" href="<%= ctx %>/css/role-workspace.css?v=2">
<script defer src="<%= ctx %>/js/teal-portal.js?v=ui-report-language-4"></script>
<script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
</head>
<body data-portal-workspace class="ent-page">
<%@ include file="/WEB-INF/partials/admin-header.jspf" %>
<main class="ent-main">
  <section class="ent-head"><h1>Release Cycles</h1><span class="badge role-view-only">View only</span></section>
  <section class="ent-stats role-metrics">
    <div class="ent-stat"><span>Confirmed or closed cycles</span><strong><%= visibleCycles.size() %></strong></div>
    <div class="ent-stat"><span>Released (MCM)</span><strong><%= h(released) %></strong></div>
  </section>
  <section class="ent-card">
    <h2>WUA-wise releases</h2>
    <div class="ent-tablewrap">
      <table class="ent-table" id="adminReleaseCycles" data-portal-records>
        <thead><tr><th>Cycle</th><th>WUA</th><th>Season</th><th>Year</th><th>Week</th><th>Planned (MCM)</th><th>Released (MCM)</th><th>Status</th></tr></thead>
        <tbody>
        <% for (Cycle c : visibleCycles) {
           for (Entry e : entries.getOrDefault(c.cycleId, List.of())) {
             if (!e.selected) continue;
             String state = e.actual == null ? "Scheduled" : e.actual.signum() == 0 ? "No release"
                 : e.actual.compareTo(e.finalMcm) < 0 ? "Partly released" : "Released";
        %>
          <tr><td><%= c.cycleNumber %></td><td><%= h(e.wuaName) %></td><td><%= h(c.season) %></td><td><%= c.seasonYear %></td>
          <td>Week <%= c.cycleNumber %>: <%= java.time.LocalDate.parse(String.valueOf(c.startDate)).format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH)) %> &ndash; <%= java.time.LocalDate.parse(String.valueOf(c.endDate)).format(java.time.format.DateTimeFormatter.ofPattern("d MMM", java.util.Locale.ENGLISH)) %></td><td><%= h(e.finalMcm) %></td>
          <td><%= e.actual != null ? h(e.actual) : "&mdash;" %></td>
          <td><span class="badge <%= "Released".equals(state) ? "ok" : "" %>"><%= h(state) %></span></td></tr>
        <% } } %>
        </tbody>
      </table>
    </div>
  </section>
</main>
<script src="<%= ctx %>/js/theme.js"></script>
</body>
</html>
