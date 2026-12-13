package com.mall.model;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Model class recording an individual sale transaction event at an outlet.
 * Stored in a LIFO Deque (ArrayDeque) to support Undo Last Sale.
 */
public class SaleTransaction {
    private static long transactionSequence = 1000L;

    private final long transactionId;
    private final String productId;
    private final String productCode;
    private final String outletCode;
    private final String productName;
    private final int quantity;
    private final double unitPrice;
    private final double totalAmount;
    private final long timestamp;

    public SaleTransaction(String productId, String productName, int quantity, double unitPrice) {
        this(productId, productId, "DEFAULT", productName, quantity, unitPrice);
    }

    public SaleTransaction(String productId, String productCode, String outletCode,
                           String productName, int quantity, double unitPrice) {
        this.transactionId = ++transactionSequence;
        this.productId = productId;
        this.productCode = (productCode == null || productCode.trim().isEmpty()) ? productId : productCode;
        this.outletCode = (outletCode == null || outletCode.trim().isEmpty()) ? "DEFAULT" : outletCode;
        this.productName = productName;
        this.quantity = quantity;
        this.unitPrice = unitPrice;
        this.totalAmount = quantity * unitPrice;
        this.timestamp = System.currentTimeMillis();
    }

    public long getTransactionId() {
        return transactionId;
    }

    public String getProductId() {
        return productId;
    }

    public String getProductCode() {
        return productCode;
    }

    public String getOutletCode() {
        return outletCode;
    }

    public String getProductName() {
        return productName;
    }

    public int getQuantity() {
        return quantity;
    }

    public double getUnitPrice() {
        return unitPrice;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getFormattedTimestamp() {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        return sdf.format(new Date(timestamp));
    }

    @Override
    public String toString() {
        return String.format("Tx #%d [%s]: Sold %d x '%s' (INR %.2f ea) = INR %.2f at %s",
                transactionId, outletCode, quantity, productName, unitPrice, totalAmount, getFormattedTimestamp());
    }
}
