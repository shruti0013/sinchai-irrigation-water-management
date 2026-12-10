<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
  response.setHeader("Cache-Control", "no-store");
  String ctx = request.getContextPath();
  String username = (String) session.getAttribute("username");
  if (username == null) { response.sendRedirect(ctx + "/login.jsp?expired=1"); return; }
  String role = (String) session.getAttribute("role");   // "WUA" or "WRD" (if you store it)
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Workspace | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/dashboard.css">
  <link rel="stylesheet" href="<%= ctx %>/css/dam-widget.css">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
</head>
<body class="dash-scroll" data-ctx="<%= ctx %>">

  <header class="site-header">
    <%@ include file="/WEB-INF/partials/brand.jspf" %>
    <div class="header-actions">
      <nav class="site-nav">
          <a class="nav-link active" href="<%= ctx %>/dashboard.jsp">
              Workspace
          </a>

          <a class="nav-link" href="<%= ctx %>/map.jsp">
              Map
          </a>

          <% if ("wua".equalsIgnoreCase(role)) { %>
              <a class="nav-link" href="<%= ctx %>/wua/requests">
                  Water Requests
              </a>
                  <a class="nav-link" href="<%= ctx %>/wua/entitlements">
                    Water Entitlement
                </a>
<a class="nav-link" href="<%= ctx %>/wua/releases">Water Release</a>
          <% } else if ("wrd".equalsIgnoreCase(role)) { %>
              <a class="nav-link" href="<%= ctx %>/wrd/requests">
                  Water Requests
              </a>

              <a class="nav-link" href="<%= ctx %>/wrd/entitlements">
                  Water Entitlement
              </a>
<a class="nav-link" href="<%= ctx %>/wrd/releases">Release Cycles</a>

          <% } else if ("admin".equalsIgnoreCase(role)) { %>
              <a class="nav-link" href="<%= ctx %>/admin/users">Users</a>
              <a class="nav-link" href="<%= ctx %>/admin/requests">Water Requests</a>
              <a class="nav-link" href="<%= ctx %>/admin/entitlements">Water Entitlement</a>
              <a class="nav-link" href="<%= ctx %>/admin/releases">Release Cycles</a>
          <% } %>
      </nav>
      <%@ include file="/WEB-INF/partials/theme-toggle.jspf" %>
      <div class="user-chip"><small>Signed in<%= role != null ? " &middot; " + role : "" %></small><strong><%= username %></strong></div>
      <a class="btn btn-ghost btn-sm" href="<%= ctx %>/logout">Logout</a>
    </div>
  </header>

  <main class="dash">
    <section class="dash-head"><h1>Workspace</h1></section>
<div class="dw-stats">
          <div class="dw-stat"><strong id="dwLevel">&ndash;</strong><span>Reservoir level</span></div>
          <div class="dw-stat"><strong id="dwLive">&ndash;</strong><span>Live storage</span></div>
          <div class="dw-stat"><strong id="dwGross">&ndash;</strong><span>Gross storage</span></div>
          <div class="dw-stat"><strong id="dwPct">&ndash;</strong><span>Live storage %</span></div>
        </div>
        
<div class="portal-split portal-dashboard">
    <!-- WATER STORAGE (latest stored dam observation + trend of the last 20) -->
    <section class="dw-card" id="damWidget" data-url="<%= ctx %>/dam-status">
      <div class="dw-head">
        <h2>Water storage</h2>
        <small id="dwName"></small>
      </div>
      <div class="dw-controls">
        <label class="dw-field"><span>Date</span>
          <input type="date" id="dwDate" aria-label="Date"></label>
        <label class="dw-field"><span>View</span>
          <select id="dwPeriod" aria-label="Graph period">
            <option value="latest">Latest readings</option>
            <option value="hour">Hourly</option>
            <option value="day">Daily</option>
            <option value="month">Monthly</option>
            <option value="year">Yearly</option>
          </select></label>
        <button type="button" id="dwApply" class="dw-apply">Apply</button>
        <span class="dw-range" id="dwRange"></span>
      </div>
      <div class="dw-body">
        <div class="dw-chart" id="dwChart"></div>
        <div class="dw-legend"><span><i class="g"></i>Gross storage</span><span><i class="l"></i>Live storage</span><span><i class="p"></i>Last year (live)</span></div>
        <p class="muted" style="margin:6px 0 0;font-size:13px">A break in the line means no reading was stored for that time.</p>
        <div class="dw-foot">Last updated: <b id="dwTime">&ndash;</b> &middot; Last year at this level: <b id="dwPrev">&ndash;</b></div>
      </div>
    </section>

    <section class="dash-card">
      <div>
        
        <h2>Explore the map</h2>
        <p>Explore WUA boundaries, canal networks and irrigation infrastructure.</p>
        <a class="btn btn-primary" href="<%= ctx %>/map.jsp">Open map <span aria-hidden="true">&rarr;</span></a>
      </div>
      <div class="dash-visual" aria-hidden="true">
        <div class="globe"><div class="ring r1"></div><div class="ring r2"></div><div class="disc"></div>
          <i class="pin" style="top:36%;left:40%"></i><i class="pin" style="top:66%;left:58%"></i></div>
      </div>
    </section>
  </div>
  </main>

  <script src="<%= ctx %>/js/theme.js"></script>
  <script src="<%= ctx %>/js/main.js"></script>
  <script src="<%= ctx %>/js/dam-widget.js"></script>
  <script>
    // If the session expired while the page sat open, send the user to login on next focus.
    document.addEventListener('visibilitychange', function () { if (!document.hidden) gisCheckSession(); });
  </script>
</body>
</html>