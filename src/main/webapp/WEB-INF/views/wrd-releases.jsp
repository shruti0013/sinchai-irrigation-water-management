<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, java.math.BigDecimal, com.gis.db.ReleaseDAO, com.gis.db.ReleaseDAO.Cycle, com.gis.db.ReleaseDAO.Entry, com.gis.db.ReleaseDAO.Track" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "releases";

    @SuppressWarnings("unchecked") List<Cycle> cycles = (List<Cycle>) request.getAttribute("cycles");
    @SuppressWarnings("unchecked") List<String[]> seasonYears = (List<String[]>) request.getAttribute("seasonYears");
    @SuppressWarnings("unchecked") List<Cycle> trackCycles = (List<Cycle>) request.getAttribute("trackCycles");
    @SuppressWarnings("unchecked") List<Track> tracking = (List<Track>) request.getAttribute("tracking");
    String trackSeason = (String) request.getAttribute("trackSeason");
    Integer trackYear = (Integer) request.getAttribute("trackYear");
    String flashOk = (String) request.getAttribute("flashOk");
    String flashErr = (String) request.getAttribute("flashErr");

%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Release Cycles | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/admin.css">
  <link rel="stylesheet" href="<%= ctx %>/css/release.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=tracking-toolbar-20261202b">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=tracking-toolbar-20261202"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/wrd-workspace.css?v=8">
  <script defer src="<%= ctx %>/js/wrd-workspace.js?v=icons-small-20261201"></script>
</head>
<body data-wrd-view="saved" class="ent-page" data-ctx="<%= ctx %>">

<%@ include file="/WEB-INF/partials/release-util.jspf" %>
<%@ include file="/WEB-INF/partials/app-header.jspf" %>

<main class="ent-main">

  <header class="wrd-title"><h1>Saved release cycles</h1><nav class="wrd-tabs" aria-label="Release views">
  <a href="<%= ctx %>/wrd/season-schedule">Plan</a>
  <a href="<%= ctx %>/wrd/calendar">Calendar</a>
  <a href="<%= ctx %>/wrd/release-charts">Charts</a>
</nav></header>


  <% if (flashOk != null) { %><div class="ent-alert ok" role="status"><%= h(flashOk) %></div><% } %>
  <% if (flashErr != null) { %><div class="ent-alert err" role="alert"><%= h(flashErr) %></div><% } %>

  <% BigDecimal seasonApproved = BigDecimal.ZERO, seasonReleased = BigDecimal.ZERO, seasonUnmet = BigDecimal.ZERO;
     if (tracking != null) for (Track t : tracking) {
       seasonApproved = seasonApproved.add(t.accepted);
       seasonReleased = seasonReleased.add(t.releasedClosed());
       seasonUnmet = seasonUnmet.add(t.remaining());
     } %>
  <div class="season-demand-summary" role="status">
    <strong><%= h(trackSeason) %> <%= trackYear %> demand:</strong>
    Approved <b><%= n(seasonApproved) %> MCM</b> &middot;
    Released <b><%= n(seasonReleased) %> MCM</b> &middot;
    Unmet <b><%= n(seasonUnmet) %> MCM</b>.
    <strong><%= seasonUnmet.signum() == 0 ? "All approved demand is met." : "Demand remains unmet." %></strong>
    See WUA-wise tracking for the per-WUA breakdown.
  </div>

