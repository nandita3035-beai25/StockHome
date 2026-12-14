package com.mall.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Abstract base class representing a retail product at a specific Business Outlet.
 *
 * Demonstrates:
 * - OOP: Abstraction (abstract class), Encapsulation (private fields), Inheritance base
 * - Static keyword: static counter for total products created + shared multiplier
 * - 'this' keyword: disambiguating instance variables and constructor chaining
 * - Interfaces: implements Predictable and Comparable<Product>
 * - Collections: ArrayList for salesHistory
 * - Wrapper Classes: Integer for sales history records
 */
public abstract class Product implements Predictable, Comparable<Product> {
    // Static variables shared across all instances
    private static int totalProductsCreated = 0;
    private static double globalDemandMultiplier = 1.0;

    // Encapsulated instance variables
    private String id;            // Unique entry ID per outlet (e.g., FMN-MILK1L)
    private String productCode;   // Shared Product ID across outlets for transfers (e.g., MILK1L)
    private String outletCode;    // Owning outlet code (e.g., FM-N)
    private String name;
    private double price;
    private int stock;
    private String category;
    private String unit;          // Measurement unit (e.g., pcs, pack, litre, kg)
    private String attributeNote; // Optional detail (Size, Expiry, or Brand)
    private int todaysSales = 0;  // Tracks units sold today before closeDay()
    private List<Integer> salesHistory; // ArrayList storing past daily sales units

    /**
     * Parameterized Constructor
     */
    public Product(String id, String name, double price, int stock, String category) {
        this.id = id;
        this.productCode = id;
        this.outletCode = "DEFAULT";
        this.name = name;
        this.price = price;
        this.stock = stock;
        this.category = category;
        this.unit = "pcs";
        this.attributeNote = "";
        this.salesHistory = new ArrayList<Integer>();

        Product.totalProductsCreated++;
    }

    /**
     * Overloaded Constructor with initial sales history
     */
    public Product(String id, String name, double price, int stock, String category, List<Integer> initialHistory) {
        this(id, name, price, stock, category);
        if (initialHistory != null) {
            for (Integer units : initialHistory) {
                this.salesHistory.add(units);
            }
        }
    }

    /**
     * Full Overloaded Constructor for Multi-Outlet Product ID, unit, and detail note
     */
    public Product(String id, String productCode, String name, double price, int stock, String category,
                   String unit, String attributeNote, List<Integer> initialHistory) {
        this(id, name, price, stock, category, initialHistory);
        if (productCode != null && !productCode.trim().isEmpty()) {
            this.productCode = productCode.trim().toUpperCase();
        }
        if (unit != null && !unit.trim().isEmpty()) {
            this.unit = unit.trim();
        }
        if (attributeNote != null) {
            this.attributeNote = attributeNote.trim();
        }
    }

    // ==========================================
    // ABSTRACT METHODS (Polymorphism & Abstraction)
    // ==========================================

    /**
     * Calculates the extra safety buffer kept to prevent running out during delivery.
     * Overridden differently by PerishableProduct vs NonPerishableProduct.
     */
    public abstract int calculateSafetyStock();

    /**
     * Returns supplier delivery time in days for restocking.
     */
    public abstract int calculateDeliveryTimeDays();

    /**
     * Evaluates whether current inventory has fallen to or below the Reorder Level:
     * Reorder Level = (Average Daily Sales * Delivery Time) + Safety Stock
     */
    public abstract boolean isReorderNeeded();

    // ==========================================
    // PREDICTABLE INTERFACE IMPLEMENTATION
    // ==========================================

    public static void setGlobalDemandMultiplier(double multiplier) {
        if (multiplier > 0.0) {
            globalDemandMultiplier = multiplier;
        }
    }

    public static double getGlobalDemandMultiplier() {
        return globalDemandMultiplier;
    }

    /**
     * Calculates the simple average daily sales:
     * (Total historical sales / Number of recorded days) * globalDemandMultiplier.
     * Handles empty sales history safely by returning 0.0.
     */
    public double calculateAverageDailySales() {
        if (salesHistory == null || salesHistory.isEmpty()) {
            return 0.0;
        }
        int totalSales = 0;
        for (int i = 0; i < salesHistory.size(); i++) {
            totalSales += salesHistory.get(i);
        }
        double baseAvg = (double) totalSales / salesHistory.size();
        return baseAvg * globalDemandMultiplier;
    }

    /**
     * Baseline arithmetic mean of historical daily sales before surge multiplier.
     */
    public double calculateBaselineDailySales() {
        if (salesHistory == null || salesHistory.isEmpty()) {
            return 0.0;
        }
        int sum = 0;
        for (int i = 0; i < salesHistory.size(); i++) {
            sum += salesHistory.get(i);
        }
        return (double) sum / salesHistory.size();
    }

