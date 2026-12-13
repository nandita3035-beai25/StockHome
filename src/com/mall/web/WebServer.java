package com.mall.web;

import com.mall.service.DataStore;
import com.mall.service.DatabaseConnection;
import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.net.InetSocketAddress;

/**
 * Starts StockHome: connects to MySQL, then runs a web server on http://localhost:8085
 * using the JDK's built-in com.sun.net.httpserver (no external web framework).
 *
 *   /api/...   -> ApiHandler (REST API, JSON)
 *   /...       -> StaticFileHandler (the website in the webapp folder)
 *
 * Run it from the project folder with run.bat, which compiles and starts this class.
 */
public class WebServer {

    public static final int DEFAULT_PORT = 8085;

    public static void main(String[] args) throws Exception {
        int port = readPort(args);
        File schemaFile = new File("schema.sql");
        File webDir = new File("webapp");

        if (!schemaFile.isFile() || !webDir.isDirectory()) {
            System.err.println("[ERROR] Start the server from the project folder (schema.sql and webapp/ must be here).");
            System.exit(1);
        }

        // 1. Database: create tables, then load or seed both datasets
        DataStore store = new DataStore();
        try {
            store.init(schemaFile);
        } catch (Exception e) {
            System.err.println("[ERROR] Could not connect to MySQL: " + e.getMessage());
            System.err.println("        Check that MySQL is running and db.properties has the right username/password.");
            System.exit(1);
        }

        // 2. Web server: API first, then the website files
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/api/", new ApiHandler(store));
        server.createContext("/", new StaticFileHandler(webDir));
        server.setExecutor(null);   // default: one thread handles requests in order
        server.start();

        System.out.println("============================================================");
        System.out.println("  StockHome is running:  http://localhost:" + port);
        System.out.println("  " + DatabaseConnection.getLastStatusMessage());
        System.out.println("  Press Ctrl+C to stop the server.");
        System.out.println("============================================================");
    }

    /** Port from the first argument, the PORT environment variable, or 8085. */
    private static int readPort(String[] args) {
        String value = (args != null && args.length > 0) ? args[0] : System.getenv("PORT");
        if (value != null) {
            try {
                return Integer.parseInt(value.trim());
            } catch (NumberFormatException ignored) {
                // fall through to the default
            }
        }
        return DEFAULT_PORT;
    }
}
