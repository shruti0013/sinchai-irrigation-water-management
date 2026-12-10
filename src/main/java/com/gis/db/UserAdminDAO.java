package com.gis.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.mindrot.jbcrypt.BCrypt;

/** User-account management used only by the admin console. */
public class UserAdminDAO {

    public static class UserRow {
        private final String username;
        private final String role;
        private final String wuaCode;
        private final String wuaName;
        private final boolean active;

        public UserRow(String username, String role, String wuaCode, String wuaName, boolean active) {
            this.username = username;
            this.role = role;
            this.wuaCode = wuaCode;
            this.wuaName = wuaName;
            this.active = active;
        }

        public String getUsername() { return username; }
        public String getRole() { return role; }
        public String getWuaCode() { return wuaCode; }
        public String getWuaName() { return wuaName; }
        public boolean isActive() { return active; }
    }

    public static List<UserRow> listUsers() throws SQLException {

        String sql = "SELECT u.username, u.role, u.wua_code, w.wua_name, u.active "
                + "FROM users u LEFT JOIN wua w ON w.wua_code = u.wua_code "
                + "ORDER BY CASE u.role WHEN 'admin' THEN 0 WHEN 'wrd' THEN 1 WHEN 'wua' THEN 2 ELSE 3 END, "
                + "u.wua_code NULLS LAST, u.username";

        List<UserRow> list = new ArrayList<>();

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(new UserRow(
                        rs.getString("username"),
                        rs.getString("role"),
                        rs.getString("wua_code"),
                        rs.getString("wua_name"),
                        rs.getBoolean("active")));
            }
        }
        return list;
    }

    /** WUAs that do not have a login yet: { wua_code, wua_name }. */
    public static List<String[]> freeWuas() throws SQLException {

        String sql = "SELECT w.wua_code, w.wua_name FROM wua w "
                + "WHERE NOT EXISTS (SELECT 1 FROM users u WHERE u.wua_code = w.wua_code) "
                + "ORDER BY w.wua_code";

        List<String[]> list = new ArrayList<>();

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(new String[] { rs.getString("wua_code"), rs.getString("wua_name") });
            }
        }
        return list;
    }

    /** SQLState 23505 (duplicate username) is thrown as-is so the servlet can show a friendly message. */
    public static void createUser(String username, String password, String role, String wuaCode)
            throws SQLException {

        String sql = "INSERT INTO users (username, password_hash, role, wua_code, active) VALUES (?, ?, ?, ?, TRUE)";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, username);
            ps.setString(2, BCrypt.hashpw(password, BCrypt.gensalt(12)));
            ps.setString(3, role);
            ps.setString(4, wuaCode);          // null for wrd / admin
            ps.executeUpdate();
        }
    }

    /** Create a WUA login from only username/password, reusing a matching free code or copying project defaults. */
    public static String createWuaLogin(String username, String password) throws SQLException {
        try (Connection con = DatabaseConnection.getConnection()) {
            boolean autoCommit = con.getAutoCommit();
            con.setAutoCommit(false);
            try {
                java.util.Set<String> codes = new java.util.HashSet<>();
                java.util.Set<String> assigned = new java.util.HashSet<>();
                int maxNumeric = 0;
                try (PreparedStatement ps = con.prepareStatement("SELECT wua_code FROM wua FOR UPDATE");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String code = rs.getString(1);
                        codes.add(code);
                        try { maxNumeric = Math.max(maxNumeric, Integer.parseInt(code)); } catch (Exception ignored) { }
                    }
                }
                try (PreparedStatement ps = con.prepareStatement("SELECT wua_code FROM users WHERE role = 'wua' AND wua_code IS NOT NULL");
                     ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) assigned.add(rs.getString(1));
                }

                String candidate = null;
                java.util.regex.Matcher suffix = java.util.regex.Pattern.compile("(\\d+)$").matcher(username);
                if (suffix.find()) candidate = suffix.group(1);
                String code = candidate != null && codes.contains(candidate) && !assigned.contains(candidate)
                        ? candidate : null;
                boolean createMaster = code == null;
                if (createMaster) {
                    int next = maxNumeric + 1;
                    do { code = next < 10 ? "0" + next : String.valueOf(next); next++; }
                    while (codes.contains(code));
                    String insertMaster = "INSERT INTO wua (wua_code, wua_name, project_id, project_name, village, taluka, area_ha) "
                            + "SELECT ?, 'Water Users Association ' || ?, project_id, project_name, village, taluka, area_ha "
                            + "FROM wua ORDER BY wua_code LIMIT 1";
                    try (PreparedStatement ps = con.prepareStatement(insertMaster)) {
                        ps.setString(1, code);
                        ps.setString(2, code);
                        if (ps.executeUpdate() != 1) throw new SQLException("No existing WUA project defaults are available.");
                    }
                }
                try (PreparedStatement ps = con.prepareStatement(
                        "INSERT INTO users (username, password_hash, role, wua_code, active) VALUES (?, ?, 'wua', ?, TRUE)")) {
                    ps.setString(1, username);
                    ps.setString(2, BCrypt.hashpw(password, BCrypt.gensalt(12)));
                    ps.setString(3, code);
                    ps.executeUpdate();
                }
                con.commit();
                return code;
            } catch (SQLException e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(autoCommit);
            }
        }
    }

    public static boolean resetPassword(String username, String newPassword) throws SQLException {

        String sql = "UPDATE users SET password_hash = ? WHERE username = ?";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, BCrypt.hashpw(newPassword, BCrypt.gensalt(12)));
            ps.setString(2, username);
            return ps.executeUpdate() == 1;
        }
    }

    public static boolean setActive(String username, boolean active) throws SQLException {

        String sql = "UPDATE users SET active = ? WHERE username = ?";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setBoolean(1, active);
            ps.setString(2, username);
            return ps.executeUpdate() == 1;
        }
    }

    public static boolean deleteUser(String username) throws SQLException {

        String sql = "DELETE FROM users WHERE username = ?";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, username);
            return ps.executeUpdate() == 1;
        }
    }

    /** Returns null if the user does not exist. */
    public static UserRow getUser(String username) throws SQLException {

        for (UserRow u : listUsers()) {
            if (u.getUsername().equals(username)) {
                return u;
            }
        }
        return null;
    }

    public static int countActiveAdmins() throws SQLException {

        String sql = "SELECT COUNT(*) FROM users WHERE role = 'admin' AND active = TRUE";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
