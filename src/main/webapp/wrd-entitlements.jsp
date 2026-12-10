<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="java.util.List, java.util.HashSet, java.util.Set" %>
<%@ page import="com.gis.model.WaterEntitlement" %>
<%
    response.setHeader("Cache-Control", "no-store");

    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");

    if (username == null) { response.sendRedirect(ctx + "/login.jsp?expired=1"); return; }
    if (!"wrd".equalsIgnoreCase(role)) { response.sendError(HttpServletResponse.SC_FORBIDDEN); return; }

    String navActive = "entitlements";
    int portalCurrentYear = java.time.Year.now(java.time.ZoneId.of("Asia/Kolkata")).getValue();

    @SuppressWarnings("unchecked")
    List<WaterEntitlement> entitlements = (List<WaterEntitlement>) request.getAttribute("entitlements");
    @SuppressWarnings("unchecked")
    List<String[]> wuaOptions = (List<String[]>) request.getAttribute("wuaOptions");

    String error = (String) request.getAttribute("error");
    String success = request.getParameter("success");

    int total = entitlements == null ? 0 : entitlements.size();
    int activeCount = 0;
    Set<String> wuas = new HashSet<>();
    if (entitlements != null) {
        for (WaterEntitlement e : entitlements) {
            if (e.isActive()) { activeCount++; }
            wuas.add(e.getWuaCode());
        }
    }

    // After a failed save the posted values are still available - keep them in the form.
    String fWua = request.getParameter("wuaCode");
    String fSeason = request.getParameter("season");
    String fYear = request.getParameter("seasonYear");
    if (fYear == null || fYear.isEmpty()) { fYear = String.valueOf(portalCurrentYear); }
    String fValue = request.getParameter("entitlementMcm");
    String fRemarks = request.getParameter("remarks");
    boolean fActive = error == null || "true".equalsIgnoreCase(request.getParameter("active"));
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
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=entitlement-year-order-5"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
  <link rel="stylesheet" href="<%= ctx %>/css/wrd-workspace.css?v=decision-layout-2">
  <script defer src="<%= ctx %>/js/wrd-workspace.js?v=icons-small-20261201"></script>
</head>
<body data-wrd-view="entitlements" class="ent-page" data-ctx="<%= ctx %>">

<%@ include file="/WEB-INF/partials/app-header.jspf" %>

<main class="ent-main">

  <header class="wrd-title"><h1>Water Entitlement</h1>  <section class="ent-stats">
    <div class="ent-stat"><span>Total records</span><strong><%= total %></strong></div>
    <div class="ent-stat"><span>Active</span><strong><%= activeCount %></strong></div>
    <div class="ent-stat"><span>Previous / inactive</span><strong><%= total - activeCount %></strong></div>
    <div class="ent-stat"><span>WUAs covered</span><strong><%= wuas.size() %></strong></div>
  </section></header>

  <% if ("added".equals(success)) { %>
    <div class="ent-alert ok" role="status">Entitlement added successfully.</div>
  <% } else if ("updated".equals(success)) { %>
    <div class="ent-alert ok" role="status">Entitlement updated successfully.</div>
  <% } %>
  <% if (error != null) { %>
    <div class="ent-alert err" role="alert"><%= h(error) %></div>
  <% } %>



  <!-- ADD -->
  <div class="portal-split">
