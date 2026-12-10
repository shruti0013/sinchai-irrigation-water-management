<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, java.util.ArrayList, java.util.LinkedHashSet, java.util.TreeSet, java.util.Set, java.math.BigDecimal, com.gis.db.ReleaseDAO, com.gis.db.ReleaseDAO.Cycle, com.gis.db.ReleaseDAO.Entry" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "releases";

    @SuppressWarnings("unchecked") List<Entry> rows = (List<Entry>) request.getAttribute("rows");
    if (rows == null) rows = java.util.List.of();
    Set<String> seasons = new LinkedHashSet<>();
    for (Entry e : rows) seasons.add(e.cycle.season);
    String defaultSeason = rows.isEmpty() ? "" : rows.get(0).cycle.season;
    String selectedSeason = request.getParameter("season") == null ? defaultSeason : request.getParameter("season");
    if (!seasons.contains(selectedSeason)) selectedSeason = defaultSeason;
    Set<Integer> years = new TreeSet<>((a, b) -> Integer.compare(b, a));
    for (Entry e : rows) if (e.cycle.season.equals(selectedSeason)) years.add(e.cycle.seasonYear);
    int defaultYear = years.isEmpty() ? 0 : years.iterator().next();
    int selectedYear = defaultYear;
    try { if (request.getParameter("year") != null) selectedYear = Integer.parseInt(request.getParameter("year")); } catch (NumberFormatException ignored) { }
    if (!years.contains(selectedYear)) selectedYear = defaultYear;
    List<Entry> selectedRows = new ArrayList<>();
    for (Entry e : rows) if (e.cycle.season.equals(selectedSeason) && e.cycle.seasonYear == selectedYear) selectedRows.add(e);
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Water Release | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/admin.css">
  <link rel="stylesheet" href="<%= ctx %>/css/release.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=wua-schedule-toolbar-7"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/role-workspace.css?v=2">
  <style>
    #wuaScheduleScroll { max-height: 42vh; overflow: auto; }
    #wuaScheduleTable thead th {
      position: sticky; top: 0; z-index: 2; background: var(--portal-nav);
      color: #f4fffb !important; text-shadow: none;
    }
    #wuaSchedulePageHeading {
      position: sticky; top: 0; z-index: 6;
      margin: 0 0 4px !important; padding: 5px 0;
      background: var(--bg); border-bottom: 1px solid var(--border);
    }
  </style>
</head>
<body data-portal-workspace class="ent-page" data-ctx="<%= ctx %>">

<%@ include file="/WEB-INF/partials/release-util.jspf" %>
<%@ include file="/WEB-INF/partials/app-header.jspf" %>

