package com.mall.service;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Simple JDBC connection helper for MySQL persistence.
 * Reads configuration from environment variables (DB_URL, DB_USER, DB_PASSWORD)
 * or an optional local db.properties file without hardcoding passwords.
 */
public class DatabaseConnection {

    private static final String DEFAULT_URL =
        "jdbc:mysql://localhost:3306/stockhome_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC";
    private static final String DEFAULT_USER = "root";
    private static final String DRIVER_CLASS = "com.mysql.cj.jdbc.Driver";

    private static String lastStatusMessage = "Not checked yet (using in-memory seed unless configured).";

    /**
     * Checks whether the MySQL JDBC driver class is present on the classpath.
     */
    public static boolean isDriverAvailable() {
        try {
            Class.forName(DRIVER_CLASS);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /**
     * Loads connection settings from db.properties (if present) and environment variables.
     */
    private static Properties loadConfig() {
        Properties props = new Properties();
        File configFile = new File("db.properties");
        if (configFile.exists() && configFile.isFile()) {
            try (FileInputStream fis = new FileInputStream(configFile)) {
                props.load(fis);
            } catch (IOException ignored) {
                // Fall back to environment variables if file cannot be read
            }
        }

        String envUrl = System.getenv("DB_URL");
        String envUser = System.getenv("DB_USER");
        String envPass = System.getenv("DB_PASSWORD");

        if (envUrl != null && !envUrl.trim().isEmpty()) {
            props.setProperty("db.url", envUrl.trim());
        }
        if (envUser != null && !envUser.trim().isEmpty()) {
            props.setProperty("db.user", envUser.trim());
        }
        if (envPass != null) {
            props.setProperty("db.password", envPass);
        }
        return props;
    }

    /**
     * Opens a new JDBC Connection using DriverManager.
     * Throws SQLException cleanly when driver or credentials/server are unavailable.
     */
    public static Connection getConnection() throws SQLException {
        if (!isDriverAvailable()) {
            lastStatusMessage = "MySQL JDBC driver not found in lib/ (offline in-memory mode active).";
            throw new SQLException(lastStatusMessage);
        }

        Properties cfg = loadConfig();
        String url = cfg.getProperty("db.url", DEFAULT_URL);
        String user = cfg.getProperty("db.user", DEFAULT_USER);
        String password = cfg.getProperty("db.password", "");

        if (password.isEmpty() && !new File("db.properties").exists() && System.getenv("DB_PASSWORD") == null) {
            lastStatusMessage = "DB_PASSWORD / db.properties not configured (offline in-memory mode active).";
            throw new SQLException(lastStatusMessage);
        }

        try {
            Connection conn = DriverManager.getConnection(url, user, password);
            lastStatusMessage = "Connected to MySQL (" + url.split("\\?")[0] + ")";
            return conn;
        } catch (SQLException e) {
            lastStatusMessage = "MySQL unreachable: " + e.getMessage();
            throw e;
        }
    }

    /**
     * Tests whether a live database connection can be established right now.
     */
    public static boolean testConnection() {
        try (Connection conn = getConnection()) {
            return conn != null && !conn.isClosed();
        } catch (SQLException e) {
            return false;
        }
    }

    public static String getLastStatusMessage() {
        return lastStatusMessage;
    }
}
