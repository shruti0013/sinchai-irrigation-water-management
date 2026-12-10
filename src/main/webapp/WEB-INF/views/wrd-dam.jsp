<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, java.math.BigDecimal, com.gis.db.DamDAO.Dam, com.gis.db.DamDAO.Observation" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "workspace";

    @SuppressWarnings("unchecked") List<Dam> dams = (List<Dam>) request.getAttribute("dams");
    Dam dam = (Dam) request.getAttribute("dam");
    Observation latest = (Observation) request.getAttribute("latest");
    @SuppressWarnings("unchecked") List<Observation> series = (List<Observation>) request.getAttribute("series");
    @SuppressWarnings("unchecked") List<Observation> recent = (List<Observation>) request.getAttribute("recent");
    Integer obsCount = (Integer) request.getAttribute("obsCount");
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Workspace | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/admin.css">
  <link rel="stylesheet" href="<%= ctx %>/css/release.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/workspace.css?v=workspace-fit-1">
  <script defer src="<%= ctx %>/js/workspace.js?v=workspace-fit-1"></script>
</head>
<body class="ent-page" data-ctx="<%= ctx %>">

<%@ include file="/WEB-INF/partials/release-util.jspf" %>
<%@ include file="/WEB-INF/partials/app-header.jspf" %>

