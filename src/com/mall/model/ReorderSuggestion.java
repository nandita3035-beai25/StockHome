package com.mall.model;

/**
 * Comparable value object storing a product's reorder evaluation for an outlet.
 * Stored inside PriorityQueue<ReorderSuggestion> so CRITICAL / fewest days remaining poll first.
 */
public class ReorderSuggestion implements Comparable<ReorderSuggestion> {

    private final Product product;
    private final String businessName;
    private final String outletCode;
    private final String outletName;
    private final int currentStock;
    private final double avgDailySales;
    private final int daysUntilStockout;
    private final double reorderPoint;
    private final int suggestedQuantity;
    private final UrgencyLevel urgency;
    private final String rationale;
    private final String calculationSteps;

    public ReorderSuggestion(Product product, int currentStock, double avgDailySales,
                             int daysUntilStockout, int suggestedQuantity,
                             UrgencyLevel urgency, String rationale) {
        this(product, "", product.getOutletCode(), "", currentStock, avgDailySales,
                daysUntilStockout, currentStock + suggestedQuantity, suggestedQuantity, urgency, rationale, "");
    }

    public ReorderSuggestion(Product product, int currentStock, double avgDailySales,
                             int daysUntilStockout, double reorderPoint, int suggestedQuantity,
                             UrgencyLevel urgency, String rationale, String calculationSteps) {
        this(product, "", product.getOutletCode(), "", currentStock, avgDailySales,
                daysUntilStockout, reorderPoint, suggestedQuantity, urgency, rationale, calculationSteps);
    }

    public ReorderSuggestion(Product product, String businessName, String outletCode, String outletName,
                             int currentStock, double avgDailySales,
                             int daysUntilStockout, double reorderPoint, int suggestedQuantity,
                             UrgencyLevel urgency, String rationale, String calculationSteps) {
        this.product = product;
        this.businessName = businessName == null ? "" : businessName;
        this.outletCode = outletCode == null ? "" : outletCode;
        this.outletName = outletName == null ? "" : outletName;
        this.currentStock = currentStock;
        this.avgDailySales = avgDailySales;
        this.daysUntilStockout = daysUntilStockout;
        this.reorderPoint = reorderPoint;
        this.suggestedQuantity = suggestedQuantity;
        this.urgency = urgency;
        this.rationale = rationale;
        this.calculationSteps = calculationSteps;
    }

    @Override
    public int compareTo(ReorderSuggestion other) {
        if (this.urgency.getPriorityWeight() != other.urgency.getPriorityWeight()) {
            return Integer.compare(this.urgency.getPriorityWeight(), other.urgency.getPriorityWeight());
        }
        if (this.daysUntilStockout != other.daysUntilStockout) {
            return Integer.compare(this.daysUntilStockout, other.daysUntilStockout);
        }
        return Integer.compare(other.suggestedQuantity, this.suggestedQuantity);
    }

    public Product getProduct() {
        return product;
    }

    public String getBusinessName() {
        return businessName;
    }

    public String getOutletCode() {
        return outletCode;
    }

    public String getOutletName() {
        return outletName;
    }

    public int getCurrentStock() {
        return currentStock;
    }

    public double getAvgDailySales() {
        return avgDailySales;
    }

    public int getDaysUntilStockout() {
        return daysUntilStockout;
    }

    public double getReorderPoint() {
        return reorderPoint;
    }

    public int getSuggestedQuantity() {
        return suggestedQuantity;
    }

    public UrgencyLevel getUrgency() {
        return urgency;
    }

    public String getRationale() {
        return rationale;
    }

    public String getCalculationSteps() {
        return calculationSteps;
    }

    @Override
    public String toString() {
        String daysStr = (daysUntilStockout == 999) ? "Dead Stock/No Demand" : (daysUntilStockout + " days left");
        String outletTag = outletCode.isEmpty() ? "" : ("@" + outletCode + " ");
        return String.format("[%s] %s[%s - %s] Stock: %d | ADS: %.2f/day | %s | ROP: %.1f | Order: +%d",
                urgency.getLabel(), outletTag, product.getSku(), product.getName(),
                currentStock, avgDailySales, daysStr, reorderPoint, suggestedQuantity);
    }
}