<section class="ent-card" data-saved-panel="all">
    <div class="wrd-card-title"><h2>Saved release cycles</h2><div class="wrd-tabs" data-saved-tabs></div><div data-wrd-export="#wrdSaved"></div></div>
    <div class="ent-tablewrap">
      <table data-portal-records class="ent-table" id="wrdSaved">
        <thead><tr><th>ID</th><th>Cycle</th><th class="wrd-filter-only">Season</th><th class="wrd-filter-only">Year</th><th>Period</th><th class="num" style="text-align:right">Available (MCM)</th>
          <th class="num" style="text-align:right">Scheduled (MCM)</th><th class="num" style="text-align:right">Actual (MCM)</th>
          <th>Status</th></tr></thead>
        <tbody>
        <% if (cycles.isEmpty()) { %><tr><td colspan="9" class="ent-empty">No release cycles yet.</td></tr><% } %>
        <% for (Cycle c : cycles) {
             boolean showActual = ReleaseDAO.CLOSED.equals(c.status) || ReleaseDAO.CONFIRMED.equals(c.status); %>
          <tr class="row-link" tabindex="0" data-href="<%= ctx %>/wrd/release-cycle?id=<%= c.cycleId %>" title="Open cycle">
            <td class="code">#<%= c.cycleId %></td>
            <td style="white-space:nowrap"><strong><%= h(c.season) %> <%= c.seasonYear %></strong> &middot; Cycle <%= c.cycleNumber %></td>
            <td class="wrd-filter-only" data-no-export><%= h(c.season) %></td><td class="wrd-filter-only" data-no-export><%= c.seasonYear %></td>
            <td style="white-space:nowrap"><%= c.startDate %> &rarr; <%= c.endDate %></td>
            <td class="num"><%= n(c.available) %></td>
            <td class="num"><%= n(c.totalProposed) %></td>
            <td class="num"><%= showActual ? n(c.totalActual) : "&mdash;" %></td>
            <td><span class="badge c-<%= c.status.toLowerCase() %>"><%= cycleLabel(c.status) %></span></td>
          </tr>
        <% } %>
        </tbody>
      </table>
    </div>
  </section>
  <!-- WUA-WISE TRACKING -->
  <% if (trackSeason != null && trackYear != null) { %>
  <section class="ent-card" data-saved-panel="tracking">
    <div class="wrd-card-title wrd-tracking-head">
      <div class="wrd-tracking-title"><h2>WUA-wise release tracking</h2><div class="wrd-tabs" data-saved-tabs></div></div>
      <div class="wrd-tracking-tools">
        <input type="search" data-track-filter="search" aria-label="Search WUA tracking" placeholder="Search WUA or code">
        <select data-track-filter="wua" aria-label="Filter tracking by WUA">
          <option value="">All WUAs</option>
          <% for (String[] option : List.of(new String[]{"01","Krushi Vikas"}, new String[]{"02","Wagdhara"}, new String[]{"03","Chandkapur"}, new String[]{"04","Devnagar"}, new String[]{"05","Gangajal"}, new String[]{"06","Shivganga"}, new String[]{"07","Kamdhenu"}, new String[]{"08","Vainganga"}, new String[]{"09","Whagoba WUA"})) { %>
            <option value="<%= option[0] %>"><%= h(option[1]) %></option>
          <% } %>
        </select>
        <form method="get" action="<%= ctx %>/wrd/releases" class="wrd-tracking-period">
          <select name="s" aria-label="Tracking season" title="Season" onchange="this.form.submit()">
            <% for (String seasonOption : List.of("Kharif", "Rabi", "Summer")) { %>
              <option value="<%= seasonOption %>" <%= seasonOption.equals(trackSeason) ? "selected" : "" %>><%= seasonOption %></option>
            <% } %>
          </select>
          <select name="y" aria-label="Tracking year" title="Year" onchange="this.form.submit()">
            <% for (int yearOption = 2027; yearOption >= 2000; yearOption--) { %>
              <option value="<%= yearOption %>" <%= yearOption == trackYear ? "selected" : "" %>><%= yearOption %></option>
            <% } %>
          </select>
          <input type="hidden" name="view" value="saved">
          <input type="hidden" name="embedded" value="1">
        </form>
        <select data-track-filter="status" aria-label="Filter tracking by status">
          <option value="">All statuses</option><option>Pending</option><option>Partial</option><option>Fulfilled</option>
        </select>
        <div data-wrd-export="#wrdTracking"></div>
      </div>
    </div>

    <div class="ent-tablewrap">
      <table data-portal-records class="ent-table" id="wrdTracking">
        <thead><tr><th>WUA</th><th class="num" style="text-align:right">Accepted (MCM)</th>
          <% for (Cycle c : trackCycles) { %><th class="num" style="text-align:right">Cycle <%= c.cycleNumber %><br><span class="muted"><%= cycleLabel(c.status) %></span></th><% } %>
          <th class="num" style="text-align:right">Cumulative release</th><th class="num" style="text-align:right">Remaining (MCM)</th></tr></thead>
        <tbody>
        <% if (tracking == null || tracking.isEmpty()) { %><tr><td colspan="<%= 4 + trackCycles.size() %>" class="ent-empty">No WUA data for this season.</td></tr><% } else {
             BigDecimal tAcc = BigDecimal.ZERO, tRel = BigDecimal.ZERO, tRem = BigDecimal.ZERO;
             for (Track t : tracking) {
               BigDecimal rel = t.releasedClosed(); BigDecimal rem = t.remaining();
               tAcc = tAcc.add(t.accepted); tRel = tRel.add(rel); tRem = tRem.add(rem); %>
          <tr data-wua-code="<%= h(t.wuaCode) %>" data-track-status="<%= rem.signum() <= 0 ? "Fulfilled" : rel.signum() > 0 ? "Partial" : "Pending" %>">
            <td><strong><%= h(t.wuaName) %></strong> <span class="code">(<%= h(t.wuaCode) %>)</span></td>
            <td class="num"><%= n(t.accepted) %></td>
            <% for (Cycle c : trackCycles) { Entry e = t.byCycle.get(c.cycleNumber); %>
              <td class="num"><% if (e == null) { %>&mdash;<% } else if (e.actual != null) { %><%= n(e.actual) %><% } else { %><em class="muted" title="Scheduled"><%= n(e.finalMcm) %></em><% } %></td>
            <% } %>
            <td class="num"><%= n(rel) %></td>
            <td class="num"><strong><%= n(rem) %></strong></td>
          </tr>
        <% } %>
          <tr class="rel-total-row" data-no-page="true"><td>Total</td><td class="num"><%= n(tAcc) %></td>
            <% for (Cycle c : trackCycles) { %><td></td><% } %>
            <td class="num"><%= n(tRel) %></td><td class="num"><%= n(tRem) %></td></tr>
        <% } %>
        </tbody>
      </table>
    </div>
  </section>
  <% } %>

</main>

<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/rowlink.js"></script>
<script src="<%= ctx %>/js/release.js?v=workspace-fit-1"></script>
</body>
</html>
