package com.gis.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class DatabaseConnection {

    private static final String URL =
            System.getenv().getOrDefault("GIS_DB_URL", "jdbc:postgresql://localhost:5432/gis_db_sandbox");

    private static final String USER =
            System.getenv().getOrDefault("GIS_DB_USER", "postgres");

    private static final String PASSWORD =
            System.getenv("GIS_DB_PASSWORD");

    public static Connection getConnection() throws SQLException {

        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException e) {
            throw new SQLException(
                    "PostgreSQL JDBC Driver not found.",
                    e
            );
        }

        return DriverManager.getConnection(
                URL,
                USER,
                PASSWORD
        );
    }
}
