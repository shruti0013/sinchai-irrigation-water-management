<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "releases";
    String chartJson = (String) request.getAttribute("chartJson");
    String cs = (String) request.getAttribute("chartSeason");
    Integer cy = (Integer) request.getAttribute("chartYear");
    @SuppressWarnings("unchecked") List<String[]> seasonYears = (List<String[]>) request.getAttribute("seasonYears");
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Release Charts | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/admin.css">
  <link rel="stylesheet" href="<%= ctx %>/css/release.css">
  <link rel="stylesheet" href="<%= ctx %>/css/release-charts.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/wrd-workspace.css?v=decision-layout-2">
  <script defer src="<%= ctx %>/js/wrd-workspace.js?v=icons-small-20261201"></script>
</head>
<body data-wrd-view="charts" class="ent-page" data-ctx="<%= ctx %>">
<%@ include file="/WEB-INF/partials/app-header.jspf" %>
<main class="ent-main rc-page">
  <header class="wrd-title"><h1>Release Cycles</h1><div class="wrd-header-controls">    <form method="get" action="<%= ctx %>/wrd/release-charts" class="rel-picker">
      <label class="muted">Season<select name="s" onchange="this.form.submit()">
        <% for (String seasonOption : List.of("Kharif", "Rabi", "Summer")) { %><option value="<%= seasonOption %>" <%= seasonOption.equals(cs) ? "selected" : "" %>><%= seasonOption %></option><% } %>
      </select></label>
      <label class="muted">Year<select name="y" onchange="this.form.submit()">
        <% for (int yearOption = 2027; yearOption >= 2000; yearOption--) { %><option value="<%= yearOption %>" <%= yearOption == cy ? "selected" : "" %>><%= yearOption %></option><% } %>
      </select></label>
    </form><button type="button" class="sc-export-icon sc-export-pdf rc-print-button" id="printReleaseCharts" title="Print all charts" aria-label="Print all charts"></button><div data-wrd-export="#chHist" class="rc-table-export"></div></div><nav class="wrd-tabs" aria-label="Release views">
  <a href="<%= ctx %>/wrd/season-schedule">Plan</a>
  <a href="<%= ctx %>/wrd/calendar">Calendar</a>
  <a href="<%= ctx %>/wrd/release-charts">Charts</a>
</nav></header>


  <% if (seasonYears == null || seasonYears.isEmpty()) { %>
  <section class="ent-card"><p class="ent-empty">No release cycles exist yet, so there is nothing to chart.</p></section>
  <% } else { %>



  <section class="wrd-kpis">
    
    <div class="rc-counts" id="rcCounts"></div>
  </section>

  <div class="wrd-charts-grid" id="wrdChartsPrintable">
  <section class="ent-card"><h2>Planned and released by cycle (MCM)</h2><div id="wrdWeekly"></div></section>
  <!-- 2. Per WUA: approved, released, remaining and % in one chart -->
  <section class="ent-card">
    <h2>Approved water by WUA</h2>
    <div class="rc-legend"><span><i class="sw sw-rel"></i>Released</span><span><i class="sw sw-rem"></i>Remaining</span></div>
    <div id="chWua"></div>
  </section>

  <!-- 3. Per cycle -->
  <section class="ent-card">
    <h2>Every cycle compared (MCM)</h2>
    <div id="chCycle"></div>
  </section>

  <!-- 4. History matrix -->
  <section class="ent-card">
    <div class="wrd-card-title"><h2>Water released to each WUA, by cycle (MCM)</h2></div>
    <div class="ent-tablewrap"><table class="ent-table rc-hist" id="chHist"></table></div>
  </section>
  </div>
  <% } %>
</main>
<script type="application/json" id="rcData"><%= chartJson == null ? "{\"cycles\":[],\"wuas\":[]}" : chartJson %></script>
<script src="<%= ctx %>/js/release-charts.js?v=clean-1"></script>
</body>
</html>