<section class="ent-card">
    
    

    <div class="ent-toolbar"><h2>Entitlement records</h2>
      <input type="search" id="fText" placeholder="Search WUA name or code" autocomplete="off">
      <select id="fSeason" aria-label="Season">
        <option value="">All seasons</option><option>Kharif</option><option>Rabi</option><option>Summer</option>
      </select>
      <select id="fYear" aria-label="Year"><option value="">All years</option></select>
      <select id="fStatus" aria-label="Status">
        <option value="">All status</option><option value="1">Active</option><option value="0">Inactive / previous</option>
      </select>
      <div data-wrd-export="#entTable"></div>
    </div>
    <p class="wrd-sr" id="entCount" aria-live="polite"></p>

    <div class="ent-tablewrap">
      <table data-portal-records class="ent-table" id="entTable">
        <thead>
          <tr>
            <th>WUA</th><th>Code</th><th>Season</th><th>Year</th>
            <th class="num" style="text-align:right">Entitlement (MCM)</th><th>Remaining (MCM)</th><th>Approved so far</th>
            <th>Status</th><th>Remarks</th><th><span class="wrd-sr">Edit</span></th>
          </tr>
        </thead>
        <tbody>
        <% if (entitlements != null && !entitlements.isEmpty()) {
             for (WaterEntitlement e : entitlements) {
               java.math.BigDecimal entitlement = java.math.BigDecimal.valueOf(e.getEntitlementMcm());
               java.math.BigDecimal approved = e.getApprovedMcm();
               java.math.BigDecimal remaining = entitlement.subtract(approved).max(java.math.BigDecimal.ZERO);
               int used = entitlement.signum() > 0
                   ? approved.multiply(java.math.BigDecimal.valueOf(100)).divide(entitlement, 0, java.math.RoundingMode.HALF_UP).intValue()
                   : 0;
          %>
          <tr class="row-link <%= e.isActive() ? "" : "is-off" %>" tabindex="0" title="Open to edit"
              data-href="<%= ctx %>/wrd/entitlements/edit?id=<%= e.getEntitlementId() %>"
              data-q="<%= h((e.getWuaName() + " " + e.getWuaCode()).toLowerCase()) %>"
              data-season="<%= h(e.getSeason()) %>"
              data-year="<%= e.getSeasonYear() %>"
              data-active="<%= e.isActive() ? "1" : "0" %>">
            <td><strong title="<%= h(e.getWuaName()) %>"><%= h(e.getWuaName().replaceFirst("(?i)[ ]+Water User Association$", "")) %></strong></td>
            <td class="code"><%= h(e.getWuaCode()) %></td>
            <td><%= h(e.getSeason()) %></td>
            <td><%= e.getSeasonYear() %></td>
            <td class="num"><%= String.format("%.3f", e.getEntitlementMcm()) %></td>
            <td class="num"><%= remaining.setScale(3, java.math.RoundingMode.HALF_UP).toPlainString() %></td>
            <td title="<%= approved.toPlainString() %> MCM approved"><div class="wrd-usage">
              <progress max="100" value="<%= Math.min(100, Math.max(0, used)) %>" aria-label="Entitlement used"></progress><span><%= used %>%</span>
            </div></td>
            <td><span class="badge <%= e.isActive() ? "ok" : "off" %>"><%= e.isActive() ? "Active" : "Previous" %></span></td>
            <td class="muted"><%= h(e.getRemarks()) %></td><td data-no-export><a class="wrd-icon" href="<%= ctx %>/wrd/entitlements/edit?id=<%= e.getEntitlementId() %>" aria-label="Edit entitlement">&#9998;</a></td>
          </tr>
        <% } } %>
          <tr id="entNone" <%= (entitlements != null && !entitlements.isEmpty()) ? "hidden" : "" %>>
            <td colspan="10" class="ent-empty">No entitlement records found.</td>
          </tr>
        </tbody>
      </table>
    </div>
  </section>
