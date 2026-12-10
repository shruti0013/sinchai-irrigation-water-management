<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, java.util.Map, java.util.HashMap, java.util.LinkedHashMap, java.util.ArrayList, java.math.BigDecimal, com.gis.db.ReleaseDAO.PlanRevision, com.gis.db.ReleaseDAO.PlanRevisionCycle, com.gis.db.ReleaseDAO.PlanRevisionEntry, com.gis.db.ReleaseDAO.PlanShortfall, com.gis.db.ReleaseDAO.PlanCarryForward, com.gis.db.ReleaseDAO.Track" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "releases";
    String csrf = (String) request.getAttribute("csrf");
    String flashOk = (String) request.getAttribute("flashOk");
    String flashErr = (String) request.getAttribute("flashErr");
    PlanRevision revision = (PlanRevision) request.getAttribute("revision");
    @SuppressWarnings("unchecked") List<PlanRevision> history = (List<PlanRevision>) request.getAttribute("history");
    @SuppressWarnings("unchecked") List<Track> seasonTracking = (List<Track>) request.getAttribute("seasonTracking");
    BigDecimal grand = revision.entries.stream().map(e -> e.newMcm).reduce(BigDecimal.ZERO, BigDecimal::add);
    boolean editable = "PROPOSED".equals(revision.status) && revision.canApply;
    BigDecimal totalApproved = BigDecimal.ZERO, totalReleased = BigDecimal.ZERO, totalUnmet = BigDecimal.ZERO;
    if (seasonTracking != null) for (Track t : seasonTracking) {
        totalApproved = totalApproved.add(t.accepted);
        totalReleased = totalReleased.add(t.releasedClosed());
        totalUnmet = totalUnmet.add(t.remaining());
    }
