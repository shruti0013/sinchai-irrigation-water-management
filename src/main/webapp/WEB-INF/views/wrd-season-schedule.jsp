<%@ page contentType="text/html;charset=UTF-8" %>
<%@ page import="java.math.BigDecimal,java.time.LocalDate,java.util.List,com.gis.db.DamDAO,com.gis.db.SeasonSchedule" %>
<%
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "releases";
    String csrf = (String) request.getAttribute("csrf");
    SeasonSchedule.Input preview = (SeasonSchedule.Input) request.getAttribute("preview");
    BigDecimal[][] plan = (BigDecimal[][]) request.getAttribute("plan");
    @SuppressWarnings("unchecked") List<DamDAO.Dam> dams = (List<DamDAO.Dam>) request.getAttribute("dams");
    @SuppressWarnings("unchecked") List<String[]> wuaOptions = (List<String[]>) request.getAttribute("wuaOptions");
    java.util.Map<String, String> names = new java.util.HashMap<>();
    if (wuaOptions != null) for (String[] wua : wuaOptions) names.put(wua[0], wua[1]);
    LocalDate today = LocalDate.now(SeasonSchedule.INDIA);
    String defaultSeason = today.getMonthValue() >= 10 || today.getMonthValue() <= 2 ? "Rabi"
            : today.getMonthValue() >= 6 ? "Kharif" : "Summer";
    int defaultYear = today.getYear() - (today.getMonthValue() <= 2 ? 1 : 0);
%>
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width,initial-scale=1">
  <title>Seasonal release schedule | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= ctx %>/js/teal-portal.js?v=latest-dam-plan-5"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <style>
    .schedule-grid { overflow:auto; margin-block:8px; border:1px solid var(--border); border-radius:6px; }
    #seasonGrid { min-width:1120px !important; table-layout:fixed; margin:0; }
    #seasonGrid :is(th,td) { white-space:nowrap !important; overflow-wrap:normal; text-align:right; padding:5px 6px; font-variant-numeric:tabular-nums; }
    #seasonGrid thead th { text-align:center; background:var(--portal-nav); color:#fff; }
    #seasonGrid thead th.schedule-week-heading { min-width:66px; white-space:nowrap; line-height:1.2; }
    #seasonGrid thead small { display:block; margin-top:2px; font-size:10px; line-height:1.15; font-weight:400; color:#e0efeb; }
    #seasonGrid :is(tbody,tfoot) th { text-align:left; }
    #seasonGrid tbody tr:nth-child(even) { background:var(--surface-2); }
    #seasonGrid tbody th { background:var(--surface); }
    #seasonGrid tfoot { background:var(--info-soft); font-weight:700; }
    #seasonGrid td.has-unmet { color:#b42318; font-weight:700; }
    #seasonGrid td.over-week-cap { color:#b42318; background:#fde8e7; font-weight:800; }
    #seasonGrid input { box-sizing:border-box; width:100%; min-width:0; padding:4px; border:1px solid var(--border-strong); border-radius:4px; background:var(--surface); color:var(--text); text-align:right; font:inherit; appearance:textfield; }
    #seasonGrid input::-webkit-inner-spin-button { appearance:none; }
    #seasonGrid input[data-edited] { border-color:var(--portal-gold); }
    .schedule-form { display:flex; align-items:end; flex-wrap:wrap; gap:10px; }
    .schedule-form label { display:grid; gap:4px; font-size:13px; font-weight:600; }
    .schedule-form :is(input,select) { min-height:34px; padding:4px 8px; border:1px solid var(--border-strong); border-radius:4px; background:var(--surface); color:var(--text); }
    .schedule-summary { display:flex; flex-wrap:wrap; gap:8px 22px; margin-block:8px; }
    .schedule-summary strong { display:block; }
    .schedule-feedback { min-height:1.3em; }
    .schedule-actions { display:flex; flex-wrap:wrap; gap:8px; align-items:center; }
  </style>
  <link rel="stylesheet" href="<%= ctx %>/css/wrd-workspace.css?v=6">
  <script defer src="<%= ctx %>/js/wrd-workspace.js?v=icons-small-20261201"></script>