<main class="ent-main">

  <section class="ent-head" id="wuaSchedulePageHeading">
    <div>
      <h1>My Weekly Schedule <% if (!rows.isEmpty()) { %>&middot; <%= h(rows.get(0).wuaName) %><% } %></h1>
    </div>
  </section>

  <% if (rows.isEmpty()) { %>
    <section class="ent-card"><p class="ent-empty">No confirmed release cycles for your association yet.</p></section>
  <% } else { %>
  <% if (selectedRows.isEmpty()) { %>
    <section class="ent-card"><p class="ent-empty">No release schedule for the selected season and year.</p></section>
  <% } else {
         Cycle first = selectedRows.get(0).cycle;
         int j = selectedRows.size();
         BigDecimal accepted = selectedRows.get(j - 1).accepted;
         BigDecimal released = BigDecimal.ZERO;
         BigDecimal scheduled = BigDecimal.ZERO;
         for (int k = 0; k < j; k++) {
             Entry e = selectedRows.get(k);
             if (e.finalMcm != null) scheduled = scheduled.add(e.finalMcm);
             if (ReleaseDAO.CLOSED.equals(e.cycle.status) && e.actual != null) released = released.add(e.actual);
         }
         BigDecimal remaining = accepted.subtract(released); if (remaining.signum() < 0) remaining = BigDecimal.ZERO;
  %>
  <section class="ent-card">
    <h2 id="wuaScheduleHeading"><%= h(first.season) %> <%= first.seasonYear %></h2>

    <div class="dam-grid role-metrics">
      <div class="dam-tile"><span>Confirmed or closed cycles</span><strong><%= j %></strong></div>
      <div class="dam-tile"><span>Scheduled</span><strong><%= n(scheduled) %> <small>MCM</small></strong></div>
      <div class="dam-tile"><span>Approved demand</span><strong><%= n(accepted) %> <small>MCM</small></strong></div>
      <div class="dam-tile"><span>Cumulative actual release</span><strong><%= n(released) %> <small>MCM</small></strong>
        <div class="rel-bar"><i style="width:<%= pctOf(released, accepted) %>%"></i></div></div>
      <div class="dam-tile hl"><span>Remaining requirement</span><strong><%= n(remaining) %> <small>MCM</small></strong>
        <em><%= remaining.signum() == 0 ? "Requirement fulfilled" : "Still to be released" %></em></div>
    </div>

    <form method="get" action="<%= ctx %>/wua/releases" class="ent-toolbar wua-schedule-toolbar">
      <label for="scheduleSeason">Season</label>
      <select id="scheduleSeason" name="season" onchange="this.form.submit()">
        <% for (String s : seasons) { %><option value="<%= h(s) %>" <%= s.equals(selectedSeason) ? "selected" : "" %>><%= h(s) %></option><% } %>
      </select>
      <label for="scheduleYear">Year</label>
      <select id="scheduleYear" name="year" onchange="this.form.submit()">
        <% for (Integer y : years) { %><option value="<%= y %>" <%= y == selectedYear ? "selected" : "" %>><%= y %></option><% } %>
      </select>
      <input type="search" aria-label="Search records" placeholder="Search records" autocomplete="off">
      <noscript><button class="btn btn-primary btn-sm" type="submit">Show schedule</button></noscript>
    </form>

    <div id="wuaScheduleScroll" class="ent-tablewrap" style="margin-top:16px">
      <table id="wuaScheduleTable" data-portal-records data-no-filters data-all-rows class="ent-table">
        <thead><tr><th>Cycle</th><th>Supply period</th><th>Status</th>
          <th class="num" style="text-align:right">Scheduled (MCM)</th><th class="num" style="text-align:right">Released (MCM)</th>
          <th class="num" style="text-align:right">Cumulative actual (MCM)</th><th class="num" style="text-align:right">Remaining after (MCM)</th></tr></thead>
        <tbody>
        <%  BigDecimal cum = BigDecimal.ZERO;
            for (int k = 0; k < j; k++) {
              Entry e = selectedRows.get(k);
              boolean closed = ReleaseDAO.CLOSED.equals(e.cycle.status);
              if (closed && e.actual != null) cum = cum.add(e.actual);
              BigDecimal remAfter = accepted.subtract(cum); if (remAfter.signum() < 0) remAfter = BigDecimal.ZERO; %>
          <tr>
            <td><strong>Cycle <%= e.cycle.cycleNumber %></strong></td>
            <td><%= e.cycle.startDate %> &rarr; <%= e.cycle.endDate %></td>
            <td><span class="badge c-<%= e.cycle.status.toLowerCase() %>"><%= cycleLabel(e.cycle.status) %></span></td>
            <td class="num"><%= n(e.finalMcm) %></td>
            <td class="num"><%= closed ? n(e.actual) : (e.actual != null ? n(e.actual) : "<span class='muted'>In progress</span>") %></td>
            <td class="num"><%= closed ? n(cum) : "&mdash;" %></td>
            <td class="num"><%= closed ? n(remAfter) : "&mdash;" %></td>
          </tr>
        <% } %>
        </tbody>
      </table>
    </div>
  </section>
  <% } } %>

</main>

<script src="<%= ctx %>/js/theme.js"></script>
</body>
</html>
