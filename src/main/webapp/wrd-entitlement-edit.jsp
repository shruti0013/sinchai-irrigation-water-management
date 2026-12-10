<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="com.gis.model.WaterEntitlement" %>
<%
    response.setHeader("Cache-Control", "no-store");

    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");

    if (username == null) { response.sendRedirect(ctx + "/login.jsp?expired=1"); return; }
    if (!"wrd".equalsIgnoreCase(role)) { response.sendError(HttpServletResponse.SC_FORBIDDEN); return; }

    String navActive = "entitlements";

    WaterEntitlement entitlement = (WaterEntitlement) request.getAttribute("entitlement");
    if (entitlement == null) { response.sendError(HttpServletResponse.SC_NOT_FOUND); return; }

    String err = request.getParameter("error");
    String error = null;
    if ("duplicate".equals(err)) {
        error = "Another entitlement already exists for this WUA, season and year. Change the season or year, or edit that record instead.";
    } else if (err != null) {
        error = "The entitlement could not be saved. Please check the values and try again.";
    }
    if (error == null && request.getAttribute("flashErr") != null) {
        error = String.valueOf(request.getAttribute("flashErr"));   // message from the server-side checks
    }
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Edit Water Entitlement | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
</head>
<body class="ent-page" data-ctx="<%= ctx %>">

<%@ include file="/WEB-INF/partials/app-header.jspf" %>

<main class="ent-main" style="max-width:860px">

  <section class="ent-head">
    <div>
      <span class="eyebrow">Water management</span>
      <h1>Edit entitlement</h1>
      <p><%= h(entitlement.getWuaName()) %> &middot; <%= h(entitlement.getSeason()) %> <%= entitlement.getSeasonYear() %></p>
    </div>
    <a class="btn btn-ghost btn-sm" href="<%= ctx %>/wrd/entitlements">&larr; Back to entitlements</a>
  </section>

  <% if (error != null) { %>
    <div class="ent-alert err" role="alert"><%= h(error) %></div>
  <% } %>

  <section class="ent-card">
    <form method="post" action="<%= ctx %>/wrd/entitlements/edit" data-busy-text="Saving...">
      <input type="hidden" name="csrf" value="<%= request.getAttribute("csrf") == null ? "" : request.getAttribute("csrf") %>">
      <input type="hidden" name="entitlementId" value="<%= entitlement.getEntitlementId() %>">
      <input type="hidden" name="wuaCode" value="<%= h(entitlement.getWuaCode()) %>">

      <div class="ent-grid">

        <div class="ent-field full">
          <label for="wuaShow">WUA</label>
          <input class="ent-input" id="wuaShow" type="text" readonly
                 value="<%= h(entitlement.getWuaName()) %> (<%= h(entitlement.getWuaCode()) %>)">
        </div>

        <div class="ent-field">
          <label for="season">Season <i>*</i></label>
          <select id="season" name="season" required>
            <% for (String s : new String[]{"Kharif", "Rabi", "Summer"}) { %>
              <option value="<%= s %>" <%= s.equalsIgnoreCase(entitlement.getSeason()) ? "selected" : "" %>><%= s %></option>
            <% } %>
          </select>
        </div>

        <div class="ent-field">
          <label for="seasonYear">Season year <i>*</i></label>
          <select class="ent-input" id="seasonYear" name="seasonYear" required>
            <% String portalSelectedYear = String.valueOf(entitlement.getSeasonYear());
               for (int portalYear = 2027; portalYear >= 2000; portalYear--) { %>
              <option value="<%= portalYear %>" <%= String.valueOf(portalYear).equals(portalSelectedYear) ? "selected" : "" %>><%= portalYear %></option>
            <% } %>
          </select>
        </div>

        <div class="ent-field">
          <label for="entitlementMcm">Applicable water entitlement <i>*</i></label>
          <div class="ent-pair">
            <input class="ent-input" type="number" id="entitlementMcm" name="entitlementMcm"
                   step="0.001" min="0.001" max="100000" value="<%= entitlement.getEntitlementMcm() %>" required>
            <select id="unit" name="unit" aria-label="Unit" required>
              <option value="MCM" <%= "MCM".equalsIgnoreCase(entitlement.getUnit()) ? "selected" : "" %>>MCM</option>
            </select>
          </div>
        </div>

        <div class="ent-field">
          <span class="lbl">Status</span>
          <label class="ent-switch">
            <input type="checkbox" name="active" value="true" <%= entitlement.isActive() ? "checked" : "" %>>
            Active (current entitlement)
          </label>
        </div>

        <div class="ent-field full">
          <label for="remarks">Remarks</label>
          <textarea id="remarks" name="remarks" maxlength="500" placeholder="Optional remarks (max 500 characters)"><%= h(entitlement.getRemarks()) %></textarea>
        </div>

      </div>
      <div class="ent-actions">
        <button type="submit" class="btn btn-primary">Save changes <span aria-hidden="true">&rarr;</span></button>
        <a class="btn btn-ghost" href="<%= ctx %>/wrd/entitlements">Cancel</a>
      </div>
    </form>
  </section>

</main>
<script src="<%= ctx %>/js/theme.js"></script>
</body>
</html>
