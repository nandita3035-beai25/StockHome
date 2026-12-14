package com.mall;

import com.mall.web.WebServer;

/**
 * Application entry point for StockHome - Multi-Business Smart Inventory Demand Predictor.
 *
 * Starts the Java web server (REST API + website) backed by MySQL through JDBC.
 * Optional argument: the port number, e.g. "java com.mall.Main 9090" (default 8085).
 */
public class Main {

    public static void main(String[] args) throws Exception {
        WebServer.main(args);
    }
}
