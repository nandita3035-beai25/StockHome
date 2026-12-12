package com.mall.model;

/**
 * Value object representing a Smart Stock Transfer recommendation between
 * two outlets of the same business for the same SKU.
 */
public class TransferRecommendation {

    private final Business business;
    private final Outlet sourceOutlet;
    private final Outlet destOutlet;
    private final Product sourceProduct;
    private final Product destProduct;
    private final int recommendedQuantity;
    private final int sourceExcessUnits;
    private final int destNeededUnits;
    private final int sourceDaysBefore;
    private final int sourceDaysAfter;
    private final int destDaysBefore;
    private final int destDaysAfter;
    private final String reason;

    public TransferRecommendation(Business business, Outlet sourceOutlet, Outlet destOutlet,
                                  Product sourceProduct, Product destProduct,
                                  int recommendedQuantity, int sourceExcessUnits, int destNeededUnits,
                                  int sourceDaysBefore, int sourceDaysAfter,
                                  int destDaysBefore, int destDaysAfter, String reason) {
        this.business = business;
        this.sourceOutlet = sourceOutlet;
        this.destOutlet = destOutlet;
        this.sourceProduct = sourceProduct;
        this.destProduct = destProduct;
        this.recommendedQuantity = recommendedQuantity;
        this.sourceExcessUnits = sourceExcessUnits;
        this.destNeededUnits = destNeededUnits;
        this.sourceDaysBefore = sourceDaysBefore;
        this.sourceDaysAfter = sourceDaysAfter;
        this.destDaysBefore = destDaysBefore;
        this.destDaysAfter = destDaysAfter;
        this.reason = reason;
    }

    public Business getBusiness() {
        return business;
    }

    public Outlet getSourceOutlet() {
        return sourceOutlet;
    }

    public Outlet getDestOutlet() {
        return destOutlet;
    }

    public Product getSourceProduct() {
        return sourceProduct;
    }

    public Product getDestProduct() {
        return destProduct;
    }

    public int getRecommendedQuantity() {
        return recommendedQuantity;
    }

    public int getSourceExcessUnits() {
        return sourceExcessUnits;
    }

    public int getDestNeededUnits() {
        return destNeededUnits;
    }

    public int getSourceDaysBefore() {
        return sourceDaysBefore;
    }

    public int getSourceDaysAfter() {
        return sourceDaysAfter;
    }

    public int getDestDaysBefore() {
        return destDaysBefore;
    }

    public int getDestDaysAfter() {
        return destDaysAfter;
    }

    public String getReason() {
        return reason;
    }
}
