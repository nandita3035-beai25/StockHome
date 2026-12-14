package com.mall.web;

import com.mall.exceptions.InvalidQuantityException;
import com.mall.exceptions.OutOfStockException;
import com.mall.exceptions.ProductNotFoundException;
import com.mall.service.DataStore;
import com.mall.service.InventoryManager;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;

/**
 * REST API for the website. Every response is JSON.
 *
 * Reading (GET):
 *   /api/health                  server + database status
 *   /api/state?dataset=demo&businessId=ALL&outletCode=ALL   everything the website shows
 *
 * Changing data (POST, form fields in the request body, always including "dataset"):
 *   /api/sale            productId, quantity, note
 *   /api/undo            (undo the last sale)
 *   /api/restock         productId, quantity, note
 *   /api/restock-all     businessId, outletCode   (restock everything with a suggested restock)
 *   /api/next-day        (close the day)
 *   /api/transfer        sourceProductId, destProductId, quantity, note
 *   /api/multiplier      value
 *   /api/onboarding      businessName, businessType, ownerName, outletCount, outletCode0, ...
 *   /api/business/delete businessId
 *   /api/outlet          outletCode, businessId, name, location   (or editCode to edit)
 *   /api/outlet/delete   outletCode
 *   /api/product         outletCode, sku, name, productType, ...  (or editId to edit)
 *   /api/product/delete  productId
 *   /api/reset           (demo: back to the seed data, custom: empty)
 *
 * A successful POST saves the dataset to MySQL and returns {"message": ..., "state": {...}}.
 * Errors return {"error": "..."} with status 400 (bad input) or 500 (database/server problem).
 */
public class ApiHandler implements HttpHandler {

    private final DataStore store;
    private final ApiActions actions = new ApiActions();

    public ApiHandler(DataStore store) {
        this.store = store;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            String method = exchange.getRequestMethod().toUpperCase();
            String path = exchange.getRequestURI().getPath();
            Map<String, String> params = parseParams(exchange.getRequestURI().getRawQuery());

            // One request at a time touches the inventory, so two requests never change stock together
            synchronized (store) {
                if ("GET".equals(method)) {
                    handleGet(exchange, path, params);
                } else if ("POST".equals(method)) {
                    params.putAll(parseParams(readBody(exchange)));
                    handlePost(exchange, path, params);
                } else {
                    send(exchange, 405, Json.error("Use GET to read and POST to change data."));
                }
            }
        } catch (Exception e) {
            send(exchange, 500, Json.error("Server error: " + e.getMessage()));
        } finally {
            exchange.close();
        }
    }

    private void handleGet(HttpExchange exchange, String path, Map<String, String> params) throws IOException {
        if ("/api/health".equals(path)) {
            send(exchange, 200, "{\"status\":\"ok\",\"database\":\"connected\"}");
        } else if ("/api/state".equals(path)) {
            try {
                InventoryManager m = store.get(params.get("dataset"));
                send(exchange, 200, StateJson.build(store, m, params.get("businessId"), params.get("outletCode")));
            } catch (IllegalArgumentException e) {
                send(exchange, 400, Json.error(e.getMessage()));
            }
        } else {
            send(exchange, 404, Json.error("No API endpoint for GET " + path));
        }
    }

    private void handlePost(HttpExchange exchange, String path, Map<String, String> params) throws IOException {
        InventoryManager m;
        try {
            m = store.get(params.get("dataset"));
        } catch (IllegalArgumentException e) {
            send(exchange, 400, Json.error(e.getMessage()));
            return;
        }

        try {
            String createdId = null;
            String message;
            if ("/api/sale".equals(path)) {
                message = actions.sale(m, params);
            } else if ("/api/undo".equals(path)) {
                message = actions.undo(m);
            } else if ("/api/restock".equals(path)) {
                message = actions.restock(m, params);
            } else if ("/api/restock-all".equals(path)) {
                message = actions.restockAll(m, params);
            } else if ("/api/next-day".equals(path)) {
                message = actions.nextDay(m);
            } else if ("/api/transfer".equals(path)) {
                message = actions.transfer(m, params);
            } else if ("/api/multiplier".equals(path)) {
                message = actions.multiplier(m, params);
            } else if ("/api/onboarding".equals(path)) {
                createdId = actions.onboarding(m, params);
                message = m.getBusiness(createdId).getName() + " created with "
                        + m.getBusiness(createdId).getOutletCount() + " outlet(s)!";
            } else if ("/api/business/delete".equals(path)) {
                message = actions.deleteBusiness(m, params);
            } else if ("/api/outlet".equals(path)) {
                message = actions.saveOutlet(m, params);
            } else if ("/api/outlet/delete".equals(path)) {
                message = actions.deleteOutlet(m, params);
            } else if ("/api/product".equals(path)) {
                message = actions.saveProduct(m, params);
            } else if ("/api/product/delete".equals(path)) {
                message = actions.deleteProduct(m, params);
            } else if ("/api/reset".equals(path)) {
                store.reset(m);
                message = "DEMO".equalsIgnoreCase(m.getDataset())
                        ? "Live Demo reset to the original data." : "My Businesses cleared.";
            } else {
                send(exchange, 404, Json.error("No API endpoint for POST " + path));
                return;
            }

            store.save(m);   // write the change to MySQL (one transaction)

            StringBuilder body = new StringBuilder("{");
            body.append("\"message\":").append(Json.str(message)).append(',');
            if (createdId != null) {
                body.append("\"createdId\":").append(Json.str(createdId)).append(',');
            }
            body.append("\"state\":").append(StateJson.build(store, m, params.get("businessId"), params.get("outletCode"))).append('}');
            send(exchange, 200, body.toString());

        } catch (IllegalArgumentException | IllegalStateException | InvalidQuantityException
                 | OutOfStockException | ProductNotFoundException e) {
            discardChanges(m);   // throw away anything the failed action had already changed
            send(exchange, 400, Json.error(e.getMessage()));
        } catch (SQLException e) {
            send(exchange, 500, Json.error("Database error, change not saved: " + e.getMessage()));
        } catch (Exception e) {
            discardChanges(m);
            send(exchange, 500, Json.error("Server error: " + e.getMessage()));
        }
    }

    /** Reloads the dataset from MySQL so a half-finished change is never kept in memory. */
    private void discardChanges(InventoryManager m) {
        try {
            store.reload(m);
        } catch (SQLException ignored) {
            // MySQL is unreachable; the next successful request will report it
        }
    }

    private static String readBody(HttpExchange exchange) throws IOException {
        try (InputStream in = exchange.getRequestBody()) {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            byte[] chunk = new byte[4096];
            int read;
            while ((read = in.read(chunk)) != -1) {
                buffer.write(chunk, 0, read);
            }
            return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    /** Turns "a=1&b=two" into a map, decoding %20 and + into spaces. */
    static Map<String, String> parseParams(String raw) throws UnsupportedEncodingException {
        Map<String, String> params = new HashMap<String, String>();
        if (raw == null || raw.isEmpty()) {
            return params;
        }
        for (String pair : raw.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int eq = pair.indexOf('=');
            String key = eq >= 0 ? pair.substring(0, eq) : pair;
            String value = eq >= 0 ? pair.substring(eq + 1) : "";
            params.put(URLDecoder.decode(key, "UTF-8"), URLDecoder.decode(value, "UTF-8"));
        }
        return params;
    }

    static void send(HttpExchange exchange, int status, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, body.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
        }
    }
}
