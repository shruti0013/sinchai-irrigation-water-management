package com.gis.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

import org.mindrot.jbcrypt.BCrypt;

public class UserDAO {

    public static boolean createUser(String username, String password) {

        String sql = "INSERT INTO users (username, password_hash, role) VALUES (?, ?, 'user')";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            String passwordHash = BCrypt.hashpw(password, BCrypt.gensalt());

            statement.setString(1, username);
            statement.setString(2, passwordHash);

            statement.executeUpdate();

            return true;

        } catch (SQLException e) {

            if ("23505".equals(e.getSQLState())) {
                System.out.println("Username already exists.");
            } else {
                e.printStackTrace();
            }

            return false;
        }
    }
}