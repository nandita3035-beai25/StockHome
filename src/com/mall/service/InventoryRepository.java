package com.mall.service;

import com.mall.model.Business;
import com.mall.model.NonPerishableProduct;
import com.mall.model.Outlet;
import com.mall.model.PerishableProduct;
import com.mall.model.Product;
import com.mall.model.SaleTransaction;
import com.mall.model.StockTransfer;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * JDBC repository: loads one dataset from MySQL into an InventoryManager,
 * and saves the whole dataset back after every change.
 *
 * Saving runs inside ONE transaction (setAutoCommit(false) ... commit()), so the
 * database is never left half-updated: if any statement fails, rollback() undoes it all.
 */
public class InventoryRepository {

    // =========================================================================
    // LOAD
    // =========================================================================

    /**
     * Loads a dataset into the manager. Returns false if the dataset has never
     * been saved (no row in app_settings), so the caller can seed it first.
     */
    public boolean loadDataset(InventoryManager manager) throws SQLException {
        String ds = manager.getDataset();
        try (Connection conn = DatabaseConnection.getConnection()) {

            // 1. Settings row
            int currentDay;
            double multiplier;
            int txCounter;
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT current_day, demand_multiplier, tx_counter FROM app_settings WHERE dataset = ?")) {
                ps.setString(1, ds);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return false;
                    }
                    currentDay = rs.getInt("current_day");
                    multiplier = rs.getDouble("demand_multiplier");
                    txCounter = rs.getInt("tx_counter");
                }
            }

            manager.clearAll();
            manager.setCurrentDay(currentDay);
            manager.setTxCounter(txCounter);
            manager.getDemandPredictor().setDemandMultiplier(multiplier);

            // 2. Businesses
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT business_id, business_name, business_type, owner_name FROM businesses "
                    + "WHERE dataset = ? ORDER BY position")) {
                ps.setString(1, ds);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        manager.registerBusiness(new Business(rs.getString("business_id"),
                                rs.getString("business_name"), rs.getString("business_type"),
                                rs.getString("owner_name")));
                    }
                }
            }

            // 3. Outlets
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT outlet_code, business_id, outlet_name, location FROM outlets "
                    + "WHERE dataset = ? ORDER BY position")) {
                ps.setString(1, ds);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        manager.registerOutlet(new Outlet(rs.getString("outlet_code"),
                                rs.getString("business_id"), rs.getString("outlet_name"),
                                rs.getString("location")));
                    }
                }
            }

            // 4. Products, each with its 14-day sales history
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT * FROM products WHERE dataset = ? ORDER BY position");
                 PreparedStatement histPs = conn.prepareStatement(
                    "SELECT units_sold FROM sales_history WHERE dataset = ? AND product_id = ? ORDER BY day_index")) {
                ps.setString(1, ds);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        String id = rs.getString("product_id");
                        List<Integer> history = new ArrayList<Integer>();
                        histPs.setString(1, ds);
                        histPs.setString(2, id);
                        try (ResultSet hrs = histPs.executeQuery()) {
                            while (hrs.next()) {
                                history.add(hrs.getInt("units_sold"));
                            }
                        }
                        Product product = buildProduct(rs.getString("product_type"), id, rs.getString("sku"),
                                rs.getString("product_name"), rs.getDouble("price"), rs.getInt("stock"),
                                rs.getString("category"), rs.getString("unit"), rs.getString("attribute_note"),
                                rs.getInt("extra_param"), history);
                        product.setTodaysSales(rs.getInt("todays_sales"));
                        try {
                            manager.addProduct(rs.getString("outlet_code"), product);
                        } catch (Exception e) {
                            throw new SQLException("Could not load product " + id + ": " + e.getMessage());
                        }
                    }
                }
            }

            // 5. Ledger (newest first)
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT * FROM sale_transactions WHERE dataset = ? ORDER BY tx_no DESC LIMIT "
                    + InventoryManager.LEDGER_LIMIT)) {
                ps.setString(1, ds);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        manager.addLoadedLedgerEntry(new SaleTransaction(rs.getInt("tx_no"),
                                rs.getString("product_id"), rs.getString("sku"), rs.getString("outlet_code"),
                                rs.getString("product_name"), rs.getString("action_type"), rs.getInt("quantity"),
                                rs.getDouble("amount"), rs.getString("note"), rs.getInt("day_no"),
                                rs.getInt("undone") == 1));
                    }
                }
            }

            // 6. Stock transfers (newest first)
            try (PreparedStatement ps = conn.prepareStatement(
                    "SELECT * FROM stock_transfers WHERE dataset = ? ORDER BY transfer_no DESC LIMIT "
                    + InventoryManager.TRANSFER_LIMIT)) {
                ps.setString(1, ds);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        manager.addLoadedTransfer(new StockTransfer(rs.getInt("transfer_no"),
                                rs.getString("business_id"), rs.getString("source_outlet_code"),
                                rs.getString("dest_outlet_code"), rs.getString("sku"), rs.getString("product_name"),
                                rs.getString("unit"), rs.getInt("quantity"),
                                rs.getInt("source_stock_before"), rs.getInt("source_stock_after"),
                                rs.getInt("dest_stock_before"), rs.getInt("dest_stock_after"),
                                rs.getString("note"), rs.getInt("day_no")));
                    }
                }
            }

            manager.rebuildUndoStack();
            return true;
        }
    }

    /** Creates the right subclass from the product_type column (polymorphism). */
    public static Product buildProduct(String type, String id, String sku, String name, double price, int stock,
                                       String category, String unit, String note, int extraParam,
                                       List<Integer> history) {
        if ("PERISHABLE".equalsIgnoreCase(type)) {
            return new PerishableProduct(id, sku, name, price, stock, category, unit, note, extraParam, history);
        }
        return new NonPerishableProduct(id, sku, name, price, stock, category, unit, note, extraParam, history);
    }

    // =========================================================================
    // SAVE
    // =========================================================================

    /**
     * Replaces the stored copy of this dataset with the manager's current state,
     * inside a single transaction.
     */
    public void saveDataset(InventoryManager manager) throws SQLException {
        String ds = manager.getDataset();
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                writeSettings(conn, manager);
                deleteDatasetRows(conn, ds);
                writeBusinessesOutletsProducts(conn, manager);
                writeLedger(conn, manager);
                writeTransfers(conn, manager);
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    /** Removes every row of a dataset, including its settings row (used by SelfCheck to clean up). */
    public void deleteDataset(String dataset) throws SQLException {
        try (Connection conn = DatabaseConnection.getConnection()) {
            conn.setAutoCommit(false);
            try {
                deleteDatasetRows(conn, dataset);
                try (PreparedStatement ps = conn.prepareStatement("DELETE FROM app_settings WHERE dataset = ?")) {
                    ps.setString(1, dataset);
                    ps.executeUpdate();
                }
                conn.commit();
            } catch (SQLException ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    private void writeSettings(Connection conn, InventoryManager manager) throws SQLException {
        String sql = "INSERT INTO app_settings (dataset, current_day, demand_multiplier, tx_counter) VALUES (?, ?, ?, ?) "
                + "ON DUPLICATE KEY UPDATE current_day = VALUES(current_day), "
                + "demand_multiplier = VALUES(demand_multiplier), tx_counter = VALUES(tx_counter)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, manager.getDataset());
            ps.setInt(2, manager.getCurrentDay());
            ps.setDouble(3, manager.getDemandPredictor().getDemandMultiplier());
            ps.setInt(4, manager.getTxCounter());
            ps.executeUpdate();
        }
    }

    /** Deleting the businesses cascades to outlets, products and sales history (foreign keys). */
    private void deleteDatasetRows(Connection conn, String ds) throws SQLException {
        String[] tables = {"businesses", "sale_transactions", "stock_transfers"};
        for (String table : tables) {
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM " + table + " WHERE dataset = ?")) {
                ps.setString(1, ds);
                ps.executeUpdate();
            }
        }
    }

    private void writeBusinessesOutletsProducts(Connection conn, InventoryManager manager) throws SQLException {
        String ds = manager.getDataset();
        try (PreparedStatement bizPs = conn.prepareStatement(
                "INSERT INTO businesses (dataset, business_id, business_name, business_type, owner_name, position) "
                + "VALUES (?, ?, ?, ?, ?, ?)");
             PreparedStatement outPs = conn.prepareStatement(
                "INSERT INTO outlets (dataset, outlet_code, business_id, outlet_name, location, position) "
                + "VALUES (?, ?, ?, ?, ?, ?)");
             PreparedStatement prodPs = conn.prepareStatement(
                "INSERT INTO products (dataset, product_id, sku, outlet_code, product_name, product_type, category, "
                + "unit, attribute_note, extra_param, price, stock, todays_sales, position) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
             PreparedStatement histPs = conn.prepareStatement(
                "INSERT INTO sales_history (dataset, product_id, day_index, units_sold) VALUES (?, ?, ?, ?)")) {

            int bizPos = 0;
            int outPos = 0;
            int prodPos = 0;
            for (Business biz : manager.getBusinesses().values()) {
                bizPs.setString(1, ds);
                bizPs.setString(2, biz.getBusinessId());
                bizPs.setString(3, biz.getName());
                bizPs.setString(4, biz.getBusinessType());
                bizPs.setString(5, biz.getOwnerName());
                bizPs.setInt(6, bizPos++);
                bizPs.addBatch();

                for (Outlet outlet : biz.getOutlets()) {
                    outPs.setString(1, ds);
                    outPs.setString(2, outlet.getOutletCode());
                    outPs.setString(3, biz.getBusinessId());
                    outPs.setString(4, outlet.getName());
                    outPs.setString(5, outlet.getLocation());
                    outPs.setInt(6, outPos++);
                    outPs.addBatch();

                    for (Product p : outlet.getAllProducts()) {
                        prodPs.setString(1, ds);
                        prodPs.setString(2, p.getId());
                        prodPs.setString(3, p.getProductCode());
                        prodPs.setString(4, outlet.getOutletCode());
                        prodPs.setString(5, p.getName());
                        prodPs.setString(6, productType(p));
                        prodPs.setString(7, p.getCategory());
                        prodPs.setString(8, p.getUnit());
                        prodPs.setString(9, p.getAttributeNote());
                        prodPs.setInt(10, extraParam(p));
                        prodPs.setDouble(11, p.getPrice());
                        prodPs.setInt(12, p.getStock());
                        prodPs.setInt(13, p.getTodaysSales());
                        prodPs.setInt(14, prodPos++);
                        prodPs.addBatch();

                        List<Integer> hist = p.getSalesHistory();
                        for (int i = 0; i < hist.size(); i++) {
                            histPs.setString(1, ds);
                            histPs.setString(2, p.getId());
                            histPs.setInt(3, i);
                            histPs.setInt(4, hist.get(i));
                            histPs.addBatch();
                        }
                    }
                }
            }
            // Parents before children, so the foreign keys are satisfied
            bizPs.executeBatch();
            outPs.executeBatch();
            prodPs.executeBatch();
            histPs.executeBatch();
        }
    }

    private void writeLedger(Connection conn, InventoryManager manager) throws SQLException {
        String sql = "INSERT INTO sale_transactions (dataset, tx_no, product_id, outlet_code, sku, product_name, "
                + "action_type, quantity, amount, note, day_no, undone) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (SaleTransaction tx : manager.getLedger()) {
                ps.setString(1, manager.getDataset());
                ps.setInt(2, tx.getTransactionId());
                ps.setString(3, tx.getProductId());
                ps.setString(4, tx.getOutletCode());
                ps.setString(5, tx.getProductCode());
                ps.setString(6, tx.getProductName());
                ps.setString(7, tx.getActionType());
                ps.setInt(8, tx.getQuantity());
                ps.setDouble(9, tx.getTotalAmount());
                ps.setString(10, tx.getNote());
                ps.setInt(11, tx.getDayNo());
                ps.setInt(12, tx.isUndone() ? 1 : 0);
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private void writeTransfers(Connection conn, InventoryManager manager) throws SQLException {
        String sql = "INSERT INTO stock_transfers (dataset, transfer_no, business_id, source_outlet_code, "
                + "dest_outlet_code, sku, product_name, unit, quantity, source_stock_before, source_stock_after, "
                + "dest_stock_before, dest_stock_after, note, day_no) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            for (StockTransfer t : manager.getTransferHistory()) {
                ps.setString(1, manager.getDataset());
                ps.setInt(2, t.getTransferId());
                ps.setString(3, t.getBusinessId());
                ps.setString(4, t.getSourceOutletCode());
                ps.setString(5, t.getDestOutletCode());
                ps.setString(6, t.getProductCode());
                ps.setString(7, t.getProductName());
                ps.setString(8, t.getUnit());
                ps.setInt(9, t.getQuantity());
                ps.setInt(10, t.getSourceStockBefore());
                ps.setInt(11, t.getSourceStockAfter());
                ps.setInt(12, t.getDestStockBefore());
                ps.setInt(13, t.getDestStockAfter());
                ps.setString(14, t.getNote());
                ps.setInt(15, t.getDayNo());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public static String productType(Product p) {
        return (p instanceof PerishableProduct) ? "PERISHABLE" : "NON_PERISHABLE";
    }

    /** Shelf life (days) for perishables, warranty (months) for non-perishables. */
    public static int extraParam(Product p) {
        if (p instanceof PerishableProduct) {
            return ((PerishableProduct) p).getShelfLifeDays();
        }
        return ((NonPerishableProduct) p).getWarrantyMonths();
    }
}
