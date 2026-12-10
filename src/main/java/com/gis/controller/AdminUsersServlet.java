package com.gis.controller;

import java.io.IOException;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import com.gis.db.UserAdminDAO;
import com.gis.db.UserAdminDAO.UserRow;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

/**
 * Admin user management: list, create (wua / wrd / admin), reset password,
 * enable / disable, delete. Access is already restricted to role "admin" by AdminAuthFilter.
 */
@WebServlet("/admin/users")
public class AdminUsersServlet extends HttpServlet {

    private static final Pattern USERNAME = Pattern.compile("^[A-Za-z0-9._-]{3,32}$");
    private static final Set<String> ROLES = Set.of("wua", "wrd", "admin");
    private static final String PW_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final SecureRandom RNG = new SecureRandom();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        HttpSession session = request.getSession(false);

        // one-time messages left by the last POST
        moveFlash(session, request, "flashOk");
        moveFlash(session, request, "flashErr");
        request.setAttribute("flashCreds", session.getAttribute("flashCreds"));
        session.removeAttribute("flashCreds");

        request.setAttribute("csrf", csrf(session));

        try {
            request.setAttribute("users", UserAdminDAO.listUsers());
            request.setAttribute("freeWuas", UserAdminDAO.freeWuas());
        } catch (SQLException e) {
            e.printStackTrace();
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Unable to load users.");
            return;
        }

        request.getRequestDispatcher("/WEB-INF/views/admin-users.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");
        HttpSession session = request.getSession(false);

        if (!csrf(session).equals(request.getParameter("csrf"))) {
            response.sendError(HttpServletResponse.SC_FORBIDDEN, "Invalid form token. Reload the page.");
            return;
        }

        String me = (String) session.getAttribute("username");
        String action = value(request, "action");

        try {
            switch (action) {
                case "create":  create(request, session);        break;
                case "reset":   reset(request, session);         break;
                case "toggle":  toggle(request, session, me);    break;
                case "delete":  delete(request, session, me);    break;
                default:        session.setAttribute("flashErr", "Unknown action.");
            }
        } catch (SQLException e) {
            e.printStackTrace();
            session.setAttribute("flashErr", "Database error. Nothing was changed.");
        }

        response.sendRedirect(request.getContextPath() + "/admin/users");
    }

    // ---------------------------------------------------------------- actions

    private void create(HttpServletRequest request, HttpSession session) throws SQLException {

        String username = value(request, "username");
        String role = value(request, "role").toLowerCase();
        String password = request.getParameter("password") == null ? "" : request.getParameter("password");

        if (!USERNAME.matcher(username).matches()) {
            session.setAttribute("flashErr", "Username must be 3-32 characters: letters, numbers, dot, dash or underscore.");
            return;
        }
        if (!ROLES.contains(role)) {
            session.setAttribute("flashErr", "Choose a role.");
            return;
        }

        if (password.isEmpty()) {
            password = generatePassword();
        } else if (password.length() < 8) {
            session.setAttribute("flashErr", "Password must be at least 8 characters (or leave it blank to auto-generate).");
            return;
        }

        try {
            if ("wua".equals(role)) {
                String wuaCode = UserAdminDAO.createWuaLogin(username, password);
                session.setAttribute("flashOk", "WUA account created: " + username + " (WUA code " + wuaCode + ").");
            } else {
                UserAdminDAO.createUser(username, password, role, null);
            }
        } catch (SQLException e) {
            if ("23505".equals(e.getSQLState())) {
                session.setAttribute("flashErr", "That username or generated WUA code is already in use. Choose another username.");
                return;
            }
            throw e;
        }

        if (!"wua".equals(role)) session.setAttribute("flashOk", "Account created: " + username + " (" + role.toUpperCase() + ").");
        session.setAttribute("flashCreds", new String[] { username, password });
    }

    private void reset(HttpServletRequest request, HttpSession session) throws SQLException {

        String target = value(request, "username");
        String password = request.getParameter("password") == null ? "" : request.getParameter("password");

        if (UserAdminDAO.getUser(target) == null) {
            session.setAttribute("flashErr", "User not found.");
            return;
        }
        if (password.isEmpty()) {
            password = generatePassword();
        } else if (password.length() < 8) {
            session.setAttribute("flashErr", "Password must be at least 8 characters (or leave it blank to auto-generate).");
            return;
        }

        UserAdminDAO.resetPassword(target, password);
        session.setAttribute("flashOk", "Password reset for " + target + ".");
        session.setAttribute("flashCreds", new String[] { target, password });
    }

    private void toggle(HttpServletRequest request, HttpSession session, String me) throws SQLException {

        String target = value(request, "username");
        boolean makeActive = "true".equals(request.getParameter("active"));

        if (!makeActive && !allowedToRemoveAccess(target, me, session)) {
            return;
        }

        UserAdminDAO.setActive(target, makeActive);
        session.setAttribute("flashOk", target + (makeActive ? " enabled." : " disabled."));
    }

    private void delete(HttpServletRequest request, HttpSession session, String me) throws SQLException {

        String target = value(request, "username");

        if (!allowedToRemoveAccess(target, me, session)) {
            return;
        }

        UserAdminDAO.deleteUser(target);
        session.setAttribute("flashOk", "Account deleted: " + target + ". Their water requests are kept.");
    }

    /** You cannot lock yourself out, and the last active admin can never be removed. */
    private boolean allowedToRemoveAccess(String target, String me, HttpSession session) throws SQLException {

        UserRow u = UserAdminDAO.getUser(target);

        if (u == null) {
            session.setAttribute("flashErr", "User not found.");
            return false;
        }
        if (target.equals(me)) {
            session.setAttribute("flashErr", "You cannot disable or delete your own account.");
            return false;
        }
        if ("admin".equalsIgnoreCase(u.getRole()) && u.isActive() && UserAdminDAO.countActiveAdmins() <= 1) {
            session.setAttribute("flashErr", "You cannot remove the last active admin.");
            return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- helpers

    private static String value(HttpServletRequest request, String name) {
        String v = request.getParameter(name);
        return v == null ? "" : v.trim();
    }

    private static void moveFlash(HttpSession session, HttpServletRequest request, String key) {
        request.setAttribute(key, session.getAttribute(key));
        session.removeAttribute(key);
    }

    private static String csrf(HttpSession session) {
        String token = (String) session.getAttribute("csrfToken");
        if (token == null) {
            byte[] b = new byte[24];
            RNG.nextBytes(b);
            token = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b);
            session.setAttribute("csrfToken", token);
        }
        return token;
    }

    private static String generatePassword() {
        StringBuilder sb = new StringBuilder(12);
        for (int i = 0; i < 12; i++) {
            sb.append(PW_CHARS.charAt(RNG.nextInt(PW_CHARS.length())));
        }
        return sb.toString();
    }
}
