package com.mall.service;

import com.mall.model.Outlet;
import com.mall.model.Product;
import com.mall.model.ReorderSuggestion;
import com.mall.model.UrgencyLevel;

import java.util.List;
import java.util.Map;

/**
 * Core forecasting service implementing simple, transparent inventory prediction formulas.
 *
 * PREDICTION FORMULAS (Viva Ready):
 * 1. Average Daily Sales = (Total historical sales / Number of recorded days) * DemandMultiplier
 * 2. Stockout Days       = floor(Current stock / Average daily sales)
 *    (0 if stock == 0; 999 if average daily sales == 0)
 * 3. Reorder Level       = (Average daily sales * Delivery time) + Safety stock
 * 4. Target Stock        = Reorder level + (Average daily sales * 7 days of extra cover)
 * 5. Suggested Restock   = max(0, ceil(Target stock - Current stock))
 *    given when stock is below the Reorder Level OR only 5 days or fewer are left (WARNING/CRITICAL)
 */
public class DemandPredictor {

    /** Extra days of sales each restock covers beyond the Reorder Level, so a restocked item returns to SAFE. */
    public static final int COVER_DAYS = 7;

    private double demandMultiplier;

    public DemandPredictor() {
        this.demandMultiplier = 1.0;
        Product.setGlobalDemandMultiplier(1.0);
    }

    public DemandPredictor(double demandMultiplier) {
        this.demandMultiplier = demandMultiplier > 0.0 ? demandMultiplier : 1.0;
        Product.setGlobalDemandMultiplier(this.demandMultiplier);
    }

    public double getDemandMultiplier() {
        return demandMultiplier;
    }

    public void setDemandMultiplier(double demandMultiplier) {
        if (demandMultiplier > 0.0) {
            this.demandMultiplier = demandMultiplier;
            Product.setGlobalDemandMultiplier(demandMultiplier);
        }
    }

    /**
     * Simple Average Daily Sales = (Total historical sales / Recorded days) * DemandMultiplier.
     * Empty sales history safely returns 0.0 (never divided by zero).
     */
    public double calculateAverageDailySales(Product product) {
        if (product == null) {
            return 0.0;
        }
        List<Integer> history = product.getSalesHistory();
        if (history == null || history.isEmpty()) {
            return 0.0;
        }

        int totalHistoricalSales = 0;
        for (int i = 0; i < history.size(); i++) {
            totalHistoricalSales += history.get(i);
        }

        double baseAverage = (double) totalHistoricalSales / history.size();
        return baseAverage * this.demandMultiplier;
    }

    /**
     * Estimates days until stock runs out: floor(Current stock / Average daily sales).
     * Zero stock always returns 0; zero demand or missing history returns 999.
     */
    public int estimateDaysUntilStockout(Product product) {
        if (product == null || product.getStock() <= 0) {
            return 0;
        }
        double avgDailySales = calculateAverageDailySales(product);
        if (avgDailySales <= 0.0001) {
            return 999;
        }
        int days = (int) Math.floor(product.getStock() / avgDailySales);
        return Math.max(0, days);
    }

    /**
     * Calculates Reorder Level = (Average daily sales * Delivery time) + Safety stock.
     */
    public double calculateReorderLevel(Product product) {
        if (product == null) {
            return 0.0;
        }
        double avgDailySales = calculateAverageDailySales(product);
        int deliveryDays = product.calculateDeliveryTimeDays();
        int safetyStock = product.calculateSafetyStock();
        return (avgDailySales * deliveryDays) + safetyStock;
    }

    /**
     * Projected stock for today and each of the next 14 days if sales continue at the
     * average daily rate: stock - (average daily sales x day), never below 0.
     */
    public double[] projectStock(Product product) {
        double avg = calculateAverageDailySales(product);
        double[] projection = new double[15];
        for (int day = 0; day <= 14; day++) {
            projection[day] = Math.max(0.0, product.getStock() - avg * day);
        }
        return projection;
    }

    public UrgencyLevel determineUrgency(int daysUntilStockout) {
        if (daysUntilStockout <= 2) {
            return UrgencyLevel.CRITICAL;
        } else if (daysUntilStockout <= 5) {
            return UrgencyLevel.WARNING;
        } else {
            return UrgencyLevel.SAFE;
        }
    }

    /**
     * Method Overloading: evaluates reorder without explicit business/outlet labels.
     */
    public ReorderSuggestion evaluateReorder(Product product) {
        return evaluateReorder(product, "", product != null ? product.getOutletCode() : "", "");
    }