<section class="ent-card portal-form">
    <h2>Add water entitlement</h2>
    <p class="sub">Fields marked <b style="color:var(--danger)">*</b> are required.</p>

    <form method="post" action="<%= ctx %>/wrd/entitlements" data-busy-text="Saving...">
      <input type="hidden" name="csrf" value="<%= request.getAttribute("csrf") == null ? "" : request.getAttribute("csrf") %>">
      <div class="ent-grid">

        <div class="ent-field">
          <label for="wuaCode">WUA <i>*</i></label>
          <select id="wuaCode" name="wuaCode" required>
            <option value="">Select WUA</option>
            <% if (wuaOptions != null) { for (String[] w : wuaOptions) { %>
              <option value="<%= h(w[0]) %>" <%= w[0].equals(fWua) ? "selected" : "" %>>
                <%= h(w[1]) %> (<%= h(w[0]) %>)
              </option>
            <% } } %>
          </select>
        </div>

        <div class="ent-field">
          <label for="season">Season <i>*</i></label>
          <select id="season" name="season" required>
            <option value="">Select season</option>
            <% for (String s : new String[]{"Kharif", "Rabi", "Summer"}) { %>
              <option value="<%= s %>" <%= s.equals(fSeason) ? "selected" : "" %>><%= s %></option>
            <% } %>
          </select>
        </div>

        <div class="ent-field">
          <label for="seasonYear">Season year <i>*</i></label>
          <select class="ent-input" id="seasonYear" name="seasonYear" required>
            <% String portalSelectedYear = String.valueOf(fYear);
               for (int portalYear = portalCurrentYear; portalYear >= 2000; portalYear--) { %>
              <option value="<%= portalYear %>" <%= String.valueOf(portalYear).equals(portalSelectedYear) ? "selected" : "" %>><%= portalYear %></option>
            <% } %>
          </select>
        </div>

        <div class="ent-field">
          <label for="entitlementMcm">Entitlement <i>*</i></label>
          <div class="ent-pair">
            <input class="ent-input" type="number" id="entitlementMcm" name="entitlementMcm"
                   step="0.001" min="0.001" max="100000" placeholder="e.g. 100" value="<%= h(fValue) %>" required>
            <span class="wrd-fixed-unit">MCM</span><input type="hidden" name="unit" value="MCM">
          </div>
        </div>

        <div class="ent-field">
          
          <label class="ent-switch">
            <input type="checkbox" name="active" value="true" <%= fActive ? "checked" : "" %>>
            Active entitlement
          </label>
        </div>

        <div class="ent-field full">
          <label for="remarks">Remarks</label>
          <textarea id="remarks" name="remarks" maxlength="500" placeholder="Optional remarks (max 500 characters)"><%= h(fRemarks) %></textarea>
        </div>

      </div>
      
      <div class="ent-actions">
        <button type="submit" class="btn btn-primary">Add entitlement</button>
        <button type="reset" class="btn btn-ghost">Reset</button>
      </div>
    </form>
  </section>
</div>

</main>

<script src="<%= ctx %>/js/theme.js"></script>
<script src="<%= ctx %>/js/rowlink.js"></script>
<script>
(function () {
  var rows = Array.prototype.slice.call(document.querySelectorAll("#entTable tbody tr[data-q]"));
  var fText = document.getElementById("fText"), fSeason = document.getElementById("fSeason"),
      fYear = document.getElementById("fYear"), fStatus = document.getElementById("fStatus"),
      none = document.getElementById("entNone"), count = document.getElementById("entCount");

  var allYearsOption = fYear.options[0].cloneNode(true);
  fYear.replaceChildren(allYearsOption);
  for (var y = <%= portalCurrentYear %>; y >= 2000; y--) {
    var o = document.createElement("option"); o.value = y; o.textContent = y; fYear.appendChild(o);
  }

  function apply() {
    var q = fText.value.trim().toLowerCase(), shown = 0;
    rows.forEach(function (r) {
      var ok = (!q || r.dataset.q.indexOf(q) > -1) &&
               (!fSeason.value || r.dataset.season === fSeason.value) &&
               (!fYear.value || r.dataset.year === fYear.value) &&
               (!fStatus.value || r.dataset.active === fStatus.value);
      r.hidden = !ok;
      if (ok) { shown++; }
    });
    none.hidden = rows.length === 0 ? false : shown > 0;
    count.textContent = rows.length ? "Showing " + shown + " of " + rows.length + " records" : "";
  }
  [fText, fSeason, fYear, fStatus].forEach(function (el) {
    el.addEventListener("input", apply); el.addEventListener("change", apply);
  });
  apply();
})();
</script>
</body>
</html>
