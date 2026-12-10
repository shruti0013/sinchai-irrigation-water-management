<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
    response.setHeader("Cache-Control", "no-store");
    String ctx = request.getContextPath();
    String role = (String) session.getAttribute("role");
    String username = (String) session.getAttribute("username");
    String navActive = "insights";
    String csrf = (String) request.getAttribute("csrf");
    String startPage = (String) request.getAttribute("insightsPage");
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>Insights | SinchAI</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/entitlements.css">
  <link rel="stylesheet" href="<%= ctx %>/css/admin.css">
  <link rel="stylesheet" href="<%= ctx %>/css/insights.css?v=1">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
  <script defer src="<%= request.getContextPath() %>/js/portal-chat.js?v=wua-scope-11" data-context="<%= request.getContextPath() %>" data-role="<%= session.getAttribute("username") == null ? "guest" : "wrd".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wrd" : "wua".equalsIgnoreCase(String.valueOf(session.getAttribute("role"))) ? "wua" : "member" %>"></script>
</head>
<body class="ent-page" data-ctx="<%= ctx %>" data-csrf="<%= h(csrf) %>" data-page="<%= h(startPage) %>">
<%@ include file="/WEB-INF/partials/app-header.jspf" %>
<main class="ent-main">
  <section class="ent-head">
    <div>
      <h1>Insights</h1>
      <p>Ask questions, forecast demand, try water-supply scenarios, compare allocation rules, spot WUAs at risk, and export reports. Everything is read from your own records; nothing here changes a release cycle unless you press a button that says so.</p>
    </div>
  </section>
  <nav class="ins-tabs" id="insTabs" aria-label="Insights sections"></nav>
  <section class="ins-season" id="insSeason" aria-label="Season"></section>
  <div id="insBody" class="ins-body" aria-live="polite"><p class="ins-muted">Loading...</p></div>
</main>
<script src="<%= ctx %>/js/insights.js?v=1"></script>
</body>
</html>
