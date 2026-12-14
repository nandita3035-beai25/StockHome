package com.mall.model;

import java.util.List;

/**
 * Subclass representing items prone to spoilage (Groceries, Food Court meals).
 * 
 * Demonstrates:
 * - OOP: Inheritance (extends Product), Polymorphism (method overriding), super() call
 * - Domain-specific restock logic: High turn-around, shorter delivery time, smaller safety stock
 *   to reduce waste from items expiring.
 */
public class PerishableProduct extends Product {
    private int shelfLifeDays; // Maximum days before item expires

    public PerishableProduct(String id, String name, double price, int stock, String category, int shelfLifeDays) {
        super(id, name, price, stock, category); // Invoke superclass constructor
        this.shelfLifeDays = shelfLifeDays;
    }

    public PerishableProduct(String id, String name, double price, int stock, String category, 
                            int shelfLifeDays, List<Integer> initialHistory) {
        super(id, name, price, stock, category, initialHistory);
        this.shelfLifeDays = shelfLifeDays;
    }

    public PerishableProduct(String id, String productCode, String name, double price, int stock, String category,
                             String unit, String attributeNote, int shelfLifeDays, List<Integer> initialHistory) {
        super(id, productCode, name, price, stock, category, unit, attributeNote, initialHistory);
        this.shelfLifeDays = shelfLifeDays;
    }

    /**
     * Perishable items have quick supplier delivery cycles (2 days) to keep stock fresh.
     */
    @Override
    public int calculateDeliveryTimeDays() {
        return 2;
    }

    /**
     * Safety stock buffer for perishables is small (1.5x daily sales)
     * so unsold items do not spoil.
     */
    @Override
    public int calculateSafetyStock() {
        double avg = averageDailySales();
        return (int) Math.ceil(avg * 1.5);
    }

    /**
     * Restock check: triggers when stock drops to or below:
     * (Average Daily Sales * Delivery Time) + Safety Stock
     */
    @Override
    public boolean isReorderNeeded() {
        double avg = averageDailySales();
        int deliveryDays = calculateDeliveryTimeDays();
        int safetyStock = calculateSafetyStock();
        double reorderLevel = (avg * deliveryDays) + safetyStock;
        return this.getStock() <= reorderLevel;
    }

    public int getShelfLifeDays() {
        return shelfLifeDays;
    }

    public void setShelfLifeDays(int shelfLifeDays) {
        this.shelfLifeDays = shelfLifeDays;
    }

    @Override
    public String toString() {
        return super.toString() + String.format(" | [Perishable - ShelfLife: %dd]", shelfLifeDays);
    }
}
