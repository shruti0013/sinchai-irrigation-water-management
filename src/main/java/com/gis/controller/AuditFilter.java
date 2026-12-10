package com.gis.controller;

import java.io.IOException;
import java.util.Map;
import java.util.TreeMap;

import com.gis.extras.ExtrasDao;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponseWrapper;
import jakarta.servlet.http.HttpSession;

/**
 * Audit log: records WHO did WHAT and WHEN for every request that changes something (POST) under /wrd, /wua and /admin, and for the
 * downloads (export). It does not change any existing servlet: it simply watches the requests. Passwords and security tokens are never stored.
 * A failure to write the log never breaks the request.
 */
@WebFilter(urlPatterns = { "/wrd/*", "/wua/*", "/admin/*" })
public class AuditFilter implements Filter {

    /** Keeps the status code the servlet chose, even for redirects and errors. */
    private static final class Status extends HttpServletResponseWrapper {
        int code = 200;
        Status(HttpServletResponse r) { super(r); }
        @Override public void setStatus(int s) { code = s; super.setStatus(s); }
        @Override public void sendError(int s) throws IOException { code = s; super.sendError(s); }
        @Override public void sendError(int s, String m) throws IOException { code = s; super.sendError(s, m); }
        @Override public void sendRedirect(String l) throws IOException { code = 302; super.sendRedirect(l); }
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain) throws IOException, ServletException {
        if (!(req instanceof HttpServletRequest) || !(res instanceof HttpServletResponse)) { chain.doFilter(req, res); return; }
        HttpServletRequest rq = (HttpServletRequest) req;
        String method = rq.getMethod();
        String path = rq.getRequestURI().substring(rq.getContextPath().length());
        boolean log = "POST".equalsIgnoreCase(method) || path.startsWith("/wrd/insights/export");
        if (!log) { chain.doFilter(req, res); return; }

        Status wrapped = new Status((HttpServletResponse) res);
        try {
            chain.doFilter(req, wrapped);
        } finally {
            try {
                HttpSession s = rq.getSession(false);
                String user = s == null ? null : str(s.getAttribute("username"));
                String role = s == null ? null : str(s.getAttribute("role"));
                String wua = s == null ? null : str(s.getAttribute("wuaCode"));
                String ip = rq.getHeader("X-Forwarded-For") != null ? rq.getHeader("X-Forwarded-For") : rq.getRemoteAddr();
                String action = rq.getParameter("action");
                if (action == null || action.isEmpty()) { action = path.startsWith("/wrd/insights/export") ? "export:" + rq.getParameter("type") : ""; }
                ExtrasDao.audit(user, role, wua, method, path, cut(action, 80), cut(details(rq), 600), cut(ip, 60), wrapped.code);
            } catch (RuntimeException e) {
                System.err.println("[audit] skipped: " + e);
            }
        }
    }

    /** name=value pairs, without secrets and without very long values. */
    static String details(HttpServletRequest rq) {
        Map<String, String[]> src = rq.getParameterMap();
        Map<String, String> sorted = new TreeMap<>();
        for (Map.Entry<String, String[]> e : src.entrySet()) {
            String k = e.getKey();
            String kl = k.toLowerCase();
            if (kl.contains("pass") || kl.contains("csrf") || kl.contains("token") || kl.contains("secret") || kl.equals("action")) { continue; }
            String v = e.getValue() == null ? "" : String.join("|", e.getValue());
            sorted.put(k, cut(v, 120));
        }
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, String> e : sorted.entrySet()) {
            if (b.length() > 0) { b.append("; "); }
            b.append(e.getKey()).append('=').append(e.getValue());
        }
        return b.toString();
    }

    private static String str(Object o) { return o == null ? null : o.toString(); }
    private static String cut(String s, int n) { return s == null ? null : s.length() <= n ? s : s.substring(0, n) + "..."; }
}