</head>
<body data-wrd-view="plan" class="ent-page">
<%@ include file="/WEB-INF/partials/app-header.jspf" %>
<main class="ent-main">
  <header class="wrd-title"><h1>Release Cycles</h1>
    <form method="post" class="schedule-form" action="<%= ctx %>/wrd/season-schedule">
      <input type="hidden" name="csrf" value="<%= h(csrf) %>">
      <label>Season
        <select name="season" required>
          <% for (String season : SeasonSchedule.SEASONS) { %>
            <option <%= season.equals(preview == null ? defaultSeason : preview.season()) ? "selected" : "" %>><%= season %></option>
          <% } %>
        </select>
      </label>
      <label>Year
        <select name="year" required>
        <% for (int optionYear = today.getYear(); optionYear >= 2000; optionYear--) { %>
          <option value="<%= optionYear %>" <%= optionYear == (preview == null ? defaultYear : preview.year()) ? "selected" : "" %>><%= optionYear %></option>
        <% } %>
      </select>
      </label>
      <span class="schedule-fixed-reservoir">Reservoir 5110001</span>
      <button class="btn btn-primary" name="action" value="generate">Generate plan</button>
    </form>
<nav class="wrd-tabs" aria-label="Release views">
  <a href="<%= ctx %>/wrd/season-schedule">Plan</a>
  <a href="<%= ctx %>/wrd/calendar">Calendar</a>
  <a href="<%= ctx %>/wrd/release-charts">Charts</a>
