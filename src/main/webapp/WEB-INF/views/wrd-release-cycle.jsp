<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, java.math.BigDecimal, com.gis.db.ReleaseDAO, com.gis.db.ReleaseDAO.Cycle, com.gis.db.ReleaseDAO.Entry" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "releases";

    Cycle c = (Cycle) request.getAttribute("cycle");
    @SuppressWarnings("unchecked") List<Entry> entries = (List<Entry>) request.getAttribute("entries");
    String csrf = (String) request.getAttribute("csrf");
    @SuppressWarnings("unchecked") java.util.Map<String, ReleaseDAO.ReqInfo> reqInfo = (java.util.Map<String, ReleaseDAO.ReqInfo>) request.getAttribute("reqCounts");
    @SuppressWarnings("unchecked") List<ReleaseDAO.HistoryRow> history = (List<ReleaseDAO.HistoryRow>) request.getAttribute("history");
    @SuppressWarnings("unchecked") List<ReleaseDAO.ActualLog> actualLog = (List<ReleaseDAO.ActualLog>) request.getAttribute("actualLog");
    @SuppressWarnings("unchecked") java.util.Map<String, BigDecimal> entitlements = (java.util.Map<String, BigDecimal>) request.getAttribute("entitlements");
    if (entitlements == null) { entitlements = new java.util.HashMap<>(); }
    String flashOk = (String) request.getAttribute("flashOk");
    String flashErr = (String) request.getAttribute("flashErr");

    boolean isDraft = ReleaseDAO.DRAFT.equals(c.status);
    boolean isGen = ReleaseDAO.GENERATED.equals(c.status);
    boolean isConf = ReleaseDAO.CONFIRMED.equals(c.status);
    boolean isClosed = ReleaseDAO.CLOSED.equals(c.status);
    boolean isCancelled = ReleaseDAO.CANCELLED.equals(c.status);
    boolean isSeasonalCycle = c.remarks != null && (c.remarks.startsWith("Seasonal plan, week ")
            || c.remarks.startsWith("Seasonal extension, week "));
    boolean canExtendSeason = Boolean.TRUE.equals(request.getAttribute("canExtendSeason"));
    boolean canReopenClosed = false;
    try { canReopenClosed = ReleaseDAO.canReopen(c); } catch (Exception ex) { /* button simply not shown */ }
    boolean editProposed = isDraft;          // the schedule can only be edited while Draft

    BigDecimal sAcc = BigDecimal.ZERO, sPrev = BigDecimal.ZERO, sRem = BigDecimal.ZERO, sProp = BigDecimal.ZERO, sFin = BigDecimal.ZERO, sExp = BigDecimal.ZERO, sAct = BigDecimal.ZERO;
    for (Entry e : entries) {
        sAcc = sAcc.add(e.accepted); sPrev = sPrev.add(e.previous); sRem = sRem.add(e.remainingBefore);
        sProp = sProp.add(e.proposed); sFin = sFin.add(e.finalMcm); if (e.actual != null) sAct = sAct.add(e.actual);
        sExp = sExp.add(expectedAfter(e));
    }
    BigDecimal selRem = BigDecimal.ZERO; int selCount = 0;
    for (Entry e : entries) { if (e.selected && e.remainingBefore.signum() > 0) { selRem = selRem.add(e.remainingBefore); selCount++; } }
    BigDecimal toAlloc = c.available.min(selRem);
    BigDecimal unalloc = c.available.subtract(toAlloc);
    String[] steps = { "DRAFT", "SCHEDULE_GENERATED", "CONFIRMED", "CLOSED" };
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title><%= h(c.title()) %> | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/admin.css">
  <link rel="stylesheet" href="<%= ctx %>/css/release.css?v=cycle-headers-actual-default-1">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
</head>
<body class="ent-page" data-ctx="<%= ctx %>">

