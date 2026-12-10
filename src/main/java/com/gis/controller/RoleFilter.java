package com.gis.controller;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Objects;

import com.gis.db.UserAdminDAO;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Server-side role protection for the water-management workflow.
 *
 *   /wua/*  -> only a signed-in user whose role is "wua"
 *   /wrd/*  -> only a signed-in user whose role is "wrd"
 *
 *   no session / not signed in  -> redirect to login.jsp
 *   signed in with the wrong role -> HTTP 403 Forbidden
 *
 * The role is read from the HTTP session that LoginServlet created, so it cannot be
 * changed from the browser. Hiding links in JSP is only cosmetic; this filter is the real lock.
 */
@WebFilter(urlPatterns = {"/wua/*", "/wrd/*"})
public class RoleFilter implements Filter {

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {

        HttpServletRequest request = (HttpServletRequest) req;
        HttpServletResponse response = (HttpServletResponse) res;

        // Protected pages must not be cached, otherwise the Back button could show them after logout.
        response.setHeader("Cache-Control", "no-store, no-cache, must-revalidate");
        response.setHeader("Pragma", "no-cache");
        response.setDateHeader("Expires", 0);

        // false = do NOT create a session here; we only want to look at an existing one
        HttpSession session = request.getSession(false);
        String username = session == null ? null : (String) session.getAttribute("username");
        String role = session == null ? null : (String) session.getAttribute("role");

        if (username == null || role == null) {
            // fetch()/AJAX callers get a status code they can handle; normal pages get the login page
            boolean ajax = "XMLHttpRequest".equals(request.getHeader("X-Requested-With"))
                    || String.valueOf(request.getHeader("Accept")).contains("application/json");
            if (ajax) {
                response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            } else {
                response.sendRedirect(request.getContextPath() + "/index.jsp?expired=1");
            }
            return;
        }

        String path = request.getServletPath();          // e.g. "/wua/requests"
        boolean wuaArea = path.equals("/wua") || path.startsWith("/wua/");
        boolean wrdArea = path.equals("/wrd") || path.startsWith("/wrd/");

        if (wuaArea && "wua".equalsIgnoreCase(role)) {
            try {
                var account = UserAdminDAO.getUser(username);
                if (account == null || !account.isActive() || !"wua".equalsIgnoreCase(account.getRole())
                        || account.getWuaCode() == null
                        || !Objects.equals(account.getWuaCode(), session.getAttribute("wuaCode"))) {
                    session.invalidate();
                    response.sendError(HttpServletResponse.SC_UNAUTHORIZED, "This WUA account no longer has access.");
                    return;
                }
            } catch (SQLException error) {
                throw new ServletException("Could not verify the WUA account.", error);
            }
        }

        if ((wuaArea && "wua".equalsIgnoreCase(role)) || (wrdArea && "wrd".equalsIgnoreCase(role))) {
            chain.doFilter(req, res);                    // allowed: continue to the servlet / JSP
        } else {
            response.sendError(HttpServletResponse.SC_FORBIDDEN);   // wrong role
        }
    }
}