    /**
     * Evaluates a product at a specific business & outlet with full calculation steps.
     */
    public ReorderSuggestion evaluateReorder(Product product, String businessName, String outletCode, String outletName) {
        if (product == null) {
            return null;
        }

        List<Integer> history = product.getSalesHistory();
        int recordedDays = (history != null) ? history.size() : 0;
        int totalHistSales = 0;
        if (history != null) {
            for (int i = 0; i < history.size(); i++) {
                totalHistSales += history.get(i);
            }
        }

        double avgDailySales = calculateAverageDailySales(product);
        int daysLeft = estimateDaysUntilStockout(product);
        UrgencyLevel urgency = determineUrgency(daysLeft);

        int deliveryDays = product.calculateDeliveryTimeDays();
        int safetyStock = product.calculateSafetyStock();
        double reorderLevel = (avgDailySales * deliveryDays) + safetyStock;

        double targetStock = reorderLevel + (avgDailySales * COVER_DAYS);
        boolean belowReorderLevel = product.getStock() < reorderLevel;
        boolean runningLow = daysLeft <= 5; // WARNING or CRITICAL

        int suggestedQty = 0;
        String reason;
        if (recordedDays == 0) {
            reason = "No sales history recorded yet; awaiting daily records.";
        } else if (avgDailySales <= 0.0001) {
            reason = product.getStock() <= 0
                    ? "Out of stock, but no sales recorded; restock only if you expect demand."
                    : "Zero historical sales recorded; no restock suggested.";
        } else if (belowReorderLevel || runningLow) {
            suggestedQty = Math.max(0, (int) Math.ceil(targetStock - product.getStock()));
            String trigger = belowReorderLevel
                    ? String.format("Stock (%d) is below Reorder Level (%.1f)", product.getStock(), reorderLevel)
                    : String.format("Only %d day(s) of stock left", daysLeft);
            reason = String.format("%s. Restock %d %s to reach %.1f (Reorder Level + %d days of sales).",
                    trigger, suggestedQty, product.getUnit(), targetStock, COVER_DAYS);
        } else {
            reason = String.format("Stock (%d) meets Reorder Level (%.1f) with %d days left. Healthy buffer.",
                    product.getStock(), reorderLevel, daysLeft);
        }

        String steps;
        if (recordedDays == 0) {
            steps = String.format("History = 0 days (empty) | Avg Daily Sales = 0.00 | Stock = %d | Restock = 0",
                    product.getStock());
        } else {
            steps = String.format(
                    "Avg Daily Sales = (%d / %d days) * %.2fx = %.2f | Days Left = %s | Reorder Level = (%.2f * %dd) + %d = %.2f | Target Stock = %.2f + (%.2f * %dd) = %.2f | Restock = max(0, ceil(%.2f - %d)) = %d",
                    totalHistSales, recordedDays, demandMultiplier, avgDailySales,
                    (daysLeft >= 999 ? "No Sales (999)" : daysLeft + "d"),
                    avgDailySales, deliveryDays, safetyStock, reorderLevel,
                    reorderLevel, avgDailySales, COVER_DAYS, targetStock,
                    targetStock, product.getStock(), suggestedQty
            );
        }

        return new ReorderSuggestion(
                product,
                businessName,
                outletCode,
                outletName,
                product.getStock(),
                avgDailySales,
                daysLeft,
                reorderLevel,
                suggestedQty,
                urgency,
                reason,
                steps
        );
    }

    // =========================================================================
    // 2D MATRIX ANALYSIS ACROSS OUTLETS
    // =========================================================================

    public int[][] buildOutletSalesMatrix(Map<String, Outlet> outletsMap, int numDays) {
        int outletCount = outletsMap.size();
        int[][] matrix = new int[outletCount][numDays];

        int row = 0;
        for (Outlet outlet : outletsMap.values()) {
            for (Product p : outlet.getAllProducts()) {
                List<Integer> history = p.getSalesHistory();
                for (int d = 0; d < numDays && d < history.size(); d++) {
                    matrix[row][d] += history.get(d);
                }
            }
            row++;
        }
        return matrix;
    }

    public int[] calculateOutletTotals(int[][] matrix) {
        int[] totals = new int[matrix.length];
        for (int r = 0; r < matrix.length; r++) {
            int sum = 0;
            for (int c = 0; c < matrix[r].length; c++) {
                sum += matrix[r][c];
            }
            totals[r] = sum;
        }
        return totals;
    }

    public int[] calculateNetworkDailyTotals(int[][] matrix) {
        if (matrix.length == 0) return new int[0];
        int cols = matrix[0].length;
        int[] dailyTotals = new int[cols];
        for (int c = 0; c < cols; c++) {
            int daySum = 0;
            for (int r = 0; r < matrix.length; r++) {
                daySum += matrix[r][c];
            }
            dailyTotals[c] = daySum;
        }
        return dailyTotals;
    }
}
