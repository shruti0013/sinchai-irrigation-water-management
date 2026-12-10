<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "releases";
    String calendarJson = (String) request.getAttribute("calendarJson");
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Release Calendar | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/admin.css">
  <link rel="stylesheet" href="<%= ctx %>/css/release.css">
  <link rel="stylesheet" href="<%= ctx %>/css/calendar.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/wrd-workspace.css?v=decision-layout-2">
  <script defer src="<%= ctx %>/js/wrd-workspace.js?v=icons-small-20261201"></script>
</head>
<body data-wrd-view="calendar" class="ent-page" data-ctx="<%= ctx %>">

<%@ include file="/WEB-INF/partials/app-header.jspf" %>

<main class="ent-main">

  <header class="wrd-title"><h1>Release Cycles</h1><div class="wrd-header-controls">      <div class="cal-nav">
        <button type="button" class="btn btn-ghost btn-sm" id="calPrev" aria-label="Previous month">&larr;</button>
        <strong id="calTitle"></strong>
        <button type="button" class="btn btn-ghost btn-sm" id="calNext" aria-label="Next month">&rarr;</button>
        <button type="button" class="btn btn-ghost btn-sm" id="calToday">Today</button>
      </div>
      <div class="wrd-cal-filters">
        <select id="calSeason" aria-label="Filter calendar by season"><option value="">All seasons</option><option>Kharif</option><option>Rabi</option><option>Summer</option></select>
        <select id="calWua" aria-label="Filter calendar by WUA"><option value="">All WUAs</option><option value="01">Krushi Vikas (01)</option><option value="02">Wagdhara (02)</option><option value="03">Chandkapur (03)</option><option value="04">Devnagar (04)</option><option value="05">Gangajal (05)</option><option value="06">Shivganga (06)</option><option value="07">Kamdhenu (07)</option><option value="08">Vainganga (08)</option><option value="09">Whagoba WUA (09)</option></select>
      </div>
</div><nav class="wrd-tabs" aria-label="Release views">
  <a href="<%= ctx %>/wrd/season-schedule">Plan</a>
  <a href="<%= ctx %>/wrd/calendar">Calendar</a>
  <a href="<%= ctx %>/wrd/release-charts">Charts</a>
</nav></header>


  <div class="wrd-split wrd-calendar-layout">
  <section class="ent-card">
    <div class="cal-bar">
      <div class="cal-legend">
        <span><i class="st-draft"></i>Draft</span>
        <span><i class="st-schedule_generated"></i>Schedule generated</span>
        <span><i class="st-confirmed"></i>Confirmed</span>
        <span><i class="st-closed"></i>Closed</span>
      </div>
    </div>

    <div class="cal-grid" id="calGrid" role="group" aria-label="Release calendar"></div>
    <p class="muted" id="calEmpty" hidden>No release cycles have been created yet.</p>
  </section>

  <section class="ent-card" id="calDetail" hidden>
    <div class="rel-chart-head">
      <h2 id="calDTitle"></h2>
      <a class="btn btn-ghost btn-sm" id="calDOpen" href="#">Open cycle</a>
    </div>
    <p id="calDMeta" class="muted"></p>

    <section class="ent-stats wrd-calendar-totals">
      <div class="ent-stat"><span>Available water</span><strong><span id="cdAvail">0</span> <small>MCM</small></strong></div>
      <div class="ent-stat"><span>Scheduled</span><strong><span id="cdSched">0</span> <small>MCM</small></strong></div>
      <div class="ent-stat"><span>Actual released</span><strong><span id="cdAct">&mdash;</span> <small id="cdActU"></small></strong></div>
      <div class="ent-stat"><span>Status</span><strong id="cdStatus"></strong></div>
    </section>

    <div class="wrd-card-title"><strong>Participating WUAs</strong><div data-wrd-export="#wrdCalendarDetail"></div></div>
    <div class="ent-tablewrap">
      <table class="ent-table" id="wrdCalendarDetail">
        <thead><tr><th>Participating WUA</th>
          <th class="num" style="text-align:right">Scheduled (MCM)</th>
          <th class="num" style="text-align:right">Actual (MCM)</th></tr></thead>
        <tbody id="calDRows"></tbody>
      </table>
    </div>
  </section>

</div>
</main>

<script type="application/json" id="calData"><%= calendarJson == null ? "[]" : calendarJson %></script>
<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/calendar.js"></script>
</body>
</html>
