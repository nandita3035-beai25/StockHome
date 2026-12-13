package com.mall.model;

/**
 * One entry in the transaction ledger: a SALE, a RESTOCK or an UNDO.
 *
 * SALE entries are also pushed onto the LIFO undo stack (ArrayDeque) so the
 * last sale can be reverted. A reverted SALE is marked "undone" so it is not
 * reverted twice, even after the server restarts and reloads from MySQL.
 */
public class SaleTransaction {

    public static final String SALE = "SALE";
    public static final String RESTOCK = "RESTOCK";
    public static final String UNDO = "UNDO";

    private final int transactionId;
    private final String productId;
    private final String productCode;
    private final String outletCode;
    private final String productName;
    private final String actionType;
    private final int quantity;
    private final double totalAmount;
    private final String note;
    private final int dayNo;
    private boolean undone;

    public SaleTransaction(int transactionId, String productId, String productCode, String outletCode,
                           String productName, String actionType, int quantity, double totalAmount,
                           String note, int dayNo, boolean undone) {
        this.transactionId = transactionId;
        this.productId = productId;
        this.productCode = productCode;
        this.outletCode = outletCode;
        this.productName = productName;
        this.actionType = actionType;
        this.quantity = quantity;
        this.totalAmount = totalAmount;
        this.note = (note == null) ? "" : note.trim();
        this.dayNo = dayNo;
        this.undone = undone;
    }

    public int getTransactionId() {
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

    public String getActionType() {
        return actionType;
    }

    public int getQuantity() {
        return quantity;
    }

    public double getTotalAmount() {
        return totalAmount;
    }

    public String getNote() {
        return note;
    }

    public int getDayNo() {
        return dayNo;
    }

    public boolean isUndone() {
        return undone;
    }

    public void markUndone() {
        this.undone = true;
    }

    @Override
    public String toString() {
        return String.format("Tx #%d [%s] %s %d x '%s' (INR %.2f) on Day %d",
                transactionId, outletCode, actionType, quantity, productName, totalAmount, dayNo);
    }
}
