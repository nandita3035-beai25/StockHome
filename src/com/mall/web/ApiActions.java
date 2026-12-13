package com.mall.web;

import com.mall.model.Business;
import com.mall.model.Outlet;
import com.mall.model.Product;
import com.mall.model.ReorderSuggestion;
import com.mall.model.SaleTransaction;
import com.mall.model.StockTransfer;
import com.mall.service.InventoryManager;
import com.mall.service.InventoryRepository;
import com.mall.util.DataSeeder;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Random;

/**
 * The actions behind each POST endpoint. Each method reads the request parameters,
 * validates them, changes the InventoryManager, and returns a message for the user.
 * Saving to MySQL is done afterwards by ApiHandler.
 *
 * Invalid input throws IllegalArgumentException (or one of the project's custom
 * exceptions); ApiHandler turns that into a 400 response with the message.
 */
public class ApiActions {

    private final Random random = new Random();

    // =========================================================================
    // SALES, UNDO, RESTOCK, NEXT DAY
    // =========================================================================

    public String sale(InventoryManager m, Map<String, String> p) throws Exception {
        String productId = required(p, "productId");
        int qty = positiveInt(p, "quantity");
        m.recordSale(productId, qty, p.get("note"));
        Product prod = m.getProductById(productId);
        return String.format("Sold %d %s of %s. Stock left: %d.", qty, prod.getUnit(), prod.getName(), prod.getStock());
    }

    public String undo(InventoryManager m) throws Exception {
        SaleTransaction reverted = m.undoLastSale();
        return String.format("Undid sale of %d x %s.", reverted.getQuantity(), reverted.getProductName());
    }

    public String restock(InventoryManager m, Map<String, String> p) throws Exception {
        String productId = required(p, "productId");
        int qty = positiveInt(p, "quantity");
        m.restockProduct(productId, qty, p.get("note"));
        Product prod = m.getProductById(productId);
        return String.format("Restocked +%d %s to %s (%s).", qty, prod.getUnit(), prod.getName(), prod.getOutletCode());
    }

    /** Restocks every product in the current business/outlet scope that has a suggested restock. */
    public String restockAll(InventoryManager m, Map<String, String> p) throws Exception {
        PriorityQueue<ReorderSuggestion> queue = m.generateUrgencyQueue(p.get("businessId"), p.get("outletCode"));
        int products = 0;
        int units = 0;
        while (!queue.isEmpty()) {
            ReorderSuggestion s = queue.poll();
            if (s.getSuggestedQuantity() > 0) {
                m.restockProduct(s.getProduct().getId(), s.getSuggestedQuantity(), "Batch urgent reorder");
                products++;
                units += s.getSuggestedQuantity();
            }
        }
        if (products == 0) {
            return "Nothing to restock: every product in this view has a healthy buffer.";
        }
        return String.format("Restocked %d product(s), %d units in total.", products, units);
    }

    public String nextDay(InventoryManager m) {
        int sold = m.nextDay();
        return String.format("Day closed (%d units rolled into the 14-day history). Now on Day %d.", sold, m.getCurrentDay());
    }

    // =========================================================================
    // TRANSFERS & DEMAND MULTIPLIER
    // =========================================================================

    public String transfer(InventoryManager m, Map<String, String> p) throws Exception {
        StockTransfer t = m.executeStockTransfer(required(p, "sourceProductId"), required(p, "destProductId"),
                positiveInt(p, "quantity"), p.get("note"));
        return String.format("Transferred %d %s of %s: %s -> %s.", t.getQuantity(), t.getUnit(),
                t.getProductName(), t.getSourceOutletCode(), t.getDestOutletCode());
    }

    public String multiplier(InventoryManager m, Map<String, String> p) {
        double value = decimal(p, "value");
        if (value < 0.5 || value > 3.0) {
            throw new IllegalArgumentException("Demand multiplier must be between 0.5 and 3.0.");
        }
        m.getDemandPredictor().setDemandMultiplier(value);
        return String.format("Demand multiplier set to %.2fx.", value);
    }

    // =========================================================================
    // BUSINESSES (SETUP WIZARD) & OUTLETS
    // =========================================================================

    /**
     * Creates a business with its outlets (and optional starter products) in one step.
     * Parameters: businessName, businessType, ownerName, businessId (optional),
     * includeStarterSkus, outletCount, then outletCode0/outletName0/outletLocation0, ...
     * Returns the new business ID, so the website can open it straight away.
     */
    public String onboarding(InventoryManager m, Map<String, String> p) throws Exception {
        String name = required(p, "businessName");
        String type = text(p, "businessType", "Custom");
        String owner = text(p, "ownerName", "Business Owner");

        String bizId = text(p, "businessId", "").toUpperCase();
        if (bizId.isEmpty()) {
            String letters = name.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
            bizId = "BIZ-" + letters.substring(0, Math.min(6, letters.length())) + (10 + random.nextInt(89));
        }
        while (m.getBusiness(bizId) != null) {
            bizId = bizId + "-" + random.nextInt(99);
        }
        m.registerBusiness(new Business(bizId, name, type, owner));

        int outletCount = Math.max(1, Math.min(10, intValue(p, "outletCount", 1)));
        List<String> createdCodes = new ArrayList<String>();
        for (int i = 0; i < outletCount; i++) {
            String code = text(p, "outletCode" + i, "").toUpperCase();
            if (code.isEmpty()) {
                code = bizId.substring(0, Math.min(3, bizId.length())) + "-" + (i + 1);
            }
            while (m.getOutlet(code) != null) {
                code = code + "-" + (10 + random.nextInt(89));
            }
            String outletName = text(p, "outletName" + i, name + " Branch " + (i + 1));
            String location = text(p, "outletLocation" + i, "Main District");
            m.registerOutlet(new Outlet(code, bizId, outletName, location));
            createdCodes.add(code);
        }

        if ("true".equalsIgnoreCase(p.get("includeStarterSkus"))) {
            DataSeeder.seedStarterProducts(m, type, createdCodes);
        }
        return bizId;
    }

