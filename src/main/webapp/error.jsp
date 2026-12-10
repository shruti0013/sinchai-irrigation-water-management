<%@ page contentType="text/html;charset=UTF-8" language="java" isErrorPage="true" %>
<%
  // One friendly page for every error. Technical details are never shown to the user (they stay in the server log).
  String ctx = request.getContextPath();
  Integer code = (Integer) request.getAttribute("jakarta.servlet.error.status_code");
  int status = code == null ? 500 : code;
  response.setStatus(status);
  response.setHeader("Cache-Control", "no-store");

  String title, text;
  switch (status) {
    case 400: title = "We could not understand that request"; text = "Some of the information sent was missing or not valid. Go back and check the form."; break;
    case 401: title = "Please sign in"; text = "Your session has ended. Sign in again to continue."; break;
    case 403: title = "You do not have access to this page"; text = "This page is not available for your account. If you think it should be, contact your administrator."; break;
    case 404: title = "Page not found"; text = "The page or record you asked for does not exist, or it was removed."; break;
    case 405: title = "That action is not available here"; text = "Please use the buttons on the page instead of typing the address."; break;
    case 503: title = "Service temporarily unavailable"; text = "The system is busy or being updated. Please try again in a few minutes."; break;
    default:  title = "Something went wrong"; text = "The system could not complete your request. Nothing was lost if you had already saved. Please try again; if it keeps happening, tell your administrator.";
  }
  boolean signedIn = session != null && session.getAttribute("username") != null;
%>
<!DOCTYPE html>
<html lang="en">
<head>
  <script defer src="<%= ctx %>/js/portal-language.js?v=status-6"></script>
  <meta charset="UTF-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title><%= title %> | SinchAI</title>
  <style>
    :root { --bg:#f4f7f8; --card:#fff; --ink:#16282c; --muted:#5b6f74; --brand:#0b7a75; --line:#d6e0e2; }
    @media (prefers-color-scheme: dark) { :root { --bg:#0f1b1e; --card:#16272b; --ink:#e6f0f1; --muted:#9db3b7; --brand:#3cc4bd; --line:#274146; } }
    html, body { height:100%; margin:0; }
    body { display:flex; align-items:center; justify-content:center; background:var(--bg); color:var(--ink); font:16px/1.5 system-ui, "Segoe UI", sans-serif; padding:16px; box-sizing:border-box; }
    main { background:var(--card); border:1px solid var(--line); border-radius:14px; padding:32px; max-width:520px; width:100%; text-align:center; }
    .code { font-size:14px; letter-spacing:.08em; color:var(--muted); }
    h1 { font-size:22px; margin:6px 0 10px; }
    p { color:var(--muted); margin:0 0 22px; }
    a, button { display:inline-block; margin:4px; padding:10px 18px; border-radius:8px; border:1px solid var(--brand); font:600 15px system-ui, sans-serif; text-decoration:none; cursor:pointer; }
    a.primary { background:var(--brand); color:#fff; }
    a.ghost, button { background:transparent; color:var(--brand); }
  </style>
</head>
<body>
  <main role="alert">
    <div class="code">ERROR <%= status %></div>
    <h1><%= title %></h1>
    <p><%= text %></p>
    <% if (signedIn) { %>
      <a class="primary" href="<%= ctx %>/dashboard.jsp">Go to dashboard</a>
    <% } else { %>
      <a class="primary" href="<%= ctx %>/index.jsp">Go to sign in</a>
    <% } %>
    <button type="button" onclick="history.length > 1 ? history.back() : location.assign('<%= ctx %>/')">Go back</button>
  </main>
</body>
</html>