<%@ include file="/WEB-INF/partials/release-util.jspf" %>
<%!
    /** Remaining requirement after this cycle: the recorded actual release if there is one, otherwise the final schedule. */
    static java.math.BigDecimal expectedAfter(com.gis.db.ReleaseDAO.Entry e) {
        java.math.BigDecimal used = e.actual != null ? e.actual : e.finalMcm;
        java.math.BigDecimal r = e.remainingBefore.subtract(used);
        return r.signum() < 0 ? java.math.BigDecimal.ZERO : r;
    }
%>
<%@ include file="/WEB-INF/partials/app-header.jspf" %>

<main class="ent-main">

  <section class="ent-head">
    <div>
      <a class="rel-back" href="<%= ctx %>/wrd/season-schedule">&larr; All release cycles</a>
      <h1><%= h(c.season) %> <%= c.seasonYear %> &middot; Release cycle <%= c.cycleNumber %></h1>
      <p>ID #<%= c.cycleId %> &middot; <%= c.startDate %> &rarr; <%= c.endDate %><% if (c.remarks != null && !c.remarks.isEmpty()) { %> &middot; <%= h(c.remarks) %><% } %></p>
    </div>
  </section>

  <% if (flashOk != null) { %><div class="ent-alert ok" role="status"><%= h(flashOk) %></div><% } %>
  <% if (flashErr != null) { %><div class="ent-alert err" role="alert"><%= h(flashErr) %></div><% } %>

  <!-- status -->
  <ol class="rel-steps">
    <% int cur = 0; for (int i = 0; i < steps.length; i++) { if (steps[i].equals(c.status)) cur = i; }
       for (int i = 0; i < steps.length; i++) { %>
      <li class="<%= i < cur ? "done" : (i == cur ? "now" : "") %>"><span><%= i + 1 %></span><%= cycleLabel(steps[i]) %></li>
    <% } %>
  </ol>

  <section class="ent-stats">
    <div class="ent-stat"><span>Available for release</span><strong><%= n(c.available) %> <small>MCM</small></strong></div>
    <div class="ent-stat"><span>Final scheduled</span><strong><%= n(sFin) %> <small>MCM</small></strong></div>
    <div class="ent-stat"><span>Actual released</span><strong><%= isConf || isClosed ? n(sAct) : "&mdash;" %> <small><%= isConf || isClosed ? "MCM" : "" %></small></strong></div>
  </section>

  <% if (isClosed) { %><div class="ent-alert ok" role="status">This cycle is closed. All figures are read-only.</div><% } %>
  <% if (isCancelled) { %><div class="ent-alert err" role="status">This cycle was cancelled. It is read-only and is not counted in any cumulative release figure.</div><% } %>

  <!-- WUA TABLE -->
  <% if (isDraft) { %>
  <!-- EDIT CYCLE (Draft only) - posts to the existing "update" action -->
  <section class="ent-card">
    <h2>Edit cycle</h2>
    <form method="post" action="<%= ctx %>/wrd/release-cycle" autocomplete="off" novalidate>
      <input type="hidden" name="csrf" value="<%= h(csrf) %>">
      <input type="hidden" name="id" value="<%= c.cycleId %>">
      <input type="hidden" name="action" value="update">
      <input type="hidden" name="damId" value="<%= h(c.damId == null ? "" : c.damId) %>">
      <div class="ent-grid">
        <div class="ent-field"><label for="editStart">Start date</label>
          <input class="ent-input" id="editStart" name="startDate" type="date" value="<%= c.startDate %>"></div>
        <div class="ent-field"><label for="editEnd">End date</label>
          <input class="ent-input" id="editEnd" name="endDate" type="date" value="<%= c.endDate %>"></div>
        <div class="ent-field"><label for="editAvailable">Water available for release (MCM)</label>
          <input class="ent-input" id="editAvailable" name="available" type="number" step="0.001" value="<%= c.available.toPlainString() %>"></div>
        <div class="ent-field" style="grid-column:1/-1"><label for="editRemarks">Remarks</label>
          <input class="ent-input" id="editRemarks" name="remarks" maxlength="500" value="<%= h(c.remarks == null ? "" : c.remarks) %>"></div>
      </div>
      <div class="ent-actions"><button type="submit" class="btn btn-primary">Save</button></div>
    </form>
  </section>
  <% } %>

  <section class="ent-card">
    <div class="rel-chart-head">
      <h2>WUA-wise release</h2>
      <% if (isDraft) { %>
      <form method="post" action="<%= ctx %>/wrd/release-cycle" style="margin:0">
        <input type="hidden" name="csrf" value="<%= h(csrf) %>"><input type="hidden" name="id" value="<%= c.cycleId %>">
        <input type="hidden" name="action" value="refresh">
        <button type="submit" class="btn btn-ghost btn-sm">Refresh WUA figures</button>
      </form>
      <% } %>
    </div>

    <% if (entries.isEmpty()) { %>
      <p class="ent-empty">No WUA has a WRD-approved water request for <%= h(c.season) %> <%= c.seasonYear %> yet.</p>
    <% } else { %>

    <form method="post" action="<%= ctx %>/wrd/release-cycle" id="scheduleForm" autocomplete="off">
      <input type="hidden" name="csrf" value="<%= h(csrf) %>">
      <input type="hidden" name="id" value="<%= c.cycleId %>">
      <% if (isDraft) { %><input type="hidden" name="selForm" value="1"><% } %>
      <% if (isConf || isGen) { %><input type="hidden" name="actualSelectionForm" value="1"><% } %>

      <div class="rel-calc" id="relCalc" data-available="<%= c.available.toPlainString() %>" data-live="<%= isDraft ? "1" : "0" %>">
        <div><span>Selected WUAs</span><strong id="calcCount"><%= selCount %></strong></div>
        <div><span>Remaining requirement of selected WUAs</span><strong><span id="calcRem"><%= n(selRem) %></span> <small>MCM</small></strong></div>
        <div><span>Water available for this cycle</span><strong><%= n(c.available) %> <small>MCM</small></strong></div>
        <div class="hl"><span>Water to allocate <small>(smaller of the two)</small></span><strong><span id="calcAlloc"><%= n(toAlloc) %></span> <small>MCM</small></strong></div>
        <div><span>Stays unallocated</span><strong><span id="calcLeft"><%= n(unalloc) %></span> <small>MCM</small></strong></div>
      </div>

      <% if (editProposed || isConf) { %>
      <div class="rel-total" id="relTotal" data-available="<%= c.available.toPlainString() %>" data-mode="<%= editProposed ? "proposed" : "actual" %>">
        <span><b id="relSum">0</b> of <b><%= n(c.available) %></b> MCM <%= editProposed ? "scheduled" : "released" %></span>
        <span id="relLeft"></span>
        <div class="rel-bar"><i id="relBar" style="width:0%"></i></div>
      </div>
      <% } %>

      <div class="ent-tablewrap">
        <table class="ent-table rel-table">
          <thead><tr>
            <th><%= (isConf || isGen) ? "Release this week" : "Selected" %></th>
            <th>WUA</th>
            <th class="num" style="text-align:right">Entitlement<br><small>MCM</small></th>
            <th class="num" style="text-align:right">Approved<br><small>MCM</small></th>
            <th class="num" style="text-align:right">Actual released till date<br><small>earlier cycles, MCM</small></th>
            <th class="num" style="text-align:right">Remaining<br><small>approved &minus; actual, MCM</small></th>
            <th class="num" style="text-align:right">Proposed<br><small>system, MCM</small></th>
            <th class="num" style="text-align:right">Final scheduled<br><small>WRD, MCM</small></th>
            <th class="num" style="text-align:right">Expected remaining<br><small>after release, MCM</small></th>
            <th class="num" style="text-align:right">Actual released<br><small>recorded, MCM</small></th>
            <% if (isConf || isGen || isClosed) { %><th>Released on<br><small>date and time</small></th><th>Remarks</th><% } %>
            <th>Status</th></tr></thead>
          <tbody>
          <% for (Entry e : entries) { boolean fulfilled = e.remainingBefore.signum() == 0; %>
            <tr class="<%= fulfilled || !e.selected ? "is-off" : "" %>" data-remaining="<%= e.remainingBefore.toPlainString() %>">
              <td>
                <% if ((isConf || isGen) && !fulfilled) { %>
                  <label class="rel-sel"><input type="checkbox" class="actual-sel-chk" name="actualSel_<%= e.entryId %>" value="1" <%= e.selected ? "checked" : "" %>
                         aria-label="Release water to <%= h(e.wuaCode) %> this week"> <span><%= e.selected ? "Yes" : "No" %></span></label>
                <% } else if (isDraft && !fulfilled) { %>
                  <label class="rel-sel"><input type="checkbox" class="sel-chk" name="sel_<%= e.entryId %>" value="1" <%= e.selected ? "checked" : "" %>
                         aria-label="Include <%= h(e.wuaCode) %> in this cycle"> <span><%= e.selected ? "Yes" : "No" %></span></label>
                <% } else if (fulfilled) { %><span class="muted">&mdash;</span>
                <% } else { %><%= e.selected ? "Yes" : "No" %><% } %>
              </td>
              <td><strong><%= h(e.wuaName) %></strong> <span class="code">(<%= h(e.wuaCode) %>)</span></td>
              <td class="num"><%= entitlements.containsKey(e.wuaCode) ? n(entitlements.get(e.wuaCode)) : "&mdash;" %></td>
              <td class="num"><%= n(e.accepted) %><% if (entitlements.containsKey(e.wuaCode) && e.accepted.compareTo(entitlements.get(e.wuaCode)) > 0) { %><br><span class="rel-warn" style="font-size:12px">Above entitlement</span><% } %>
                <% if (isDraft) {
                     ReleaseDAO.ReqInfo ri = reqInfo == null ? null : reqInfo.get(e.wuaCode);
                     boolean stale = ri != null && ri.total != null && ri.total.compareTo(e.accepted) != 0; %>
                  <br><a class="muted" style="font-size:12px" href="<%= ctx %>/wrd/requests"><%= ri == null ? 0 : ri.count %> approved request(s)</a>
                  <% if (stale) { %><br><span class="rel-warn" style="font-size:12px">Approved quantity is now <%= n(ri.total) %> &ndash; press Refresh WUA figures</span><% } %>
                <% } %></td>
              <td class="num"><%= n(e.previous) %></td>
              <td class="num"><strong><%= n(e.remainingBefore) %></strong></td>
              <td class="num"><%= n(e.proposed) %></td>
              <td class="num">
                <% if (editProposed) { %>
                  <input class="rel-input" type="number" step="0.001" min="0" max="<%= e.remainingBefore.toPlainString() %>"
                         name="final_<%= e.entryId %>" value="<%= e.finalMcm.signum() == 0 ? "" : e.finalMcm.toPlainString() %>" placeholder="0" onfocus="this.select()" data-sum="proposed" <%= fulfilled || !e.selected ? "readonly" : "" %>
                         aria-label="Final scheduled release for <%= h(e.wuaCode) %>">
                <% } else { %><%= n(e.finalMcm) %><% } %>
              </td>
              <td class="num"><span class="exp"><%= n(expectedAfter(e)) %></span></td>
              <td class="num">
                <% if ((isConf || isGen) && !fulfilled) { %>
                  <input class="rel-input" type="number" step="0.001" min="0" max="<%= e.remainingBefore.toPlainString() %>"
                         name="actual_<%= e.entryId %>" value="<%= e.actual == null ? (e.finalMcm == null ? "" : e.finalMcm.toPlainString()) : e.actual.toPlainString() %>" data-sum="actual"
                         data-plan="<%= e.finalMcm == null ? "0" : e.finalMcm.toPlainString() %>" data-entry="<%= e.entryId %>"
                         placeholder="0" aria-label="Actual release for <%= h(e.wuaCode) %>">
                  <small class="actual-feedback" aria-live="polite"></small>
                <% } else if (isClosed || isConf) { %><%= n(e.actual) %><% } else { %>&mdash;<% } %>
              </td>
              <% if (isConf || isGen || isClosed) { %>
              <td>
                <% if ((isConf || isGen) && !fulfilled) { %>
                  <% String actualAtValue = e.actualAt == null ? c.startDate.atTime(9, 0).toString().substring(0, 16) : e.actualAt.toLocalDateTime().toString().substring(0, 16); %>
                   <input class="rel-input rel-wide" type="datetime-local" name="at_<%= e.entryId %>"
                       <% if (!isSeasonalCycle) { %>min="<%= c.startDate %>T00:00" max="<%= c.endDate %>T23:59"<% } %>
                       value="<%= actualAtValue %>"
                      aria-label="Release date and time for <%= h(e.wuaCode) %>">
                <% } else if (e.actualAt != null) { %><%= e.actualAt.toString().substring(0, 16) %><% } else { %>&mdash;<% } %>
              </td>
              <td>
                <% if ((isConf || isGen) && !fulfilled) { %>
                  <input class="rel-input rel-wide" type="text" maxlength="200" name="rem_<%= e.entryId %>"
                         value="<%= e.actualRemarks == null ? "" : h(e.actualRemarks) %>" aria-label="Remarks for <%= h(e.wuaCode) %>">
                <% } else { %><%= e.actualRemarks == null || e.actualRemarks.isEmpty() ? "&mdash;" : h(e.actualRemarks) %>
                  <% if (e.actualBy != null) { %><br><span class="muted" style="font-size:12px">by <%= h(e.actualBy) %></span><% } %><% } %>
              </td>
              <% } %>
              <td><% if (!e.selected && !fulfilled) { %><span class="badge e-pending">Not selected</span><% } else { %><span class="badge e-<%= e.status.toLowerCase() %>"><%= entryLabel(e.status) %></span><% } %></td>
            </tr>
          <% } %>
          </tbody>
          <tfoot><tr class="rel-total-row">
            <td>Total</td><td></td><td></td><td class="num"><%= n(sAcc) %></td><td class="num"><%= n(sPrev) %></td><td class="num"><%= n(sRem) %></td>
            <td class="num"><%= n(sProp) %></td><td class="num"><%= n(sFin) %></td><td class="num"><%= n(sExp) %></td><td class="num"><%= isConf || isClosed ? n(sAct) : "&mdash;" %></td><% if (isConf || isClosed) { %><td></td><td></td><% } %><td></td>
          </tr></tfoot>
        </table>
      </div>

      <% if (isConf || isGen) { %>


      <% } %>

      <div class="ent-actions rel-actions">
        <% if (editProposed) { %>
          <button type="submit" name="action" value="saveProposed" class="btn btn-ghost">Save my changes</button>
        <% } %>
        <% if (isDraft) { %>
          <button type="submit" name="action" value="markGenerated" class="btn btn-primary">Mark schedule as generated <span aria-hidden="true">&rarr;</span></button>
        <% } %>
        <% if (isGen) { %>
          <!-- Confirm is performed atomically when seasonal actuals are saved. -->
        <% } %>
        <% if (isConf || isGen) { %>
          <button type="submit" name="action" value="finishWeek" class="btn btn-ghost">Save actuals and close week</button>
          <button type="submit" name="action" value="close" class="btn btn-primary" data-confirm="Close this cycle? Actual releases become permanent.">Close cycle <span aria-hidden="true">&rarr;</span></button>
        <% } %>
      </div>
    </form>
    <% } %>

    <% boolean anyActual = false; for (Entry e : entries) { if (e.actual != null) { anyActual = true; } } %>
    <% if (isDraft || isGen || (isConf && !anyActual)) { %>
    <form method="post" action="<%= ctx %>/wrd/release-cycle" class="rel-inline" data-confirm="Cancel this cycle? It stays visible as cancelled but is no longer counted.">
      <input type="hidden" name="csrf" value="<%= h(csrf) %>"><input type="hidden" name="id" value="<%= c.cycleId %>"><input type="hidden" name="action" value="cancel">
      <!-- <input class="rel-input rel-wide" type="text" name="reason" maxlength="300" required placeholder="Reason for cancelling" aria-label="Reason for cancelling" style="text-align:left;width:min(360px,100%)"> --><input type="hidden" name="reason" value="Seasonal demo workflow">
      <button type="submit" class="btn btn-danger btn-sm">Cancel cycle</button>
    </form>
    <% } %>
    <% if (isClosed && canReopenClosed) { %>
    <form method="post" action="<%= ctx %>/wrd/release-cycle" class="rel-inline" data-confirm="Reopen this closed cycle? It returns to Confirmed so an actual release can be corrected.">
      <input type="hidden" name="csrf" value="<%= h(csrf) %>"><input type="hidden" name="id" value="<%= c.cycleId %>"><input type="hidden" name="action" value="reopenClosed">
      <!-- <input class="rel-input rel-wide" type="text" name="reason" maxlength="300" required placeholder="Reason for reopening" aria-label="Reason for reopening" style="text-align:left;width:min(360px,100%)"> --><input type="hidden" name="reason" value="Seasonal demo workflow">
      <button type="submit" class="btn btn-ghost btn-sm">Reopen closed cycle</button>
    </form>
    <% } %>
    <% if (canExtendSeason) { %>
    <form method="post" action="<%= ctx %>/wrd/release-cycle" class="rel-inline">
      <input type="hidden" name="csrf" value="<%= h(csrf) %>"><input type="hidden" name="id" value="<%= c.cycleId %>"><input type="hidden" name="action" value="extendSeason">
      <button type="submit" class="btn btn-primary btn-sm">Create next week for review</button>
      <span class="review-band">Creates a proposal from unmet demand if the season is still open and water is available.</span>
    </form>
    <% } %>
    <% if (isDraft) { %>
    <form method="post" action="<%= ctx %>/wrd/release-cycle" class="rel-inline" data-confirm="Delete this draft cycle and its schedule?">
      <input type="hidden" name="csrf" value="<%= h(csrf) %>"><input type="hidden" name="id" value="<%= c.cycleId %>"><input type="hidden" name="action" value="delete">
      <button type="submit" class="btn btn-danger btn-sm">Delete draft cycle</button>
    </form>
    <% } %>
  </section>

  <% if (history != null && !history.isEmpty()) { %>
  <section class="ent-card">
    <h2>Cycle history</h2>
    <div class="ent-tablewrap"><table class="ent-table"><thead><tr><th>When</th><th>Change</th><th>By</th></tr></thead><tbody>
      <% for (ReleaseDAO.HistoryRow h : history) { %>
      <tr><td style="white-space:nowrap"><%= h.doneAt == null ? "" : h.doneAt.toString().substring(0, 16) %></td>
          <td><%= h.fromStatus == null ? "" : cycleLabel(h.fromStatus) + " &rarr; " %><%= cycleLabel(h.toStatus) %></td>
          <td><%= h(h.doneBy == null ? "" : h.doneBy) %></td>
          </tr>
      <% } %>
    </tbody></table></div>
  </section>
  <% } %>

  <% if (actualLog != null && !actualLog.isEmpty()) { %>
  <section class="ent-card">
    <h2>Actual release corrections</h2>
    <div class="ent-tablewrap"><table class="ent-table"><thead><tr><th>When</th><th>WUA</th><th class="num" style="text-align:right">Old (MCM)</th><th class="num" style="text-align:right">New (MCM)</th><th>By</th></tr></thead><tbody>
      <% for (ReleaseDAO.ActualLog l : actualLog) { %>
      <tr><td style="white-space:nowrap"><%= l.changedAt == null ? "" : l.changedAt.toString().substring(0, 16) %></td>
          <td><%= h(l.wuaName) %> <span class="code">(<%= h(l.wuaCode) %>)</span></td>
          <td class="num"><%= n(l.oldActual) %></td><td class="num"><%= n(l.newActual) %></td>
          <td><%= h(l.changedBy == null ? "" : l.changedBy) %></td></tr>
      <% } %>
    </tbody></table></div>
  </section>
  <% } %>

</main>

<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/release.js?v=workspace-fit-1"></script>
</body>
</html>
