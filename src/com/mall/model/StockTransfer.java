package com.mall.model;

import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Records an executed stock transfer between two compatible outlets of the same business.
 * Kept strictly separate from customer sales transactions.
 */
public class StockTransfer {

    private static long transferSequence = 5000L;

    private final long transferId;
    private final String businessId;
    private final String sourceOutletCode;
    private final String destOutletCode;
    private final String productCode;
    private final String productName;
    private final String unit;
    private final int quantity;
    private final int sourceStockBefore;
    private final int sourceStockAfter;
    private final int destStockBefore;
    private final int destStockAfter;
    private final String note;
    private final long timestamp;

    public StockTransfer(String businessId, String sourceOutletCode, String destOutletCode,
                         String productCode, String productName, String unit, int quantity,
                         int sourceStockBefore, int sourceStockAfter,
                         int destStockBefore, int destStockAfter, String note) {
        this.transferId = ++transferSequence;
        this.businessId = businessId;
        this.sourceOutletCode = sourceOutletCode;
        this.destOutletCode = destOutletCode;
        this.productCode = productCode;
        this.productName = productName;
        this.unit = unit;
        this.quantity = quantity;
        this.sourceStockBefore = sourceStockBefore;
        this.sourceStockAfter = sourceStockAfter;
        this.destStockBefore = destStockBefore;
        this.destStockAfter = destStockAfter;
        this.note = (note == null || note.trim().isEmpty()) ? "Rebalance excess inventory" : note.trim();
        this.timestamp = System.currentTimeMillis();
    }

    public long getTransferId() {
        return transferId;
    }

    public String getBusinessId() {
        return businessId;
    }

    public String getSourceOutletCode() {
        return sourceOutletCode;
    }

    public String getDestOutletCode() {
        return destOutletCode;
    }

    public String getProductCode() {
        return productCode;
    }

    public String getProductName() {
        return productName;
    }

    public String getUnit() {
        return unit;
    }

    public int getQuantity() {
        return quantity;
    }

    public int getSourceStockBefore() {
        return sourceStockBefore;
    }

    public int getSourceStockAfter() {
        return sourceStockAfter;
    }

    public int getDestStockBefore() {
        return destStockBefore;
    }

    public int getDestStockAfter() {
        return destStockAfter;
    }

    public String getNote() {
        return note;
    }

    public long getTimestamp() {
        return timestamp;
    }

    public String getFormattedTimestamp() {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(timestamp));
    }

    @Override
    public String toString() {
        return String.format("Transfer #%d: %d %s of [%s] %s (%s -> %s) | Src: %d->%d, Dst: %d->%d",
                transferId, quantity, unit, productCode, productName, sourceOutletCode, destOutletCode,
                sourceStockBefore, sourceStockAfter, destStockBefore, destStockAfter);
    }
}
