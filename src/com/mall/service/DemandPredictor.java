package com.mall.service;

import com.mall.model.Product;
import com.mall.model.ReorderSuggestion;
import com.mall.model.ShopZone;
import com.mall.model.UrgencyLevel;

import java.util.List;
import java.util.Map;

/**
 * Core forecasting service implementing simple, transparent inventory prediction formulas.
 *
 * =========================================================================
 * PREDICTION FORMULAS (Viva Ready):
 * 1. Average Daily Sales = (Total historical sales / Number of recorded days) * DemandMultiplier
 * 2. Stockout Days       = floor(Current stock / Average daily sales)
 *    (0 if stock == 0; 999 if average daily sales == 0)
 * 3. Reorder Point (ROP) = (Average daily sales * Lead time) + Safety stock
 * 4. Suggested Reorder   = max(0, ceil(Reorder point - Current stock))
 * =========================================================================
 */
public class DemandPredictor {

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
     * Calculates Simple Average Daily Sales:
     * (Total historical sales / Number of recorded days) * demandMultiplier.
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
     * Handles zero stock (returns 0) and zero demand / empty history (returns 999).
     */
    public int estimateDaysUntilStockout(Product product) {
        if (product == null || product.getStock() <= 0) {
            return 0;
        }
        double avgDailySales = calculateAverageDailySales(product);
        if (avgDailySales <= 0.0001) {
            return 999; // Zero demand or empty history
        }
        int days = (int) Math.floor(product.getStock() / avgDailySales);
        return Math.max(0, days);
    }

    /**
     * Determines UrgencyLevel based on stockout days:
     * CRITICAL <= 2 days, WARNING <= 5 days, SAFE > 5 days.
     */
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
     * Evaluates a product and produces a ReorderSuggestion with clear calculation steps.
     */
    public ReorderSuggestion evaluateReorder(Product product) {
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

        int leadTime = product.calculateLeadTimeDays();
        int safetyStock = product.calculateSafetyStock();
        double reorderPoint = (avgDailySales * leadTime) + safetyStock;

        // Simple formula: max(0, ceil(Reorder point - Current stock))
        int suggestedQty = 0;
        String rationale;
        if (avgDailySales <= 0.0001) {
            suggestedQty = 0;
            rationale = "Zero historical demand recorded; no reorder suggested.";
        } else if (product.getStock() < reorderPoint) {
            suggestedQty = Math.max(0, (int) Math.ceil(reorderPoint - product.getStock()));
            rationale = String.format("Stock (%d) is below ROP (%.1f). Order %d units to reach safety buffer.",
                    product.getStock(), reorderPoint, suggestedQty);
        } else {
            suggestedQty = 0;
            rationale = String.format("Stock (%d) meets ROP (%.1f). Healthy buffer.",
                    product.getStock(), reorderPoint);
        }

        String steps = String.format(
                "AvgDailySales = (%d / %d days) * %.2fx = %.2f | Stockout = %s | ROP = (%.2f * %dd) + %d = %.2f | Order = max(0, ceil(%.2f - %d)) = %d",
                totalHistSales, Math.max(1, recordedDays), demandMultiplier, avgDailySales,
                (daysLeft >= 999 ? "No Demand (Safe)" : daysLeft + " days"),
                avgDailySales, leadTime, safetyStock, reorderPoint,
                reorderPoint, product.getStock(), suggestedQty
        );

        return new ReorderSuggestion(
                product,
                product.getStock(),
                avgDailySales,
                daysLeft,
                reorderPoint,
                suggestedQty,
                urgency,
                rationale,
                steps
        );
    }

    // =========================================================================
    // 2D MATRIX ANALYSIS
    // =========================================================================

    public int[][] buildZoneSalesMatrix(Map<String, ShopZone> zonesMap, int numDays) {
        int zoneCount = zonesMap.size();
        int[][] matrix = new int[zoneCount][numDays];

        int zoneIndex = 0;
        for (ShopZone zone : zonesMap.values()) {
            for (Product p : zone.getAllProducts()) {
                List<Integer> history = p.getSalesHistory();
                for (int d = 0; d < numDays && d < history.size(); d++) {
                    matrix[zoneIndex][d] += history.get(d);
                }
            }
            zoneIndex++;
        }
        return matrix;
    }

    public int[] calculateZoneTotals(int[][] matrix) {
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

    public int[] calculateMallDailyTotals(int[][] matrix) {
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
