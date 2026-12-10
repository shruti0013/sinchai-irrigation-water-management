package com.gis.controller;

import java.sql.Connection;
import java.sql.PreparedStatement;

import org.mindrot.jbcrypt.BCrypt;

import com.gis.db.DatabaseConnection;

/**
 * Run ONCE to create the first admin account (nobody can create it from the website).
 *
 * Usage (Eclipse: Run As > Run Configurations > Arguments):
 *     admin  YourStrongPasswordHere
 *
 * The password is passed in, never stored in the code.
 */
public class AdminAccountSetup {

    public static void main(String[] args) {

        if (args.length != 2 || args[1].length() < 10) {
            System.out.println("Usage: AdminAccountSetup <username> <password (min 10 chars)>");
            return;
        }

        String username = args[0].trim();
        String password = args[1];

        String sql = "INSERT INTO users (username, password_hash, role, wua_code) VALUES (?, ?, 'admin', NULL)";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, username);
            statement.setString(2, BCrypt.hashpw(password, BCrypt.gensalt(12)));
            statement.executeUpdate();

            System.out.println("Admin account created: " + username);

        } catch (Exception e) {
            e.printStackTrace();   // e.g. username already exists, or a CHECK constraint on role
        }
    }
}