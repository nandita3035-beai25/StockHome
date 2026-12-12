package com.mall.service;

import com.mall.exceptions.ProductNotFoundException;
import com.mall.model.NonPerishableProduct;
import com.mall.model.PerishableProduct;
import com.mall.model.Product;
import com.mall.model.ShopZone;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Simple JDBC Repository handling CRUD and transactional persistence
 * for zones, products, 14-day sales history, and transaction logs.
 */
public class InventoryRepository {

    /**
     * Saves all zones, products, and 14-day sales histories inside a single DB transaction.
     */
    public boolean saveAll(InventoryManager manager) throws SQLException {
        String upsertZoneSql =
            "INSERT INTO shop_zones (zone_id, zone_name, location) VALUES (?, ?, ?) " +
            "ON DUPLICATE KEY UPDATE zone_name = VALUES(zone_name), location = VALUES(location)";

        String upsertProductSql =
            "INSERT INTO products (product_id, zone_id, product_name, product_type, category, price, stock, todays_sales) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?) " +
            "ON DUPLICATE KEY UPDATE zone_id = VALUES(zone_id), product_name = VALUES(product_name), " +
            "product_type = VALUES(product_type), category = VALUES(category), price = VALUES(price), " +
            "stock = VALUES(stock), todays_sales = VALUES(todays_sales)";

        String deleteHistorySql = "DELETE FROM sales_history WHERE product_id = ?";
        String insertHistorySql = "INSERT INTO sales_history (product_id, day_index, units_sold) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try (PreparedStatement zonePs = conn.prepareStatement(upsertZoneSql);
                 PreparedStatement prodPs = conn.prepareStatement(upsertProductSql);
                 PreparedStatement delHistPs = conn.prepareStatement(deleteHistorySql);
                 PreparedStatement insHistPs = conn.prepareStatement(insertHistorySql)) {

                for (Map.Entry<String, ShopZone> entry : manager.getZones().entrySet()) {
                    ShopZone zone = entry.getValue();
                    zonePs.setString(1, zone.getZoneCode());
                    zonePs.setString(2, zone.getName());
                    zonePs.setString(3, zone.getCategory());
                    zonePs.executeUpdate();

                    for (Product p : zone.getAllProducts()) {
                        String type = (p instanceof PerishableProduct) ? "PERISHABLE" : "NON_PERISHABLE";
                        prodPs.setString(1, p.getId());
                        prodPs.setString(2, zone.getZoneCode());
                        prodPs.setString(3, p.getName());
                        prodPs.setString(4, type);
                        prodPs.setString(5, p.getCategory());
                        prodPs.setDouble(6, p.getPrice());
                        prodPs.setInt(7, p.getStock());
                        prodPs.setInt(8, p.getTodaysSales());
                        prodPs.executeUpdate();

                        delHistPs.setString(1, p.getId());
                        delHistPs.executeUpdate();

                        List<Integer> hist = p.getSalesHistory();
                        for (int i = 0; i < hist.size(); i++) {
                            insHistPs.setString(1, p.getId());
                            insHistPs.setInt(2, i);
                            insHistPs.setInt(3, hist.get(i));
                            insHistPs.executeUpdate();
                        }
                    }
                }

                conn.commit();
                conn.setAutoCommit(originalAutoCommit);
                return true;
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    /**
     * Loads zones, products, and sales history from MySQL into InventoryManager.
     * Returns true if at least one zone was loaded from the database.
     */
    public boolean loadIntoManager(InventoryManager manager) throws SQLException {
        String zoneSql = "SELECT zone_id, zone_name, location FROM shop_zones ORDER BY zone_id";
        String prodSql = "SELECT product_id, zone_id, product_name, product_type, category, price, stock, todays_sales FROM products ORDER BY product_id";
        String histSql = "SELECT units_sold FROM sales_history WHERE product_id = ? ORDER BY day_index ASC";

        try (Connection conn = DatabaseConnection.getConnection()) {
            List<ShopZone> loadedZones = new ArrayList<ShopZone>();

            try (PreparedStatement zonePs = conn.prepareStatement(zoneSql);
                 ResultSet zoneRs = zonePs.executeQuery()) {
                while (zoneRs.next()) {
                    ShopZone zone = new ShopZone(
                        zoneRs.getString("zone_id"),
                        zoneRs.getString("zone_name"),
                        zoneRs.getString("location")
                    );
                    loadedZones.add(zone);
                }
            }

            if (loadedZones.isEmpty()) {
                return false;
            }

            manager.clearAll();
            for (ShopZone z : loadedZones) {
                manager.registerZone(z);
            }

            try (PreparedStatement prodPs = conn.prepareStatement(prodSql);
                 ResultSet prodRs = prodPs.executeQuery();
                 PreparedStatement histPs = conn.prepareStatement(histSql)) {

                while (prodRs.next()) {
                    String id = prodRs.getString("product_id");
                    String zoneId = prodRs.getString("zone_id");
                    String name = prodRs.getString("product_name");
                    String type = prodRs.getString("product_type");
                    String category = prodRs.getString("category");
                    double price = prodRs.getDouble("price");
                    int stock = prodRs.getInt("stock");
                    int todaysSales = prodRs.getInt("todays_sales");

                    List<Integer> history = new ArrayList<Integer>();
                    histPs.setString(1, id);
                    try (ResultSet histRs = histPs.executeQuery()) {
                        while (histRs.next()) {
                            history.add(histRs.getInt("units_sold"));
                        }
                    }

                    Product product = "PERISHABLE".equalsIgnoreCase(type)
                        ? new PerishableProduct(id, name, price, stock, category, 3, history)
                        : new NonPerishableProduct(id, name, price, stock, category, 12, history);
                    if (todaysSales > 0) {
                        product.recordSaleEntry(todaysSales);
                    }
                    try {
                        manager.addProduct(zoneId, product);
                    } catch (ProductNotFoundException ignored) {
                    }
                }
            }
            return true;
        }
    }

    /**
     * Records a stock update and logs the transaction inside a single DB transaction.
     */
    public void recordTransaction(String productId, String actionType, int newStock, int newTodaysSales, int qty, String note) {
        String updateProdSql = "UPDATE products SET stock = ?, todays_sales = ? WHERE product_id = ?";
        String insertTxSql = "INSERT INTO sale_transactions (product_id, action_type, quantity, note) VALUES (?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement upPs = conn.prepareStatement(updateProdSql);
                 PreparedStatement txPs = conn.prepareStatement(insertTxSql)) {

                upPs.setInt(1, newStock);
                upPs.setInt(2, newTodaysSales);
                upPs.setString(3, productId);
                upPs.executeUpdate();

                txPs.setString(1, productId);
                txPs.setString(2, actionType);
                txPs.setInt(3, qty);
                txPs.setString(4, note);
                txPs.executeUpdate();

                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
            }
        } catch (SQLException ignored) {
            // In-memory mode continues gracefully when DB is offline
        }
    }

    /**
     * Deletes a product from MySQL using PreparedStatement executeUpdate().
     */
    public void deleteProduct(String productId) {
        String sql = "DELETE FROM products WHERE product_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, productId);
            ps.executeUpdate();
        } catch (SQLException ignored) {
            // In-memory mode continues gracefully when DB is offline
        }
    }
}
