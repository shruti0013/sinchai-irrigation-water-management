package com.gis.controller;

import java.io.IOException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

import org.mindrot.jbcrypt.BCrypt;

import com.gis.db.DatabaseConnection;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@WebServlet("/login")
public class LoginServlet extends HttpServlet {

    // ---- brute-force guard: 5 wrong passwords for the same user from the same address lock sign-in for 5 minutes
    private static final int MAX_FAILURES = 5;
    private static final long LOCK_MS = 5 * 60 * 1000L;
    private static final long WINDOW_MS = 10 * 60 * 1000L;
    private static final java.util.concurrent.ConcurrentHashMap<String, long[]> FAILS = new java.util.concurrent.ConcurrentHashMap<>();

    private static boolean locked(String key) {
        long[] f = FAILS.get(key);
        return f != null && f[0] >= MAX_FAILURES && System.currentTimeMillis() - f[1] < LOCK_MS;
    }

    private static void failed(String key) {
        long now = System.currentTimeMillis();
        FAILS.compute(key, (k, f) -> (f == null || now - f[1] > WINDOW_MS) ? new long[] { 1, now } : new long[] { f[0] + 1, now });
        if (FAILS.size() > 5000) { FAILS.entrySet().removeIf(e -> now - e.getValue()[1] > WINDOW_MS); }   // keep memory bounded
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        // Opening /login directly (bookmark, refresh after an error) shows the sign-in page instead of a 405 error.
        response.sendRedirect(request.getContextPath() + "/index.jsp");
    }

    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response)
            throws ServletException, IOException {

        request.setCharacterEncoding("UTF-8");

        String username = request.getParameter("username") == null ? "" : request.getParameter("username").trim();
        String password = request.getParameter("password");
        String ctx = request.getContextPath();

        // Empty or absurdly long input never reaches the database or BCrypt.
        if (username.isEmpty() || password == null || password.isEmpty() || username.length() > 100 || password.length() > 200) {
            response.sendRedirect(ctx + "/index.jsp?error=invalid");
            return;
        }

        String throttleKey = username.toLowerCase() + "|" + request.getRemoteAddr();
        if (locked(throttleKey)) {
            response.sendRedirect(ctx + "/index.jsp?error=locked");
            return;
        }

        String sql =
                "SELECT password_hash, role, wua_code, active FROM users WHERE username = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, username);

            ResultSet result = statement.executeQuery();

            if (result.next()) {

                String storedHash = result.getString("password_hash");
                String role = result.getString("role");
                String wuaCode = result.getString("wua_code");
                boolean active = result.getBoolean("active");

                if (BCrypt.checkpw(password, storedHash)) {

                    // Disabled accounts cannot sign in (admin can switch them off)
                    if (!active) {
                        response.sendRedirect(ctx + "/index.jsp?error=disabled");
                        return;
                    }

                    FAILS.remove(throttleKey);

                    // Create a fresh session after successful login
                    HttpSession oldSession = request.getSession(false);

                    if (oldSession != null) {
                        oldSession.invalidate();
                    }

                    HttpSession session = request.getSession(true);

                    session.setAttribute("username", username);
                    session.setAttribute("role", role);
                    session.setAttribute("wuaCode", wuaCode);

                    // Admins go to the admin area; WUA / WRD go to their workspace (same rule as index.jsp)
                    if ("admin".equalsIgnoreCase(role)) {
                        response.sendRedirect(ctx + "/admin/overview");
                    } else {
                        response.sendRedirect(ctx + "/dashboard.jsp");
                    }

                } else {

                    failed(throttleKey);
                    response.sendRedirect(ctx + "/index.jsp?error=invalid");
                }

            } else {

                failed(throttleKey);
                response.sendRedirect(ctx + "/index.jsp?error=invalid");
            }

        } catch (Exception e) {

            e.printStackTrace();

            response.sendRedirect(ctx + "/index.jsp?error=server");
        }
    }
}