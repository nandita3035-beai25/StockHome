package com.mall.model;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Represents an individual retail store / warehouse outlet belonging to a Business.
 * Each outlet holds independent inventory, sales histories, predictions, and health.
 *
 * Replaces ShopZone cleanly with multi-business flexibility.
 */
public class Outlet {

    private final String outletCode;
    private final String businessId;
    private String name;
    private String location;
    private final Map<String, Product> productMap;

    public Outlet(String outletCode, String businessId, String name) {
        this(outletCode, businessId, name, "Main City Branch");
    }

    public Outlet(String outletCode, String businessId, String name, String location) {
        this.outletCode = outletCode.toUpperCase();
        this.businessId = businessId.toUpperCase();
        this.name = name;
        this.location = (location == null || location.trim().isEmpty()) ? "Standard Location" : location.trim();
        this.productMap = new LinkedHashMap<String, Product>();
    }

    public synchronized void addProduct(Product product) {
        if (product != null) {
            product.setOutletCode(this.outletCode);
            productMap.put(product.getId().toUpperCase(), product);
        }
    }

    public synchronized Product removeProduct(String productId) {
        if (productId == null) return null;
        return productMap.remove(productId.toUpperCase());
    }

    public synchronized Product getProduct(String productId) {
        if (productId == null) return null;
        return productMap.get(productId.toUpperCase());
    }

    public synchronized Product findByProductCode(String productCode) {
        if (productCode == null) return null;
        String target = productCode.trim().toUpperCase();
        for (Product p : productMap.values()) {
            if (p.getProductCode().equalsIgnoreCase(target)) {
                return p;
            }
        }
        return null;
    }

    public synchronized boolean hasProduct(String productId) {
        if (productId == null) return false;
        return productMap.containsKey(productId.toUpperCase());
    }

    public synchronized Collection<Product> getAllProducts() {
        return Collections.unmodifiableCollection(productMap.values());
    }

    public synchronized int getProductCount() {
        return productMap.size();
    }

    public synchronized int getTotalStockCount() {
        int total = 0;
        for (Product p : productMap.values()) {
            total += p.getStock();
        }
        return total;
    }

    public synchronized int getTodaysSales() {
        int total = 0;
        for (Product p : productMap.values()) {
            total += p.getTodaysSales();
        }
        return total;
    }

    /** Units sold at this outlet over the recorded history (last 14 days). */
    public synchronized int getHistorySales() {
        int total = 0;
        for (Product p : productMap.values()) {
            total += p.getHistoryTotal();
        }
        return total;
    }

    /** Estimated revenue at this outlet over the recorded history. */
    public synchronized double getHistoryRevenue() {
        double total = 0;
        for (Product p : productMap.values()) {
            total += p.getHistoryRevenue();
        }
        return total;
    }

    public synchronized UrgencyLevel getOutletStockHealth() {
        if (productMap.isEmpty()) {
            return UrgencyLevel.SAFE;
        }
        boolean hasWarning = false;
        for (Product p : productMap.values()) {
            int days = p.daysUntilStockout();
            if (days <= 2) {
                return UrgencyLevel.CRITICAL;
            } else if (days <= 5) {
                hasWarning = true;
            }
        }
        return hasWarning ? UrgencyLevel.WARNING : UrgencyLevel.SAFE;
    }

    public String getOutletCode() {
        return outletCode;
    }

    public String getBusinessId() {
        return businessId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        if (name != null && !name.trim().isEmpty()) {
            this.name = name.trim();
        }
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        if (location != null && !location.trim().isEmpty()) {
            this.location = location.trim();
        }
    }

    @Override
    public String toString() {
        return String.format("[%s] %s (%s) — %d items, %d units [%s]",
                outletCode, name, location, productMap.size(), getTotalStockCount(),
                getOutletStockHealth().getLabel());
    }
}