</nav></header>

  <% if (request.getAttribute("error") != null) { %>
    <div class="ent-alert err" role="alert"><%= h(request.getAttribute("error")) %></div>
  <% } %>

  <% if (preview != null) { %>
  <% BigDecimal totalApprovedDemand = BigDecimal.ZERO;
     for (SeasonSchedule.Demand demand : preview.demands()) totalApprovedDemand = totalApprovedDemand.add(demand.amount());
     BigDecimal baselineWeeklyTarget = preview.weeks() > 0
         ? totalApprovedDemand.min(preview.available()).divide(BigDecimal.valueOf(preview.weeks()), 3, java.math.RoundingMode.HALF_UP)
         : BigDecimal.ZERO.setScale(3);
     BigDecimal highWeeklyCap = SeasonSchedule.highWeeklyCap(preview.available(), preview.weeks());
     String weeklyCapsData = String.join(",", SeasonSchedule.weeklyCaps(preview.available(), preview.weeks()).stream()
         .map(BigDecimal::toPlainString).toList()); %>
  <div class="ent-card wrd-plan-review">
    <div class="wrd-card-title"><h2><%= h(preview.season()) %> <%= preview.year() %> <span class="badge off">Draft</span></h2><div class="wrd-plan-actions"><div data-wrd-export="#seasonGrid"></div>
      <% if (!preview.demands().isEmpty() && plan != null) { %><button form="wrd-save-plan" class="btn btn-primary" name="action" value="save">Save schedule</button><% } %></div></div>

    <div class="schedule-summary">
      <div>Automatic release start <strong><%= preview.releaseStart() %></strong></div>
      <div>Season <strong><%= SeasonSchedule.start(preview.season(), preview.year()) %> &ndash; <%= SeasonSchedule.end(preview.season(), preview.year()) %></strong></div>
      <div>Available from latest dam reading <strong><%= preview.available().toPlainString() %> MCM</strong></div>
      <%--<div>Base weekly target (low) <strong><%= baselineWeeklyTarget.toPlainString() %> MCM</strong></div>
      <div>Weekly maximum (high cap) <strong><%= highWeeklyCap.toPlainString() %> MCM</strong></div>--%>
    </div>
    <p class="schedule-feedback">The base target is spread across the plan. If a week is skipped, water can move to later weeks only up to the weekly maximum; any amount that does not fit remains unmet.</p>
    <% if (!preview.notes().isEmpty()) { %>
      <details open><summary>Calendar and demand checks</summary><ul>
        <% for (String note : preview.notes()) { %><li><%= h(note) %></li><% } %>
      </ul></details>
    <% } %>
    <% if (preview.demands().isEmpty()) { %>
      <p>No eligible WRD-approved demand for this season and year.</p>
    <% } else if (plan != null) {
        LocalDate start = preview.releaseStart();
    %>
    <form id="wrd-save-plan" method="post" action="<%= ctx %>/wrd/season-schedule">
      <input type="hidden" name="csrf" value="<%= h(csrf) %>">
      <input type="hidden" name="previewToken" value="<%= h(request.getAttribute("previewToken")) %>">
      <div class="schedule-grid" tabindex="0" role="region" aria-label="Editable 12-week release plan">
        <table class="ent-table" id="seasonGrid" data-budget="<%= preview.available().toPlainString() %>" data-week-caps="<%= weeklyCapsData %>">
          <colgroup><col style="width:135px"><col style="width:85px"><col span="<%= preview.weeks() %>"><col span="2" style="width:76px"></colgroup>
          <thead><tr><th>WUA</th><th>Remaining approved<br>MCM</th>
            <% for (int week = 0; week < preview.weeks(); week++) { %>
              <th class="schedule-week-heading"><span>Week <%= week + 1 %></span><small><%= start.plusWeeks(week).format(java.time.format.DateTimeFormatter.ofPattern("dd MMM", java.util.Locale.ENGLISH)) %> &ndash; <%= preview.weekEnd(week).format(java.time.format.DateTimeFormatter.ofPattern("dd MMM", java.util.Locale.ENGLISH)) %></small></th>
            <% } %>
            <th>Planned</th><th>Unmet</th></tr></thead>
          <tbody>
            <% for (int row = 0; row < plan.length; row++) {
                SeasonSchedule.Demand demand = preview.demands().get(row); %>
              <tr data-approved="<%= demand.amount().toPlainString() %>">
                <th scope="row" title="<%= h(names.get(demand.code())) %>"><span class="muted"><%= h(demand.code()) %></span> <%= h(names.getOrDefault(demand.code(), "").replaceFirst("(?i)[ ]+Water User Association$", "")) %></th><td><%= demand.amount().toPlainString() %></td>
                <% for (int week = 0; week < preview.weeks(); week++) { %>
                  <td><input type="number" name="p<%= row %>_<%= week %>" min="0" step="0.001"
                    aria-label="WUA <%= h(demand.code()) %>, week <%= week + 1 %>, MCM"
                    value="<%= plan[row][week].toPlainString() %>"></td>
                <% } %>
                <td data-planned></td><td data-unmet></td>
              </tr>
            <% } %>
          </tbody>
          <tfoot><tr><th colspan="2">Weekly total</th>
            <% for (int week = 0; week < preview.weeks(); week++) { %><td data-week></td><% } %>
            <td id="seasonPlanned"></td><td id="seasonUnmet"></td>
          </tr></tfoot>
        </table>
      </div>
      <p id="scheduleFeedback" class="schedule-feedback" role="status"></p>
    </form>
    <script src="<%= ctx %>/js/season-schedule.js?v=weekly-cap-1"></script>
    <% } %>
  </div>
  <% } else { %>
    <p class="wrd-plan-empty">Choose a season and year, then select <strong>Generate plan</strong>.</p>
  <% } %>
  <section class="wrd-embedded-cycles">
    <p class="wrd-week-actual-hint">Open a saved week to enter actual releases for its WUAs. If actual release is below the schedule, the following weeks are recalculated for review.</p>
    <iframe src="<%= ctx %>/wrd/releases?view=saved&amp;embedded=1" title="Saved release cycles"></iframe>
  </section>
</main>
<script src="<%= ctx %>/js/theme.js"></script>
</body>
</html>