    public String deleteBusiness(InventoryManager m, Map<String, String> p) {
        String bizId = required(p, "businessId");
        m.removeBusiness(bizId);
        return "Removed business " + bizId + ".";
    }

    /** Creates an outlet, or edits one when editCode is given. */
    public String saveOutlet(InventoryManager m, Map<String, String> p) {
        String name = required(p, "name");
        String location = text(p, "location", "Main Branch");
        String editCode = text(p, "editCode", "");
        if (!editCode.isEmpty()) {
            m.updateOutlet(editCode, name, location);
            return "Updated outlet " + editCode + ".";
        }
        String code = required(p, "outletCode").toUpperCase();
        if (m.getOutlet(code) != null) {
            throw new IllegalArgumentException("Outlet code must be unique and non-empty.");
        }
        m.registerOutlet(new Outlet(code, required(p, "businessId"), name, location));
        return "Created outlet " + name + " (" + code + ").";
    }

    public String deleteOutlet(InventoryManager m, Map<String, String> p) {
        String code = required(p, "outletCode");
        m.removeOutlet(code);
        return "Deleted outlet " + code + ".";
    }

    // =========================================================================
    // PRODUCTS
    // =========================================================================

    /**
     * Creates a product, or edits one when editId is given.
     * Parameters: outletCode, sku, name, productType, category, unit, price, stock, attributeNote,
     * and for new products seedAvg (fills 14 days of history around that daily average).
     */
    public String saveProduct(InventoryManager m, Map<String, String> p) throws Exception {
        String sku = required(p, "sku").toUpperCase();
        String name = required(p, "name");
        String type = text(p, "productType", "NON_PERISHABLE").toUpperCase();
        String category = required(p, "category");
        String unit = text(p, "unit", "pcs");
        String note = text(p, "attributeNote", "");
        double price = decimal(p, "price");
        int stock = intValue(p, "stock", -1);
        if (price < 0) {
            throw new IllegalArgumentException("Price cannot be negative.");
        }
        if (stock < 0) {
            throw new IllegalArgumentException("Stock must be a whole number of 0 or more.");
        }
        int defaultExtra = "PERISHABLE".equals(type) ? 5 : 12;

        String editId = text(p, "editId", "");
        if (!editId.isEmpty()) {
            Product old = m.getProductById(editId);
            boolean sameType = InventoryRepository.productType(old).equals(type);
            int extra = sameType ? InventoryRepository.extraParam(old) : defaultExtra;
            Product updated = InventoryRepository.buildProduct(type, old.getId(), sku, name, price, stock,
                    category, unit, note, extra, old.getSalesHistory());
            updated.setTodaysSales(old.getTodaysSales());
            m.replaceProduct(updated);
            return "Updated " + name + ".";
        }

        String outletCode = required(p, "outletCode").toUpperCase();
        String id = outletCode + "-" + sku;
        while (m.hasProduct(id)) {
            id = outletCode + "-" + sku + "-" + (10 + random.nextInt(89));
        }
        int seedAvg = Math.max(0, intValue(p, "seedAvg", 0));
        List<Integer> history = new ArrayList<Integer>();
        if (seedAvg > 0) {
            for (int i = 0; i < 14; i++) {
                history.add(Math.max(0, seedAvg + ((i % 3) - 1)));
            }
        }
        m.addProduct(outletCode, InventoryRepository.buildProduct(type, id, sku, name, price, stock,
                category, unit, note, defaultExtra, history));
        return "Added " + name + " (" + id + ") to " + outletCode + ".";
    }

    public String deleteProduct(InventoryManager m, Map<String, String> p) throws Exception {
        String id = required(p, "productId");
        m.removeProduct(id);
        return "Deleted product " + id + ".";
    }

    // =========================================================================
    // PARAMETER HELPERS (validation with clear messages)
    // =========================================================================

    private static String required(Map<String, String> p, String key) {
        String value = p.get(key);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Missing required field: " + key);
        }
        return value.trim();
    }

    private static String text(Map<String, String> p, String key, String fallback) {
        String value = p.get(key);
        return (value == null || value.trim().isEmpty()) ? fallback : value.trim();
    }

    private static int intValue(Map<String, String> p, String key, int fallback) {
        String value = p.get(key);
        if (value == null || value.trim().isEmpty()) {
            return fallback;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a whole number.");
        }
    }

    private static int positiveInt(Map<String, String> p, String key) {
        int value = intValue(p, key, 0);
        if (value <= 0) {
            throw new IllegalArgumentException("Quantity must be a positive whole number.");
        }
        return value;
    }

    private static double decimal(Map<String, String> p, String key) {
        String value = required(p, key);
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(key + " must be a number.");
        }
    }
}