%>
<!DOCTYPE html>
<html lang="en"><head>
  <meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Review revised plan - Sinchai</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/release.css">
  <link rel="stylesheet" href="<%= ctx %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= ctx %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/wrd-workspace.css?v=8">
  <script defer src="<%= ctx %>/js/wrd-workspace.js?v=icons-small-20261201"></script>
  <style>
    .review-wrap{max-width:none;margin:0;padding:18px 16px}.review-card{background:var(--surface,#fff);border:1px solid var(--border,#cbd9d4);border-radius:10px;padding:16px;margin:12px 0}.review-title{display:flex;justify-content:space-between;gap:20px;align-items:flex-start}.review-title h1{margin:0 0 8px}.review-reason{color:var(--muted,#53615d);margin:4px 0 12px}.review-table{width:100%;border-collapse:collapse;font-size:.9rem}.review-table th,.review-table td{padding:5px 6px;border-bottom:1px solid var(--line,#dbe4e2);text-align:left;vertical-align:top}.review-table th{font-size:.8rem;text-transform:uppercase;letter-spacing:.04em}.review-changed{background:#fff2d8}.review-number{font-variant-numeric:tabular-nums;white-space:nowrap}.review-edit{min-width:250px}.review-edit input{max-width:90px}.review-actions{display:flex;gap:10px;align-items:end;flex-wrap:wrap;margin-top:16px}.review-shortfall{border-left:4px solid #b54432;background:#fff2ef;padding:12px 16px}.review-status{font-weight:700;border-radius:999px;padding:5px 10px;background:#e6efed}.review-band{color:var(--muted,#53615d);font-size:.92rem}.review-flash{padding:12px 14px;border-radius:8px;margin:10px 0}.review-ok{background:#e9f7ed;color:#175c30}.review-error{background:#fff0ed;color:#8d2c1e}.review-history{display:flex;gap:12px;flex-wrap:wrap}.review-history a{padding:8px 12px;border:1px solid var(--line,#dbe4e2);border-radius:8px;text-decoration:none}.week-matrix-wrap{overflow:auto;border:1px solid var(--border,#cbd9d4);border-radius:6px}.week-matrix{min-width:1120px;width:100%;border-collapse:collapse;table-layout:fixed;font-size:.82rem}.week-matrix th,.week-matrix td{padding:5px 7px;border-bottom:1px solid var(--border,#dbe4e2);text-align:right;white-space:nowrap;font-variant-numeric:tabular-nums}.week-matrix thead th{background:var(--portal-nav,#123f39);color:#fff;text-align:center}.week-matrix thead small{display:block;font-weight:400;color:#e0efeb}.week-matrix th:first-child,.week-matrix td:first-child{text-align:left;position:sticky;left:0;background:var(--surface,#fff);z-index:1;width:280px}.week-matrix tbody tr:nth-child(even){background:var(--surface-2,#edf2ef)}.week-matrix tbody tr:nth-child(even) td:first-child{background:var(--surface-2,#edf2ef)}.week-matrix .week-total{font-weight:700;background:#e3ece7}.review-details{margin-top:16px}.review-details summary{cursor:pointer;font-weight:700;padding:8px 0}.review-details summary h2{display:inline;margin:0;font-size:1rem}
    html:has(body[data-wrd-view="review"]){height:auto!important;min-height:100%;overflow-x:hidden!important;overflow-y:scroll!important}body.portal-has-nav[data-wrd-view="review"]{height:auto!important;min-height:100dvh!important;display:block!important;overflow:visible!important}body[data-wrd-view="review"] main.review-wrap{display:block!important;flex:none!important;min-height:0!important;height:auto!important;overflow:visible!important;padding:18px 16px 40px!important}
    .week-matrix input{box-sizing:border-box;width:100%;min-width:72px;padding:4px 6px;border:1px solid var(--border-strong,#9eafa7);border-radius:5px;background:var(--surface,#fff);color:var(--text,#173331);text-align:right;font:inherit}.week-matrix .week-total input{font-weight:700}
    body[data-wrd-view="review"] .site-header{position:sticky!important;top:0;z-index:400}
    .review-availability{width:100%;border-collapse:collapse;font-size:.86rem}.review-availability th,.review-availability td{padding:5px 8px;border-bottom:1px solid var(--line,#dbe4e2);text-align:right;font-variant-numeric:tabular-nums;white-space:nowrap}.review-availability th:first-child,.review-availability td:first-child{text-align:left}.review-availability thead th,.review-availability .availability-total{background:var(--surface-2,#e8efeb);font-weight:700}
    .review-summary{display:grid;grid-template-columns:repeat(auto-fit,minmax(190px,1fr));gap:10px;margin-top:14px}.review-summary div{border:1px solid var(--border,#cbd9d4);border-radius:8px;padding:10px 12px;color:var(--muted,#53615d)}.review-summary strong{display:block;font-size:1.15rem;color:var(--text,#173331);margin-top:3px}.review-details{border-top:1px solid var(--line,#dbe4e2);margin-top:10px;padding-top:6px}
  </style>
<script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
</head><body data-wrd-view="review" class="ent-page" data-ctx="<%= ctx %>">
<%@ include file="/WEB-INF/partials/app-header.jspf" %>
<main class="review-wrap">
  <p><a href="<%= ctx %>/wrd/releases?s=<%= h(revision.season) %>&amp;y=<%= revision.seasonYear %>">&larr; Back to release cycles</a></p>
  <% if (flashOk != null) { %><div class="review-flash review-ok" role="status"><%= h(flashOk) %></div><% } %>
  <% if (flashErr != null) { %><div class="review-flash review-error" role="alert"><%= h(flashErr) %></div><% } %>
  <section class="review-card">
    <div class="review-title"><div><h1><%= h(revision.season) %> <%= revision.seasonYear %> revised release plan</h1>
      <p class="review-reason">A closed week released less water than scheduled, so the remaining weeks were recalculated.</p>
      <p class="review-band">Version <%= revision.versionNo %> &middot; created by <%= h(revision.createdBy) %> at <%= h(revision.createdAt) %></p>
    </div><span class="review-status"><%= h(revision.status) %></span></div>
    <% if (!revision.shortfalls.isEmpty()) { %>
      <div class="review-shortfall"><strong>Season shortfall: approved demand exceeds remaining water.</strong>
        <ul><% for (PlanShortfall s : revision.shortfalls) { %><li><%= h(s.wuaName) %> (<%= h(s.wuaCode) %>): <%= s.amount.toPlainString() %> MCM cannot be supplied this season.</li><% } %></ul>
      </div>
    <% } %>
    <div class="review-summary">
      <div>Approved demand<strong><%= totalApproved.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %> MCM</strong></div>
      <div>Actually released<strong><%= totalReleased.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %> MCM</strong></div>
      <div>Unmet demand<strong><%= totalUnmet.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %> MCM</strong></div>
    </div>
    <p class="review-band"><%= totalUnmet.signum() == 0 ? "All approved demand is met." : "Approved demand remains. Check the week-by-week plan below for the next scheduled release." %></p>
  </section>  <section class="review-card">
    <h2>Water carried forward</h2>
    <p class="review-band"><% if (revision.carryBalanceMcm.signum() == 0) { %>No additional water was added to the weekly limits in this version. The revised week plan below shows the amounts that were scheduled.<% } else { %>Additional water included in the future weekly limits: <strong><%= revision.carryBalanceMcm.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %> MCM</strong>. This comes from scheduled water that was not released.<% } %></p>
    <details class="review-details"><summary>Show cycle-by-cycle carry details</summary><div style="overflow-x:auto"><table class="review-table"><thead><tr><th>Closed cycle</th><th>Available (MCM)</th><th>Scheduled (MCM)</th><th>Released (MCM)</th><th>Unreleased scheduled (MCM)</th></tr></thead><tbody>
      <% for (PlanCarryForward carry : revision.carryForwardHistory) { %>
        <tr><td>Cycle <%= carry.cycleNumber %></td><td class="review-number"><%= carry.availableMcm.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td><td class="review-number"><%= carry.scheduledMcm.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td><td class="review-number"><%= carry.actualMcm.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td><td class="review-number"><strong><%= carry.carriedMcm.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></strong></td></tr>
      <% } %>
      <% if (revision.carryForwardHistory.isEmpty()) { %><tr><td colspan="5">No unreleased scheduled amount is carried from closed cycles in this proposal.</td></tr><% } %>
    </tbody></table></div></details>
  </section>
  <section class="review-card">
    <h2>Revised release values by week</h2>
    <p class="review-band"><%= editable ? "Edit the future week amounts if needed, then accept the revised plan." : "This table shows the weekly amounts saved with this plan version. Open a cycle to see its actual release." %></p>
    <%
      Map<String, String> matrixNames = new LinkedHashMap<>();
      Map<Integer, Integer> cycleNumbers = new LinkedHashMap<>();
      Map<Integer, PlanRevisionCycle> futureCycleInfo = new LinkedHashMap<>();
      Map<Integer, Map<String, PlanRevisionEntry>> matrix = new LinkedHashMap<>();
      for (PlanRevisionCycle cycle : revision.cycles) {
          if (cycle.newStart != null) {
              futureCycleInfo.put(cycle.cycleId, cycle);
          }
      }
      for (PlanRevisionEntry entry : revision.entries) {
          if (!futureCycleInfo.containsKey(entry.cycleId)) continue;
          matrixNames.putIfAbsent(entry.wuaCode, entry.wuaName);
          cycleNumbers.put(entry.cycleId, entry.cycleNumber);
          matrix.computeIfAbsent(entry.cycleId, key -> new LinkedHashMap<>()).put(entry.wuaCode, entry);
      }
      List<Integer> matrixCycles = new ArrayList<>(cycleNumbers.keySet());
      matrixCycles.sort(java.util.Comparator.comparingInt(cycleNumbers::get));
      List<String> matrixWuas = new ArrayList<>(matrixNames.keySet());
      matrixWuas.sort(String::compareTo);
      grand = BigDecimal.ZERO;
      for (Map<String, PlanRevisionEntry> week : matrix.values())
          for (PlanRevisionEntry entry : week.values()) grand = grand.add(entry.newMcm);
    %>
    <% if (!matrixCycles.isEmpty()) { %>
    <div style="overflow-x:auto;margin:8px 0 12px"><table class="review-availability"><thead><tr><th>Week</th><th>Base cycle availability</th><th>Carry added</th><th>Weekly limit</th></tr></thead><tbody>
      <% for (Integer cycleId : matrixCycles) { PlanRevisionCycle cycle=futureCycleInfo.get(cycleId); BigDecimal base=cycle.oldAvailable==null?BigDecimal.ZERO:cycle.oldAvailable; BigDecimal limit=cycle.newAvailable==null?base:cycle.newAvailable; BigDecimal added=limit.subtract(base); Integer weekNo=cycleNumbers.get(cycleId); %>
        <tr><td>Week <%= weekNo==null?"–":weekNo %></td><td><%= base.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td><td>+<%= added.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td><td><strong><%= limit.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %> MCM</strong></td></tr>
      <% } %>
    </tbody></table></div>
    <% if (editable && matrixCycles.size()==futureCycleInfo.size()) { %><form id="revision-grid-form" method="post" action="<%= ctx %>/wrd/plan-review">
      <input type="hidden" name="csrf" value="<%= h(csrf) %>"><input type="hidden" name="versionId" value="<%= revision.versionId %>"><input type="hidden" name="action" value="editGrid"><input type="hidden" name="reason" value="WRD edited the revised weekly matrix.">
    <% } %>
    <div class="week-matrix-wrap"><table class="week-matrix"><thead><tr><th>WUA</th>
      <% for (Integer cycleId : matrixCycles) { PlanRevisionEntry first = matrix.get(cycleId).values().iterator().next(); BigDecimal weekLimit=BigDecimal.ZERO; for(PlanRevisionCycle pc:revision.cycles) if(pc.cycleId==cycleId){weekLimit=pc.newAvailable==null?(pc.oldAvailable==null?BigDecimal.ZERO:pc.oldAvailable):pc.newAvailable;break;} %>
        <th>Week <%= cycleNumbers.get(cycleId) %><br><small><%= h(first.startDate) %> to <%= h(first.endDate) %><br><%= h(futureCycleInfo.get(cycleId).status) %> &middot; Limit <%= weekLimit.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %> MCM</small></th>
      <% } %><th>Season total</th><th>Remaining need</th><th>Unmet</th></tr></thead><tbody>
      <% Map<Integer, BigDecimal> matrixTotals = new HashMap<>(); BigDecimal demandTotal=BigDecimal.ZERO, unmetTotal=BigDecimal.ZERO;
         for (String code : matrixWuas) { BigDecimal wuaTotal = BigDecimal.ZERO; %>
        <tr><td><strong><%= h(matrixNames.get(code)) %></strong> <small>(<%= h(code) %>)</small></td>
        <% for (Integer cycleId : matrixCycles) { PlanRevisionEntry value = matrix.get(cycleId).get(code); BigDecimal amount = value == null ? BigDecimal.ZERO : value.newMcm; wuaTotal = wuaTotal.add(amount); matrixTotals.merge(cycleId, amount, BigDecimal::add); %>
          <td><% if (editable && value != null) { %><input form="revision-grid-form" name="cell_<%= value.entryId %>" type="number" min="0" step="0.001" max="<%= value.remainingMcm.toPlainString() %>" value="<%= amount.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %>" aria-label="WUA <%= h(code) %>, week <%= cycleNumbers.get(cycleId) %> amount in MCM"><% } else { %><%= amount.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %><% } %></td>
        <% } PlanRevisionEntry demandRow=null; for(PlanRevisionEntry e:revision.entries) if(e.wuaCode.equals(code)){demandRow=e;break;} BigDecimal demand=demandRow==null?BigDecimal.ZERO:demandRow.remainingMcm; BigDecimal unmet=demand.subtract(wuaTotal).max(BigDecimal.ZERO); demandTotal=demandTotal.add(demand); unmetTotal=unmetTotal.add(unmet); %><td class="week-total"><%= wuaTotal.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td><td><%= demand.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td><td class="week-total"><%= unmet.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td></tr>
      <% } %><tr class="week-total"><td>Weekly total</td>
        <% for (Integer cycleId : matrixCycles) { %><td><%= matrixTotals.getOrDefault(cycleId, BigDecimal.ZERO).setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td><% } %>
        <td><%= grand.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td><td><%= demandTotal.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td><td><%= unmetTotal.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td></tr>
      </tbody></table></div>
    <% if (editable && matrixCycles.size()==futureCycleInfo.size()) { %><div class="review-actions"><button class="btn btn-ghost" type="submit" form="revision-grid-form">Save and rebalance later weeks</button><span class="review-band">Edits apply to this proposal after you press Save; later weeks are recalculated.</span></div></form><% } else if ("PROPOSED".equals(revision.status)) { %><p class="review-band">This proposal is view-only because one or more weeks have started or closed. The table includes the week amounts saved in this version.</p><% } %>
    <% } else { %><p class="review-band">No weekly amounts were saved with this plan version.</p><% } %>
  </section>


  <% if (editable || (revision.reviewReason != null && !revision.reviewReason.isBlank())) { %>
  <section class="review-card">
    <% if (editable) { %>
      <div class="review-actions">
        <form method="post" action="<%= ctx %>/wrd/plan-review"><input type="hidden" name="csrf" value="<%= h(csrf) %>"><input type="hidden" name="versionId" value="<%= revision.versionId %>"><input type="hidden" name="action" value="accept"><button class="btn btn-primary" type="submit">Accept revised plan</button></form>
        <form method="post" action="<%= ctx %>/wrd/plan-review" class="review-actions"><input type="hidden" name="csrf" value="<%= h(csrf) %>"><input type="hidden" name="versionId" value="<%= revision.versionId %>"><input type="hidden" name="action" value="keep"><input type="hidden" name="reason" value="WRD reviewed the proposed seasonal plan"><button class="btn btn-ghost" type="submit">Keep old plan</button></form>
    </div>
    <% } else if (revision.reviewReason != null && !revision.reviewReason.isBlank()) { %>
      <p><strong>Review note:</strong> <%= h(revision.reviewReason) %></p>
    <% } %>
  </section>
  <% } %>

  <section class="review-card"><h2>Plan version history</h2><div class="review-history">
    <% for (PlanRevision v : history) { %><a href="<%= ctx %>/wrd/plan-review?versionId=<%= v.versionId %>">Version <%= v.versionNo %> &middot; <%= h(v.status) %> &middot; <%= h(v.createdAt) %></a><% } %>
  </div></section>
</main></body></html>
