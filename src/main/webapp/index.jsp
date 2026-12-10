<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%
  String ctx = request.getContextPath();
  if (session.getAttribute("username") != null) {
    boolean admin = "admin".equalsIgnoreCase(String.valueOf(session.getAttribute("role")));
    response.sendRedirect(ctx + (admin ? "/admin/overview" : "/dashboard.jsp"));
    return;
  }
  // Your LoginServlet should do: request.setAttribute("error", "...") then forward back to login.jsp
  String error = (String) request.getAttribute("error");
  String errParam = request.getParameter("error");
  if (error == null && errParam != null) {
    if ("disabled".equals(errParam))      error = "This account has been disabled. Please contact your administrator.";
    else if ("server".equals(errParam))   error = "The service is temporarily unavailable. Please try again in a few minutes.";
    else if ("locked".equals(errParam))   error = "Too many unsuccessful attempts. Please wait 5 minutes and try again.";
    else                                  error = "Invalid username or password.";
  }
  boolean expired = "1".equals(request.getParameter("expired"));
%>
<!DOCTYPE html>
<html lang="en" data-theme="dark">
<head>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>SinchAI | Irrigation Water Management</title>
  <%@ include file="/WEB-INF/partials/head-theme.jspf" %>
  <link rel="stylesheet" href="<%= ctx %>/css/base.css">
  <link rel="stylesheet" href="<%= ctx %>/css/auth.css?v=signin-fit-5">
  <link rel="stylesheet" href="<%= request.getContextPath() %>/css/teal-portal.css?v=icons-2">
  <script defer src="<%= request.getContextPath() %>/js/teal-portal.js?v=ui-report-language-4"></script>
</head>
<body class="page-fit portal-signin" data-ctx="<%= ctx %>">
<header class="site-header signin-header">
  <%@ include file="/WEB-INF/partials/brand.jspf" %>
  <div class="header-actions auth-top">
      <div class="portal-language" role="group" aria-label="Language">
        <button type="button" lang="en">English</button>
        <button type="button" lang="hi">&#2361;&#2367;&#2344;&#2381;&#2342;&#2368;</button>
        <button type="button" lang="mr">&#2350;&#2352;&#2366;&#2336;&#2368;</button>
      </div>
      <button type="button" class="theme-toggle" data-theme-toggle aria-label="Switch colour theme">
        <span class="portal-theme-sun" aria-hidden="true">&#9728;</span>
        <span class="portal-theme-track" aria-hidden="true"></span>
        <span class="portal-theme-moon" aria-hidden="true">&#9790;</span>
      </button>
    </div>
</header>
<main class="signin-main">
  <section class="signin-intro" aria-labelledby="signinHeadline">
    <span class="signin-project">Plan.Allocate.Release</span>
    <h1 id="signinHeadline" class="signin-headline display" data-signin-label="eyebrow"><span class="headline-solid">Irrigation Water</span><span class="outline">Management.</span></h1>
    <p class="signin-lede" data-signin-label="lede">Monitor reservoir availability, WUA water demand and release scheduling.</p>
  </section>

  <section class="signin-visual" aria-label="Sign in to SinchAI">
    <div class="signin-globe" aria-hidden="true">
      <span class="globe-coordinate north">20.8738&deg; N</span>
      <span class="globe-coordinate east">79.6082&deg; E</span>
      <div class="globe-ring ring-one"></div><div class="globe-ring ring-two"></div>
      <div class="globe-ring ring-three"></div>
      <div class="globe-disc">
        <i class="globe-pin pin-one"></i><i class="globe-pin pin-two"></i><i class="globe-pin pin-three"></i>
      </div>
    </div>
    <div class="signin-card">
      <form class="signin-form" method="post" action="<%= ctx %>/login" autocomplete="on">
        <h2 data-signin-label="title">Sign in</h2>
        <p class="signin-sub" data-signin-label="intro">Enter your credentials.</p>
        <% if (error != null) { %><div class="msg error" role="alert"><%= error.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;") %></div><% } %>
        <% if (expired) { %><div class="msg info" role="status">Your session expired. Please sign in again.</div><% } %>
        <div class="field"><label for="username" data-signin-label="username">Username</label><input id="username" name="username" type="text" required autofocus autocomplete="username"></div>
        <div class="field"><label for="password" data-signin-label="password">Password</label><input id="password" name="password" type="password" required autocomplete="current-password"></div>
        <button class="signin-submit" type="submit"><span data-signin-label="title">Sign in</span><span aria-hidden="true">&rarr;</span></button>
      </form>
    </div>
  </section>
</main>
<section class="signin-features" aria-label="Project modules">
  <article><span class="feature-number">01</span><div><h2>Explore</h2><p>Interactive irrigation map layers</p></div></article>
  <article><span class="feature-number">02</span><div><h2>Request</h2><p>WUA water-demand requests</p></div></article>
  <article><span class="feature-number">03</span><div><h2>Allocate</h2><p>WRD allocation and history</p></div></article>
</section>
<footer class="signin-footer"><span>SinchAI</span><span>Water availability / water demand / release scheduling</span><span>&copy; 2026</span></footer>
<script src="<%= ctx %>/js/theme.js"></script>
</body>
</html>

