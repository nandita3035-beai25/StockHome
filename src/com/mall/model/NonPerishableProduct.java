package com.mall.model;

import java.util.List;

/**
 * Subclass representing items that do not expire (Electronics, Clothing, Footwear).
 * 
 * Demonstrates:
 * - OOP: Inheritance (extends Product), Polymorphism (method overriding), super() call
 * - Domain-specific restock logic: Longer delivery times, larger safety buffers, no expiry risk.
 */
public class NonPerishableProduct extends Product {
    private int warrantyMonths; // Warranty duration provided to consumer

    public NonPerishableProduct(String id, String name, double price, int stock, String category, int warrantyMonths) {
        super(id, name, price, stock, category);
        this.warrantyMonths = warrantyMonths;
    }

    public NonPerishableProduct(String id, String name, double price, int stock, String category,
                                int warrantyMonths, List<Integer> initialHistory) {
        super(id, name, price, stock, category, initialHistory);
        this.warrantyMonths = warrantyMonths;
    }

    public NonPerishableProduct(String id, String productCode, String name, double price, int stock, String category,
                                String unit, String attributeNote, int warrantyMonths, List<Integer> initialHistory) {
        super(id, productCode, name, price, stock, category, unit, attributeNote, initialHistory);
        this.warrantyMonths = warrantyMonths;
    }

    /**
     * Non-perishable goods typically require longer supplier delivery times (5 days).
     */
    @Override
    public int calculateDeliveryTimeDays() {
        return 5;
    }

    /**
     * Non-perishable goods can hold a higher safety buffer (3.0x daily sales)
     * because items do not spoil.
     */
    @Override
    public int calculateSafetyStock() {
        double avg = averageDailySales();
        return (int) Math.ceil(avg * 3.0);
    }

    /**
     * Restock check:
     * Reorder Level = (Average Daily Sales * Delivery Time) + Safety Stock
     */
    @Override
    public boolean isReorderNeeded() {
        double avg = averageDailySales();
        int deliveryDays = calculateDeliveryTimeDays();
        int safetyStock = calculateSafetyStock();
        double reorderLevel = (avg * deliveryDays) + safetyStock;
        return this.getStock() <= reorderLevel;
    }

    public int getWarrantyMonths() {
        return warrantyMonths;
    }

    public void setWarrantyMonths(int warrantyMonths) {
        this.warrantyMonths = warrantyMonths;
    }

    @Override
    public String toString() {
        return super.toString() + String.format(" | [Non-Perishable - Warranty: %dm]", warrantyMonths);
    }
}
