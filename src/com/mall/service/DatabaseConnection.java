package com.mall.service;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * JDBC connection helper for the local MySQL server.
 *
 * Settings come from db.properties in the project folder (ignored by Git), or from the
 * environment variables DB_URL, DB_USER and DB_PASSWORD. No password is written in code.
 * The default URL creates the database "stockhome_web" automatically if it is missing.
 */
public class DatabaseConnection {

    private static final String DEFAULT_URL =
        "jdbc:mysql://localhost:3306/stockhome_web?createDatabaseIfNotExist=true"
        + "&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC&rewriteBatchedStatements=true";
    private static final String DEFAULT_USER = "root";
    private static final String DRIVER_CLASS = "com.mysql.cj.jdbc.Driver";

    private static String lastStatusMessage = "Not checked yet.";

    /** Checks whether the MySQL JDBC driver (lib/mysql-connector-j-8.0.33.jar) is on the classpath. */
    public static boolean isDriverAvailable() {
        try {
            Class.forName(DRIVER_CLASS);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    /** Reads db.properties (if present), then lets environment variables override it. */
    private static Properties loadConfig() {
        Properties props = new Properties();
        File configFile = new File("db.properties");
        if (configFile.isFile()) {
            try (FileInputStream fis = new FileInputStream(configFile)) {
                props.load(fis);
            } catch (IOException ignored) {
                // Fall back to environment variables if the file cannot be read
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

    /** True when db.properties exists or DB_PASSWORD is set. */
    public static boolean isConfigured() {
        return new File("db.properties").isFile() || System.getenv("DB_PASSWORD") != null;
    }

    /** Opens a new JDBC connection with DriverManager. */
    public static Connection getConnection() throws SQLException {
        if (!isDriverAvailable()) {
            lastStatusMessage = "MySQL JDBC driver not found. Run the server with lib/* on the classpath (use run.bat).";
            throw new SQLException(lastStatusMessage);
        }
        if (!isConfigured()) {
            lastStatusMessage = "Database not configured: copy db.properties.example to db.properties "
                    + "and enter your MySQL password.";
            throw new SQLException(lastStatusMessage);
        }

        Properties cfg = loadConfig();
        String url = cfg.getProperty("db.url", DEFAULT_URL);
        String user = cfg.getProperty("db.user", DEFAULT_USER);
        String password = cfg.getProperty("db.password", "");

        try {
            Connection conn = DriverManager.getConnection(url, user, password);
            lastStatusMessage = "Connected to MySQL (" + url.split("\\?")[0] + ")";
            return conn;
        } catch (SQLException e) {
            lastStatusMessage = "MySQL unreachable: " + e.getMessage();
            throw e;
        }
    }

    /** Tests whether a live database connection can be opened right now. */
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