<main class="ent-main workspace">
  <div class="workspace-heading"><h1>Workspace</h1>
    <% if (dam != null && dams.size() == 1) { %><span>· <%= h(dam.label()) %></span><% } %>
  </div>
  <% if (dam == null || latest == null || Boolean.TRUE.equals(request.getAttribute("damUnavailable"))) { %>
    <section class="ent-card"><p>Reservoir readings are currently unavailable.</p></section>
  <% } else {
    java.time.LocalDateTime updated = latest.obsTime.toLocalDateTime();
    BigDecimal grossPct = dam.grossCapacity == null || dam.grossCapacity.signum() <= 0 || latest.gross == null ? null
            : latest.gross.multiply(BigDecimal.valueOf(100)).divide(dam.grossCapacity, 2, java.math.RoundingMode.HALF_UP);
    BigDecimal diff = latest.livePct == null || latest.prevPct == null ? null : latest.livePct.subtract(latest.prevPct);
  %>
  <div class="workspace-kpis">
    <div><span>Last updated</span><strong><%= updated.format(java.time.format.DateTimeFormatter.ofPattern("dd-MM-yyyy")) %></strong> <small><%= updated.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")) %></small></div>
    <div><span>Reservoir level</span><strong><%= n2(latest.level) %></strong> <small>m</small></div>
    <div class="workspace-live"><span>Live storage</span><strong><%= n2(latest.live) %></strong> <small>MCM</small></div>
    <div><span>Gross storage</span><strong><%= n2(latest.gross) %></strong> <small>MCM</small></div>
    <div><span>Live storage %</span><strong><%= n1(latest.livePct) %></strong> <small>%</small></div>
    <div><span>Gross storage %</span><strong><%= n2(grossPct) %></strong> <small>%</small></div>
  </div>
  <div class="workspace-trend">
  <section class="ent-card">
    <div class="rel-chart-head">
      <form method="get" action="<%= ctx %>/dashboard.jsp" class="workspace-filters">
        <h2>Storage trend</h2>
        <% if (dams.size() > 1) { %>
          <select name="dam" aria-label="Reservoir">
            <% for (Dam d : dams) { %>
              <option value="<%= h(d.damId) %>" <%= d.damId.equals(dam.damId) ? "selected" : "" %>><%= h(d.label()) %></option>
            <% } %>
          </select>
        <% } else { %><input type="hidden" name="dam" value="<%= h(dam.damId) %>"><% } %>
        <input name="date" type="date" aria-label="Trend date" value="<%= h(request.getAttribute("trendDate")) %>">
        <select name="period" aria-label="Trend period">
          <% String[] keys = {"latest", "hour", "day", "month", "year"};
             String[] labels = {"Latest readings", "Hourly by date", "Daily by month", "Monthly by year", "Annual readings"};
             for (int i = 0; i < keys.length; i++) { %>
            <option value="<%= keys[i] %>" <%= keys[i].equals(request.getAttribute("trendPeriod")) ? "selected" : "" %>><%= labels[i] %></option>
          <% } %>
        </select>
        <noscript><button type="submit">Apply</button></noscript>
      </form>
      <div class="rel-tabs" role="tablist">
        <button type="button" class="rel-tab active" data-metric="pct">Live storage %</button>
        <button type="button" class="rel-tab" data-metric="live">Live storage (MCM)</button>
        <button type="button" class="rel-tab" data-metric="level">Reservoir level (m)</button>
      </div>
    </div>
    <% if (series != null && !series.isEmpty()) { %>
    <div id="damChart" class="rel-chart" aria-label="Storage trend chart"></div>
    <div class="rel-legend"><span class="k-now"></span> This year <span class="k-prev"></span> Previous year</div>
    <p class="muted" style="margin:6px 0 0;font-size:13px">A break in the line means no reading was stored for that time.</p>

    <script type="application/json" id="damData">{"pts":[
<% for (int i = 0; i < series.size(); i++) { Observation o = series.get(i); %>["<%= o.obsTime.toString().substring(0, 16) %>",<%= o.level %>,<%= o.live %>,<%= o.livePct %>,<%= o.prevLive %>,<%= o.prevPct %>]<%= i < series.size() - 1 ? "," : "" %>
<% } %>]}</script>
    <% } else { %><p>No readings for this period.</p><% } %>
  </section>
  <section class="ent-card workspace-comparison">
    <h2>Previous year vs this year</h2>
    <dl>
      <div><dt>This year live storage</dt><dd><%= n2(latest.live) %> MCM</dd></div>
      <div><dt>Previous-year live storage</dt><dd><%= n2(latest.prevLive) %> MCM</dd></div>
      <div><dt>Previous-year live %</dt><dd><%= n1(latest.prevPct) %>%</dd></div>
      <div><dt>Change</dt><dd><%= diff != null && diff.signum() > 0 ? "+" : "" %><%= n1(diff) %> % points</dd></div>
    </dl>
    <div class="workspace-meter" aria-hidden="true"><i style="width:<%= pctOf(latest.live, dam.liveCapacity) %>%"></i><b style="left:<%= pctOf(latest.prevLive, dam.liveCapacity) %>%"></b></div>
    <div class="workspace-meter-label"><span>This year <%= n1(latest.livePct) %>%</span><span>Last year <%= n1(latest.prevPct) %>%</span></div>
  </section>
  </div>

  <section class="ent-card workspace-readings">
    <div class="workspace-readings-head">
      <h2>Recent readings <small>· <%= recent == null ? 0 : recent.size() %> readings</small></h2>
      <div class="workspace-filters">
        <input id="readingSearch" type="search" aria-label="Search readings" placeholder="Search">
        <select id="readingPageSize" aria-label="Readings per page"><option value="5">5 per page</option><option value="10" selected>10 per page</option><option value="20">20 per page</option><option value="30">30 per page</option></select>
        <button id="toggleReadings" type="button" aria-expanded="true" aria-controls="readingPanel">Hide readings</button>
      </div>
    </div>
    <div id="readingPanel">
    <div class="ent-tablewrap">
      <table id="workspaceReadingTable" class="ent-table">
        <thead><tr><th>Dam ID</th><th>Date / time</th><th class="num" style="text-align:right">Level (m)</th><th class="num" style="text-align:right">Live (MCM)</th>
          <th class="num" style="text-align:right">Gross (MCM)</th><th class="num" style="text-align:right">Live %</th>
          <th class="num" style="text-align:right">Prev. year live (MCM)</th><th class="num" style="text-align:right">Prev. year %</th></tr></thead>
        <tbody>
        <% if (recent == null || recent.isEmpty()) { %><tr><td colspan="8" class="ent-empty">No readings yet.</td></tr><% } else { for (Observation o : recent) { %>
          <tr>
            <td><%= h(o.damId) %></td>
            <td><%= o.obsTime.toString().substring(0, 19) %></td>
            <td class="num"><%= n2(o.level) %></td>
            <td class="num"><%= n2(o.live) %></td>
            <td class="num"><%= n2(o.gross) %></td>
            <td class="num"><%= n2(o.livePct) %></td>
            <td class="num"><%= n2(o.prevLive) %></td>
            <td class="num"><%= n2(o.prevPct) %></td>
          </tr>
        <% } } %>
        </tbody>
      </table>
    </div>
    <div class="workspace-pagination">
      <button id="previousReadingPage" type="button" aria-label="Previous page">←</button>
      <span id="readingPageStatus" role="status"></span>
      <button id="nextReadingPage" type="button" aria-label="Next page">→</button>
    </div>
    </div>
  </section>

  <% } %>

</main>

<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/release.js?v=workspace-fit-1"></script>
</body>
</html>
