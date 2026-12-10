package com.gis.controller;

import java.io.IOException;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebFilter("/admin/*")
public class AdminAuthFilter implements Filter {

    @Override
    public void doFilter(
            ServletRequest request,
            ServletResponse response,
            FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;

        // Admin pages must never be served from the browser cache (Back button after logout).
        res.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        res.setHeader("Pragma", "no-cache");
        res.setDateHeader("Expires", 0);

        HttpSession session = req.getSession(false);
        String username = session == null ? null : (String) session.getAttribute("username");
        String role = session == null ? null : (String) session.getAttribute("role");

        // Not signed in, or the session has expired
        if (username == null || role == null) {
            if (session != null) { session.invalidate(); }
            res.sendRedirect(req.getContextPath() + "/index.jsp?expired=1");
            return;
        }

        if (!"admin".equalsIgnoreCase(role)) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        // Admin is allowed
        chain.doFilter(request, response);
    }
}