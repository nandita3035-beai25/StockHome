package com.mall.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Represents a business entity (e.g. FreshMart Grocery, UrbanWear Clothing, TechHub Electronics)
 * that owns one or more physical retail outlets.
 *
 * Demonstrates OOP Encapsulation, Constructor Overloading, this() chaining, and Composition.
 */
public class Business {

    private final String businessId;
    private String name;
    private String businessType; // e.g., Grocery, Clothing, Electronics, Pharmacy, Bakery, Custom
    private String ownerName;
    private final Map<String, Outlet> outlets;

    public Business(String businessId, String name, String businessType) {
        this(businessId, name, businessType, "Business Owner");
    }

    public Business(String businessId, String name, String businessType, String ownerName) {
        this.businessId = businessId;
        this.name = name;
        this.businessType = (businessType == null || businessType.trim().isEmpty()) ? "General" : businessType.trim();
        this.ownerName = (ownerName == null || ownerName.trim().isEmpty()) ? "Business Owner" : ownerName.trim();
        this.outlets = new LinkedHashMap<String, Outlet>();
    }

    public synchronized void addOutlet(Outlet outlet) {
        if (outlet != null) {
            outlets.put(outlet.getOutletCode().toUpperCase(), outlet);
        }
    }

    public synchronized void removeOutlet(String outletCode) {
        if (outletCode != null) {
            outlets.remove(outletCode.toUpperCase());
        }
    }

    public synchronized Outlet getOutlet(String outletCode) {
        if (outletCode == null) return null;
        return outlets.get(outletCode.toUpperCase());
    }

    public synchronized List<Outlet> getOutlets() {
        return Collections.unmodifiableList(new ArrayList<Outlet>(outlets.values()));
    }

    public synchronized int getOutletCount() {
        return outlets.size();
    }

    public synchronized int getTotalProductCount() {
        int total = 0;
        for (Outlet outlet : outlets.values()) {
            total += outlet.getProductCount();
        }
        return total;
    }

    public synchronized int getTotalStockUnits() {
        int total = 0;
        for (Outlet outlet : outlets.values()) {
            total += outlet.getTotalStockCount();
        }
        return total;
    }

    public synchronized int getTodaysSales() {
        int total = 0;
        for (Outlet outlet : outlets.values()) {
            total += outlet.getTodaysSales();
        }
        return total;
    }

    public synchronized UrgencyLevel getBusinessHealth() {
        boolean hasWarning = false;
        for (Outlet outlet : outlets.values()) {
            UrgencyLevel level = outlet.getOutletStockHealth();
            if (level == UrgencyLevel.CRITICAL) {
                return UrgencyLevel.CRITICAL;
            }
            if (level == UrgencyLevel.WARNING) {
                hasWarning = true;
            }
        }
        return hasWarning ? UrgencyLevel.WARNING : UrgencyLevel.SAFE;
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

    public String getBusinessType() {
        return businessType;
    }

    public void setBusinessType(String businessType) {
        if (businessType != null && !businessType.trim().isEmpty()) {
            this.businessType = businessType.trim();
        }
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        if (ownerName != null && !ownerName.trim().isEmpty()) {
            this.ownerName = ownerName.trim();
        }
    }

    @Override
    public String toString() {
        return String.format("[%s] %s (%s) — %d outlet(s), %d products, %d units [%s]",
                businessId, name, businessType, getOutletCount(), getTotalProductCount(),
                getTotalStockUnits(), getBusinessHealth().getLabel());
    }
}