    /**
     * Implements Predictable: returns the active average daily sales velocity.
     */
    @Override
    public double averageDailySales() {
        return calculateAverageDailySales();
    }

    /**
     * Calculates days until stockout: floor(Current Stock / Average Daily Sales).
     * Handles zero stock (0 days) and zero demand (999) safely.
     */
    @Override
    public int daysUntilStockout() {
        if (this.stock <= 0) {
            return 0;
        }
        double avg = calculateAverageDailySales();
        if (avg <= 0.0001) {
            return 999; // Zero demand or no sales recorded yet
        }
        int days = (int) Math.floor(this.stock / avg);
        return Math.max(0, days);
    }

    // ==========================================
    // BUSINESS LOGIC & STATE MUTATION
    // ==========================================

    /**
     * Adds units to current stock.
     */
    public synchronized void addStock(int units) {
        if (units > 0) {
            this.stock += units;
        }
    }

    /**
     * Reduces current stock by sold units.
     */
    public synchronized void deductStock(int units) {
        if (units > 0 && units <= this.stock) {
            this.stock -= units;
        }
    }

    /**
     * Records today's sales units without appending to 14-day history yet.
     */
    public synchronized void recordSaleEntry(int units) {
        if (units > 0) {
            this.todaysSales += units;
        }
    }

    /**
     * Closes today's sales: appends today's sales figure to 14-day history,
     * resets today's sales to 0, and trims history so it stays at max 14 days.
     */
    public synchronized void closeDay() {
        this.salesHistory.add(Integer.valueOf(this.todaysSales));
        this.todaysSales = 0;
        while (this.salesHistory.size() > 14) {
            this.salesHistory.remove(0); // Discard oldest entry
        }
    }

    public synchronized int getTodaysSales() {
        return todaysSales;
    }

    public synchronized void setTodaysSales(int todaysSales) {
        this.todaysSales = Math.max(0, todaysSales);
    }

    public synchronized void deductTodaysSales(int units) {
        this.todaysSales = Math.max(0, this.todaysSales - units);
    }

    /** Units sold over the recorded history (up to the last 14 days), not counting today. */
    public int getHistoryTotal() {
        int total = 0;
        for (Integer sale : salesHistory) {
            total += sale.intValue();
        }
        return total;
    }

    /** Estimated revenue over the recorded history: units sold x price. */
    public double getHistoryRevenue() {
        return getHistoryTotal() * price;
    }

    /** Value of the stock currently held: stock x price. */
    public double getStockValue() {
        return getStock() * price;
    }

    /**
     * Sum of all past units sold across recorded history plus today's sales.
     */
    public int getTotalUnitsSold() {
        int total = todaysSales;
        for (Integer sale : salesHistory) {
            total += sale.intValue();
        }
        return total;
    }

    // ==========================================
    // COMPARABLE INTERFACE IMPLEMENTATION
    // ==========================================

    /**
     * Natural ordering for Product: by product ID (lexicographical order).
     */
    @Override
    public int compareTo(Product other) {
        if (other == null) {
            return 1;
        }
        return this.id.compareToIgnoreCase(other.id);
    }

    // ==========================================
    // GETTERS & SETTERS
    // ==========================================

    public static int getTotalProductsCreated() {
        return totalProductsCreated;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public synchronized int getStock() {
        return stock;
    }

    public synchronized void setStock(int stock) {
        this.stock = Math.max(0, stock);
    }

    public String getProductCode() {
        return productCode;
    }

    public void setProductCode(String productCode) {
        if (productCode != null && !productCode.trim().isEmpty()) {
            this.productCode = productCode.trim().toUpperCase();
        }
    }

    public String getOutletCode() {
        return outletCode;
    }

    public void setOutletCode(String outletCode) {
        if (outletCode != null && !outletCode.trim().isEmpty()) {
            this.outletCode = outletCode.trim().toUpperCase();
        }
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        if (unit != null && !unit.trim().isEmpty()) {
            this.unit = unit.trim();
        }
    }

    public String getAttributeNote() {
        return attributeNote;
    }

    public void setAttributeNote(String attributeNote) {
        this.attributeNote = (attributeNote == null) ? "" : attributeNote.trim();
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public List<Integer> getSalesHistory() {
        return Collections.unmodifiableList(salesHistory);
    }

    public void addSalesHistoryEntry(int units) {
        this.salesHistory.add(units);
    }

    @Override
    public String toString() {
        return String.format("[%s] %-20s | Cat: %-12s | Price: ₹%-6.2f | Stock: %-4d | Avg/Day: %.1f",
                id, name, category, price, stock, averageDailySales());
    }
}
