<%@ page contentType="application/json;charset=UTF-8" %>
<%
  response.setHeader("Cache-Control", "no-store");
  if (session.getAttribute("username") == null) {
    response.setStatus(401);
    out.print("{\"authenticated\":false}");
  } else {
    out.print("{\"authenticated\":true}");
  }
%>