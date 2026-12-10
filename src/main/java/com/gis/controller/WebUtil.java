package com.gis.controller;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.Base64;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/** Small helpers shared by the dam / release servlets. */
final class WebUtil {

    private static final SecureRandom RNG = new SecureRandom();

    private WebUtil() { }

    /** Returns the session if the user is signed in with the given role; otherwise sends the response and returns null. */
    static HttpSession requireRole(HttpServletRequest req, HttpServletResponse res, String role) throws IOException {
        HttpSession s = req.getSession(false);
        if (s == null || s.getAttribute("username") == null) {
            res.sendRedirect(req.getContextPath() + "/index.jsp?expired=1");
            return null;
        }
        if (!role.equalsIgnoreCase(String.valueOf(s.getAttribute("role")))) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN);
            return null;
        }
        return s;
    }

    // ---- CSRF token (hidden field in every POST form)

    static String csrf(HttpSession s) {
        String t = (String) s.getAttribute("csrfToken");
        if (t == null) {
            byte[] b = new byte[24];
            RNG.nextBytes(b);
            t = Base64.getUrlEncoder().withoutPadding().encodeToString(b);
            s.setAttribute("csrfToken", t);
        }
        return t;
    }

    static boolean csrfOk(HttpServletRequest req, HttpSession s) {
        String sent = req.getParameter("csrf");
        if (sent == null) { return false; }
        return java.security.MessageDigest.isEqual(
                csrf(s).getBytes(java.nio.charset.StandardCharsets.UTF_8),
                sent.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    /** Sends a friendly 403 when the form token is missing or wrong (expired page, other tab, forged request). */
    static boolean csrfOrReject(HttpServletRequest req, HttpServletResponse res, HttpSession s) throws IOException {
        if (csrfOk(req, s)) { return true; }
        res.sendError(HttpServletResponse.SC_FORBIDDEN,
                "This page has expired or was opened in another window. Go back, reload the page and try again.");
        return false;
    }

    // ---- shared business limits (the same limits are used by every form)

    static final int MAX_REMARKS = 500;
    static final int MAX_CROP = 60;
    static final BigDecimal MAX_MCM = new BigDecimal("100000");      // 100,000 MCM is far above any single WUA / season figure
    static final BigDecimal MAX_AREA_HA = new BigDecimal("500000");

    /** Earliest season year the application accepts, and how far ahead planning is allowed (years). */
    static final int FIRST_YEAR = 2020;
    static final int YEARS_AHEAD = 2;

    static int currentYear() { return LocalDate.now(java.time.ZoneId.of("Asia/Kolkata")).getYear(); }

    static boolean yearOk(int y) { return y >= FIRST_YEAR && y <= currentYear() + YEARS_AHEAD; }

    /** Water requests may be filed for any supported historical/current season, but never a future year. */
    static boolean waterRequestYearOk(int y) { return y >= 2000 && y <= currentYear(); }

    static boolean seasonOk(String s) {
        for (String ok : com.gis.db.SupplyPeriod.SEASONS) { if (ok.equals(s)) { return true; } }
        return false;
    }

    /** Matches a season name ignoring case; returns the canonical spelling or null. */
    static String canonicalSeason(String s) {
        if (s == null) { return null; }
        for (String ok : com.gis.db.SupplyPeriod.SEASONS) { if (ok.equalsIgnoreCase(s.trim())) { return ok; } }
        return null;
    }

    /** Remove control characters that would corrupt exports / logs, keep ordinary text. */
    static String clean(String s) {
        return s == null ? "" : s.replaceAll("[\\p{Cntrl}&&[^\\r\\n\\t]]", "").trim();
    }

    /**
     * Double-click / double-submit guard on the server: the same user sending the same form content again within
     * a few seconds is treated as a duplicate (the first one is already being processed or has been saved).
     */
    static boolean isRapidDuplicate(HttpSession s, String fingerprint) {
        long now = System.currentTimeMillis();
        synchronized (s) {
            String last = (String) s.getAttribute("lastSubmitFp");
            Long at = (Long) s.getAttribute("lastSubmitAt");
            s.setAttribute("lastSubmitFp", fingerprint);
            s.setAttribute("lastSubmitAt", now);
            return last != null && at != null && last.equals(fingerprint) && now - at < 5000;
        }
    }

    // ---- one-time messages (survive the redirect after a POST)

    static void ok(HttpSession s, String msg)  { s.setAttribute("flashOk", msg); }
    static void err(HttpSession s, String msg) { s.setAttribute("flashErr", msg); }

    static void loadFlash(HttpServletRequest req, HttpSession s) {
        req.setAttribute("flashOk", s.getAttribute("flashOk"));
        req.setAttribute("flashErr", s.getAttribute("flashErr"));
        s.removeAttribute("flashOk");
        s.removeAttribute("flashErr");
        req.setAttribute("csrf", csrf(s));
    }

    // ---- parsing

    static String str(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null ? "" : v.trim();
    }

    /** Blank -> null. Throws NumberFormatException for anything that is not a plain number. */
    static BigDecimal dec(String s) {
        if (s == null || s.trim().isEmpty()) { return null; }
        BigDecimal v = new BigDecimal(s.trim().replace(",", ""));
        if (v.abs().compareTo(new BigDecimal("1000000000")) >= 0) { throw new NumberFormatException("too large"); }
        return v.setScale(3, RoundingMode.HALF_UP);
    }

    /** Blank -> null. Throws java.time.format.DateTimeParseException for bad dates. */
    static LocalDate date(String s) {
        return s == null || s.trim().isEmpty() ? null : LocalDate.parse(s.trim());
    }

    static int intOr(String s, int fallback) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return fallback; }
    }

    static long longOr(String s, long fallback) {
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return fallback; }
    }
}
