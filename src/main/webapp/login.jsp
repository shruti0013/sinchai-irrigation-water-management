<%@ page contentType="text/html;charset=UTF-8" %>
<% response.sendRedirect(request.getContextPath() + "/index.jsp" + (request.getQueryString() == null ? "" : "?" + request.getQueryString())); %>
