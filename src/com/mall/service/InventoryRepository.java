package com.mall.service;

import com.mall.exceptions.ProductNotFoundException;
import com.mall.model.Business;
import com.mall.model.NonPerishableProduct;
import com.mall.model.Outlet;
import com.mall.model.PerishableProduct;
import com.mall.model.Product;
import com.mall.model.StockTransfer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Simple JDBC Repository handling CRUD and transactional persistence for
 * Businesses, Outlets, Outlet-specific Products, 14-day Sales Histories,
 * Customer Transactions, and Inter-Outlet Stock Transfers.
 */
public class InventoryRepository {

    /**
     * Saves all businesses, outlets, products, and 14-day sales histories
     * inside a single atomic JDBC transaction.
     */
    public boolean saveAll(InventoryManager manager) throws SQLException {
        String upsertBusinessSql =
            "INSERT INTO businesses (business_id, business_name, business_type, owner_name) VALUES (?, ?, ?, ?) " +
            "ON DUPLICATE KEY UPDATE business_name = VALUES(business_name), " +
            "business_type = VALUES(business_type), owner_name = VALUES(owner_name)";

        String upsertOutletSql =
            "INSERT INTO outlets (outlet_code, business_id, outlet_name, location) VALUES (?, ?, ?, ?) " +
            "ON DUPLICATE KEY UPDATE business_id = VALUES(business_id), outlet_name = VALUES(outlet_name), " +
            "location = VALUES(location)";

        String upsertProductSql =
            "INSERT INTO products (product_id, sku, outlet_code, product_name, product_type, category, unit, attribute_note, price, stock, todays_sales) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
            "ON DUPLICATE KEY UPDATE sku = VALUES(sku), outlet_code = VALUES(outlet_code), product_name = VALUES(product_name), " +
            "product_type = VALUES(product_type), category = VALUES(category), unit = VALUES(unit), attribute_note = VALUES(attribute_note), " +
            "price = VALUES(price), stock = VALUES(stock), todays_sales = VALUES(todays_sales)";

        String deleteHistorySql = "DELETE FROM sales_history WHERE product_id = ?";
        String insertHistorySql = "INSERT INTO sales_history (product_id, day_index, units_sold) VALUES (?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            boolean originalAutoCommit = conn.getAutoCommit();
            conn.setAutoCommit(false);

            try (PreparedStatement bizPs = conn.prepareStatement(upsertBusinessSql);
                 PreparedStatement outPs = conn.prepareStatement(upsertOutletSql);
                 PreparedStatement prodPs = conn.prepareStatement(upsertProductSql);
                 PreparedStatement delHistPs = conn.prepareStatement(deleteHistorySql);
                 PreparedStatement insHistPs = conn.prepareStatement(insertHistorySql)) {

                for (Business biz : manager.getBusinesses().values()) {
                    bizPs.setString(1, biz.getBusinessId());
                    bizPs.setString(2, biz.getName());
                    bizPs.setString(3, biz.getBusinessType());
                    bizPs.setString(4, biz.getOwnerName());
                    bizPs.executeUpdate();

                    for (Outlet outlet : biz.getOutlets()) {
                        outPs.setString(1, outlet.getOutletCode());
                        outPs.setString(2, biz.getBusinessId());
                        outPs.setString(3, outlet.getName());
                        outPs.setString(4, outlet.getLocation());
                        outPs.executeUpdate();

                        for (Product p : outlet.getAllProducts()) {
                            String type = (p instanceof PerishableProduct) ? "PERISHABLE" : "NON_PERISHABLE";
                            prodPs.setString(1, p.getId());
                            prodPs.setString(2, p.getProductCode());
                            prodPs.setString(3, outlet.getOutletCode());
                            prodPs.setString(4, p.getName());
                            prodPs.setString(5, type);
                            prodPs.setString(6, p.getCategory());
                            prodPs.setString(7, p.getUnit());
                            prodPs.setString(8, p.getAttributeNote());
                            prodPs.setDouble(9, p.getPrice());
                            prodPs.setInt(10, p.getStock());
                            prodPs.setInt(11, p.getTodaysSales());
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
     * Loads businesses, outlets, products, and 14-day sales histories from MySQL.
     * Demonstrates Statement, PreparedStatement, ResultSet, executeQuery().
     */
    public boolean loadIntoManager(InventoryManager manager) throws SQLException {
        String bizSql = "SELECT business_id, business_name, business_type, owner_name FROM businesses ORDER BY business_id";
        String outSql = "SELECT outlet_code, business_id, outlet_name, location FROM outlets ORDER BY outlet_code";
        String prodSql = "SELECT product_id, sku, outlet_code, product_name, product_type, category, unit, attribute_note, price, stock, todays_sales FROM products ORDER BY product_id";
        String histSql = "SELECT units_sold FROM sales_history WHERE product_id = ? ORDER BY day_index ASC";
        String transferSql = "SELECT business_id, source_outlet_code, dest_outlet_code, sku, product_name, unit, quantity, source_stock_before, source_stock_after, dest_stock_before, dest_stock_after, note FROM stock_transfers ORDER BY id DESC LIMIT 50";

        try (Connection conn = DatabaseConnection.getConnection()) {
            List<Business> loadedBusinesses = new ArrayList<Business>();

            try (Statement st = conn.createStatement();
                 ResultSet bizRs = st.executeQuery(bizSql)) {
                while (bizRs.next()) {
                    loadedBusinesses.add(new Business(
                        bizRs.getString("business_id"),
                        bizRs.getString("business_name"),
                        bizRs.getString("business_type"),
                        bizRs.getString("owner_name")
                    ));
                }
            }

            if (loadedBusinesses.isEmpty()) {
                return false;
            }

            manager.clearAll();
            for (Business b : loadedBusinesses) {
                manager.registerBusiness(b);
            }

            try (Statement outSt = conn.createStatement();
                 ResultSet outRs = outSt.executeQuery(outSql)) {
                while (outRs.next()) {
                    Outlet outlet = new Outlet(
                        outRs.getString("outlet_code"),
                        outRs.getString("business_id"),
                        outRs.getString("outlet_name"),
                        outRs.getString("location")
                    );
                    manager.registerOutlet(outlet);
                }
            }

            try (PreparedStatement prodPs = conn.prepareStatement(prodSql);
                 ResultSet prodRs = prodPs.executeQuery();
                 PreparedStatement histPs = conn.prepareStatement(histSql)) {

                while (prodRs.next()) {
                    String id = prodRs.getString("product_id");
                    String sku = prodRs.getString("sku");
                    String outletCode = prodRs.getString("outlet_code");
                    String name = prodRs.getString("product_name");
                    String type = prodRs.getString("product_type");
                    String category = prodRs.getString("category");
                    String unit = prodRs.getString("unit");
                    String attr = prodRs.getString("attribute_note");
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
                        ? new PerishableProduct(id, sku, name, price, stock, category, unit, attr, 3, history)
                        : new NonPerishableProduct(id, sku, name, price, stock, category, unit, attr, 12, history);
                    if (todaysSales > 0) {
                        product.recordSaleEntry(todaysSales);
                    }
                    try {
                        manager.addProduct(outletCode, product);
                    } catch (ProductNotFoundException ignored) {
                    }
                }
            }

            try (Statement trSt = conn.createStatement();
                 ResultSet trRs = trSt.executeQuery(transferSql)) {
                while (trRs.next()) {
                    manager.addLoadedTransferRecord(new StockTransfer(
                        trRs.getString("business_id"),
                        trRs.getString("source_outlet_code"),
                        trRs.getString("dest_outlet_code"),
                        trRs.getString("sku"),
                        trRs.getString("product_name"),
                        trRs.getString("unit"),
                        trRs.getInt("quantity"),
                        trRs.getInt("source_stock_before"),
                        trRs.getInt("source_stock_after"),
                        trRs.getInt("dest_stock_before"),
                        trRs.getInt("dest_stock_after"),
                        trRs.getString("note")
                    ));
                }
            } catch (SQLException ignored) {
            }

            return true;
        }
    }

    /**
     * Records a customer sale, undo, or restock and updates stock inside an atomic transaction.
     */
    public void recordTransaction(String productId, String outletCode, String sku,
                                  String actionType, int newStock, int newTodaysSales, int qty, String note) {
        String updateProdSql = "UPDATE products SET stock = ?, todays_sales = ? WHERE product_id = ?";
        String insertTxSql = "INSERT INTO sale_transactions (product_id, outlet_code, sku, action_type, quantity, note) VALUES (?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement upPs = conn.prepareStatement(updateProdSql);
                 PreparedStatement txPs = conn.prepareStatement(insertTxSql)) {

                upPs.setInt(1, newStock);
                upPs.setInt(2, newTodaysSales);
                upPs.setString(3, productId);
                upPs.executeUpdate();

                txPs.setString(1, productId);
                txPs.setString(2, outletCode);
                txPs.setString(3, sku);
                txPs.setString(4, actionType);
                txPs.setInt(5, qty);
                txPs.setString(6, note);
                txPs.executeUpdate();

                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
            }
        } catch (SQLException ignored) {
        }
    }

    /**
     * Persists an inter-outlet stock transfer atomically:
     * decrements source stock, increments destination stock, and inserts transfer record.
     */
    public void recordStockTransfer(String sourceProductId, int sourceNewStock,
                                    String destProductId, int destNewStock, StockTransfer transfer) {
        String updateStockSql = "UPDATE products SET stock = ? WHERE product_id = ?";
        String insertTransferSql =
            "INSERT INTO stock_transfers (business_id, source_outlet_code, dest_outlet_code, sku, product_name, unit, quantity, " +
            "source_stock_before, source_stock_after, dest_stock_before, dest_stock_after, note) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try (PreparedStatement srcPs = conn.prepareStatement(updateStockSql);
                 PreparedStatement dstPs = conn.prepareStatement(updateStockSql);
                 PreparedStatement trPs = conn.prepareStatement(insertTransferSql)) {

                srcPs.setInt(1, sourceNewStock);
                srcPs.setString(2, sourceProductId);
                srcPs.executeUpdate();

                dstPs.setInt(1, destNewStock);
                dstPs.setString(2, destProductId);
                dstPs.executeUpdate();

                trPs.setString(1, transfer.getBusinessId());
                trPs.setString(2, transfer.getSourceOutletCode());
                trPs.setString(3, transfer.getDestOutletCode());
                trPs.setString(4, transfer.getProductCode());
                trPs.setString(5, transfer.getProductName());
                trPs.setString(6, transfer.getUnit());
                trPs.setInt(7, transfer.getQuantity());
                trPs.setInt(8, transfer.getSourceStockBefore());
                trPs.setInt(9, transfer.getSourceStockAfter());
                trPs.setInt(10, transfer.getDestStockBefore());
                trPs.setInt(11, transfer.getDestStockAfter());
                trPs.setString(12, transfer.getNote());
                trPs.executeUpdate();

                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
            }
        } catch (SQLException ignored) {
        }
    }

    public void upsertBusiness(Business biz) {
        if (biz == null) return;
        String sql = "INSERT INTO businesses (business_id, business_name, business_type, owner_name) VALUES (?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE business_name = VALUES(business_name), business_type = VALUES(business_type), owner_name = VALUES(owner_name)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, biz.getBusinessId());
            ps.setString(2, biz.getName());
            ps.setString(3, biz.getBusinessType());
            ps.setString(4, biz.getOwnerName());
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    public void upsertOutlet(Outlet outlet) {
        if (outlet == null) return;
        String sql = "INSERT INTO outlets (outlet_code, business_id, outlet_name, location) VALUES (?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE business_id = VALUES(business_id), outlet_name = VALUES(outlet_name), location = VALUES(location)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, outlet.getOutletCode());
            ps.setString(2, outlet.getBusinessId());
            ps.setString(3, outlet.getName());
            ps.setString(4, outlet.getLocation());
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    public void upsertProduct(String outletCode, Product p) {
        if (p == null) return;
        String sql = "INSERT INTO products (product_id, sku, outlet_code, product_name, product_type, category, unit, attribute_note, price, stock, todays_sales) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                "ON DUPLICATE KEY UPDATE sku = VALUES(sku), outlet_code = VALUES(outlet_code), product_name = VALUES(product_name), " +
                "product_type = VALUES(product_type), category = VALUES(category), unit = VALUES(unit), attribute_note = VALUES(attribute_note), " +
                "price = VALUES(price), stock = VALUES(stock), todays_sales = VALUES(todays_sales)";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            String type = (p instanceof PerishableProduct) ? "PERISHABLE" : "NON_PERISHABLE";
            ps.setString(1, p.getId());
            ps.setString(2, p.getProductCode());
            ps.setString(3, outletCode);
            ps.setString(4, p.getName());
            ps.setString(5, type);
            ps.setString(6, p.getCategory());
            ps.setString(7, p.getUnit());
            ps.setString(8, p.getAttributeNote());
            ps.setDouble(9, p.getPrice());
            ps.setInt(10, p.getStock());
            ps.setInt(11, p.getTodaysSales());
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }

    public void deleteProduct(String productId) {
        String sql = "DELETE FROM products WHERE product_id = ?";
        try (Connection conn = DatabaseConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, productId);
            ps.executeUpdate();
        } catch (SQLException ignored) {
        }
    }
}
