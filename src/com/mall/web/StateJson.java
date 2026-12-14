package com.mall.web;

import com.mall.model.Business;
import com.mall.model.Outlet;
import com.mall.model.Product;
import com.mall.model.ReorderSuggestion;
import com.mall.model.SaleTransaction;
import com.mall.model.StockTransfer;
import com.mall.model.TransferRecommendation;
import com.mall.model.UrgencyLevel;
import com.mall.service.DataStore;
import com.mall.service.DemandPredictor;
import com.mall.service.InventoryManager;
import com.mall.service.InventoryRepository;

import java.util.List;
import java.util.PriorityQueue;

/**
 * Converts one dataset (an InventoryManager) into the JSON the website reads.
 *
 * Every number the website shows is worked out here in Java: forecasts, urgency, reorder
 * levels, restock quantities, transfer suggestions, totals for the KPI cards and charts,
 * and the reports. The browser only draws them.
 *
 * "Scope" is the business/outlet picked in the website's top bar ("ALL" = everything);
 * the summary section is calculated for that scope only.
 */
public class StateJson {

    public static String build(DataStore store, InventoryManager m, String scopeBusiness, String scopeOutlet) {
        String biz = isBlank(scopeBusiness) ? "ALL" : scopeBusiness;
        String outlet = isBlank(scopeOutlet) ? "ALL" : scopeOutlet;

        StringBuilder sb = new StringBuilder();
        sb.append('{');
        sb.append("\"dataset\":").append(Json.str(m.getDataset())).append(',');
        sb.append("\"currentDay\":").append(m.getCurrentDay()).append(',');
        sb.append("\"demandMultiplier\":").append(Json.num(m.getDemandPredictor().getDemandMultiplier())).append(',');
        sb.append("\"undoCount\":").append(m.getUndoStack().size()).append(',');
        sb.append("\"datasetSizes\":").append(datasetSizes(store)).append(',');
        sb.append("\"businesses\":").append(businesses(m)).append(',');
        sb.append("\"outlets\":").append(outlets(m)).append(',');
        sb.append("\"products\":").append(products(m)).append(',');
        sb.append("\"transactions\":").append(transactions(m.getLedger())).append(',');
        sb.append("\"transfers\":").append(transfers(m.getTransferHistory())).append(',');
        sb.append("\"summary\":").append(summary(m, biz, outlet));
        sb.append('}');
        return sb.toString();
    }

    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }

    /** Size of each dataset, for the landing page and the dataset switch buttons. */
    private static String datasetSizes(DataStore store) {
        StringBuilder sb = new StringBuilder("{");
        String[] names = {DataStore.DEMO, DataStore.CUSTOM};
        for (int i = 0; i < names.length; i++) {
            InventoryManager m = store.peek(names[i]);
            if (i > 0) sb.append(',');
            sb.append(Json.str(names[i])).append(":{")
              .append("\"businesses\":").append(m.getBusinesses().size()).append(',')
              .append("\"outlets\":").append(m.getOutlets().size()).append(',')
              .append("\"products\":").append(m.getTotalProductCount())
              .append('}');
        }
        return sb.append('}').toString();
    }

    private static String businesses(InventoryManager m) {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Business b : m.getBusinesses().values()) {
            if (!first) sb.append(',');
            first = false;
            sb.append('{')
              .append("\"businessId\":").append(Json.str(b.getBusinessId())).append(',')
              .append("\"name\":").append(Json.str(b.getName())).append(',')
              .append("\"businessType\":").append(Json.str(b.getBusinessType())).append(',')
              .append("\"ownerName\":").append(Json.str(b.getOwnerName())).append(',')
              .append("\"outletCount\":").append(b.getOutletCount()).append(',')
              .append("\"productCount\":").append(b.getTotalProductCount()).append(',')
              .append("\"totalUnits\":").append(b.getTotalStockUnits()).append(',')
              .append("\"health\":").append(Json.str(m.getBusinessHealth(b).getLabel()))
              .append('}');
        }
        return sb.append(']').toString();
    }

    private static String outlets(InventoryManager m) {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Business b : m.getBusinesses().values()) {
            for (Outlet o : b.getOutlets()) {
                if (!first) sb.append(',');
                first = false;
                sb.append('{')
                  .append("\"outletCode\":").append(Json.str(o.getOutletCode())).append(',')
                  .append("\"businessId\":").append(Json.str(o.getBusinessId())).append(',')
                  .append("\"name\":").append(Json.str(o.getName())).append(',')
                  .append("\"location\":").append(Json.str(o.getLocation())).append(',')
                  .append("\"productCount\":").append(o.getProductCount()).append(',')
                  .append("\"stock\":").append(o.getTotalStockCount()).append(',')
                  .append("\"todaysSales\":").append(o.getTodaysSales()).append(',')
                  .append("\"sold14\":").append(o.getHistorySales()).append(',')
                  .append("\"revenue14\":").append(Json.num(o.getHistoryRevenue())).append(',')
                  .append("\"health\":").append(Json.str(m.getOutletStockHealth(o).getLabel()))
                  .append('}');
            }
        }
        return sb.append(']').toString();
    }

    private static String products(InventoryManager m) {
        StringBuilder sb = new StringBuilder("[");
        boolean first = true;
        for (Business b : m.getBusinesses().values()) {
            for (Outlet o : b.getOutlets()) {
                for (Product p : o.getAllProducts()) {
                    if (!first) sb.append(',');
                    first = false;
                    sb.append(product(m, p));
                }
            }
        }
        return sb.append(']').toString();
    }

    /** One product plus its full forecast. */
    public static String product(InventoryManager m, Product p) {
        ReorderSuggestion r = m.evaluate(p);
        double targetStock = r.getReorderLevel() + r.getAvgDailySales() * DemandPredictor.COVER_DAYS;
        double[] projection = m.getDemandPredictor().projectStock(p);
        int firstZeroDay = -1;
        for (int day = 1; day < projection.length; day++) {
            if (projection[day] <= 0.01) {
                firstZeroDay = day;
                break;
            }
        }
        StringBuilder proj = new StringBuilder("[");
        for (int i = 0; i < projection.length; i++) {
            if (i > 0) proj.append(',');
            proj.append(Json.num(projection[i]));
        }
        proj.append(']');

        StringBuilder sb = new StringBuilder();
        sb.append('{')
          .append("\"id\":").append(Json.str(p.getId())).append(',')
          .append("\"sku\":").append(Json.str(p.getProductCode())).append(',')
          .append("\"outletCode\":").append(Json.str(p.getOutletCode())).append(',')
          .append("\"name\":").append(Json.str(p.getName())).append(',')
          .append("\"productType\":").append(Json.str(InventoryRepository.productType(p))).append(',')
          .append("\"category\":").append(Json.str(p.getCategory())).append(',')
          .append("\"unit\":").append(Json.str(p.getUnit())).append(',')
          .append("\"attributeNote\":").append(Json.str(p.getAttributeNote())).append(',')
          .append("\"price\":").append(Json.num(p.getPrice())).append(',')
          .append("\"stock\":").append(p.getStock()).append(',')
          .append("\"stockValue\":").append(Json.num(p.getStockValue())).append(',')
          .append("\"todaysSales\":").append(p.getTodaysSales()).append(',')
          .append("\"sold14\":").append(p.getHistoryTotal()).append(',')
          .append("\"revenue14\":").append(Json.num(p.getHistoryRevenue())).append(',')
          .append("\"extraParam\":").append(InventoryRepository.extraParam(p)).append(',')
          .append("\"history\":").append(Json.intArray(p.getSalesHistory())).append(',')
          .append("\"forecast\":{")
          .append("\"baseAds\":").append(Json.num(p.calculateBaselineDailySales())).append(',')
          .append("\"ads\":").append(Json.num(r.getAvgDailySales())).append(',')
          .append("\"recordedDays\":").append(p.getSalesHistory().size()).append(',')
          .append("\"totalHist\":").append(p.getHistoryTotal()).append(',')
          .append("\"daysLeft\":").append(r.getDaysUntilStockout()).append(',')
          .append("\"urgency\":").append(Json.str(r.getUrgency().getLabel())).append(',')
          .append("\"leadTime\":").append(p.calculateDeliveryTimeDays()).append(',')
          .append("\"safetyStock\":").append(p.calculateSafetyStock()).append(',')
          .append("\"rop\":").append(Json.num(r.getReorderLevel())).append(',')
          .append("\"targetStock\":").append(Json.num(targetStock)).append(',')
          .append("\"suggestedQty\":").append(r.getSuggestedQuantity()).append(',')
          .append("\"rationale\":").append(Json.str(r.getReason())).append(',')
          .append("\"projection\":").append(proj).append(',')
          .append("\"firstZeroDay\":").append(firstZeroDay)
          .append('}')
          .append('}');
        return sb.toString();
    }

    private static String transactions(List<SaleTransaction> ledger) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < ledger.size(); i++) {
            SaleTransaction t = ledger.get(i);
            if (i > 0) sb.append(',');
            sb.append('{')
              .append("\"id\":").append(t.getTransactionId()).append(',')
              .append("\"productId\":").append(Json.str(t.getProductId())).append(',')
              .append("\"outletCode\":").append(Json.str(t.getOutletCode())).append(',')
              .append("\"sku\":").append(Json.str(t.getProductCode())).append(',')
              .append("\"name\":").append(Json.str(t.getProductName())).append(',')
              .append("\"actionType\":").append(Json.str(t.getActionType())).append(',')
              .append("\"quantity\":").append(t.getQuantity()).append(',')
              .append("\"amount\":").append(Json.num(t.getTotalAmount())).append(',')
              .append("\"note\":").append(Json.str(t.getNote())).append(',')
              .append("\"undone\":").append(t.isUndone()).append(',')
              .append("\"timestamp\":").append(Json.str("Day " + t.getDayNo()))
              .append('}');
        }
        return sb.append(']').toString();
    }

    private static String transfers(List<StockTransfer> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            StockTransfer t = list.get(i);
            if (i > 0) sb.append(',');
            sb.append('{')
              .append("\"id\":").append(t.getTransferId()).append(',')
              .append("\"businessId\":").append(Json.str(t.getBusinessId())).append(',')
              .append("\"sourceOutletCode\":").append(Json.str(t.getSourceOutletCode())).append(',')
              .append("\"destOutletCode\":").append(Json.str(t.getDestOutletCode())).append(',')
              .append("\"sku\":").append(Json.str(t.getProductCode())).append(',')
              .append("\"productName\":").append(Json.str(t.getProductName())).append(',')
              .append("\"unit\":").append(Json.str(t.getUnit())).append(',')
              .append("\"quantity\":").append(t.getQuantity()).append(',')
              .append("\"srcBefore\":").append(t.getSourceStockBefore()).append(',')
              .append("\"srcAfter\":").append(t.getSourceStockAfter()).append(',')
              .append("\"dstBefore\":").append(t.getDestStockBefore()).append(',')
              .append("\"dstAfter\":").append(t.getDestStockAfter()).append(',')
              .append("\"note\":").append(Json.str(t.getNote())).append(',')
              .append("\"timestamp\":").append(Json.str("Day " + t.getDayNo()))
              .append('}');
        }
        return sb.append(']').toString();
    }

    // =========================================================================
    // SCOPED SUMMARY (KPI cards, charts, reports, queues)
    // =========================================================================

    private static String summary(InventoryManager m, String biz, String outlet) {
        List<Product> scoped = m.getScopedProducts(biz, outlet);

        // KPI totals
        int totalUnits = 0;
        int units14 = 0;
        int todays = 0;
        double inventoryValue = 0;
        for (Product p : scoped) {
            totalUnits += p.getStock();
            units14 += p.getHistoryTotal();
            todays += p.getTodaysSales();
            inventoryValue += p.getStockValue();
        }

        // Urgency queue in PriorityQueue order (most urgent first)
        PriorityQueue<ReorderSuggestion> pq = m.generateUrgencyQueue(biz, outlet);
        StringBuilder queue = new StringBuilder("[");
        int critical = 0;
        int warning = 0;
        int restockTotal = 0;
        boolean first = true;
        while (!pq.isEmpty()) {
            ReorderSuggestion s = pq.poll();
            if (s.getUrgency() == UrgencyLevel.CRITICAL) critical++;
            if (s.getUrgency() == UrgencyLevel.WARNING) warning++;
            restockTotal += s.getSuggestedQuantity();
            if (!first) queue.append(',');
            first = false;
            queue.append(Json.str(s.getProduct().getId()));
        }
        queue.append(']');

        List<Outlet> scopedOutlets = m.getOutletsForBusiness(biz);
        List<TransferRecommendation> recs = m.generateTransferRecommendations(biz, outlet);

        StringBuilder sb = new StringBuilder("{");
        sb.append("\"businessId\":").append(Json.str(biz)).append(',');
        sb.append("\"outletCode\":").append(Json.str(outlet)).append(',');
        sb.append("\"kpi\":{")
          .append("\"productCount\":").append(scoped.size()).append(',')
          .append("\"outletCount\":").append(scopedOutlets.size()).append(',')
          .append("\"totalUnits\":").append(totalUnits).append(',')
          .append("\"inventoryValue\":").append(Json.num(inventoryValue)).append(',')
          .append("\"units14\":").append(units14).append(',')
          .append("\"todaysSales\":").append(todays).append(',')
          .append("\"criticalCount\":").append(critical).append(',')
          .append("\"warningCount\":").append(warning).append(',')
          .append("\"restockTotal\":").append(restockTotal)
          .append("},");
        sb.append("\"urgencyQueue\":").append(queue).append(',');
        sb.append("\"dailyTotals\":").append(intArray(m.getDailySalesTotals(biz, outlet))).append(',');
        sb.append("\"outletCodes\":").append(outletCodes(scopedOutlets)).append(',');
        sb.append("\"topSellers\":").append(productIds(m.getTopSellingProducts(8, biz, outlet))).append(',');
        sb.append("\"slowMovers\":").append(productIds(m.getDeadStockReport(biz, outlet))).append(',');
        sb.append("\"categories\":").append(strings(m.getCategories(biz, outlet))).append(',');
        sb.append("\"transferRecommendations\":").append(transferRecommendations(recs)).append(',');
        sb.append("\"transferPairs\":").append(transferPairs(m.getTransferPairs()));
        sb.append('}');
        return sb.toString();
    }

    private static String transferRecommendations(List<TransferRecommendation> recs) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < recs.size(); i++) {
            TransferRecommendation r = recs.get(i);
            int srcStock = r.getSourceProduct().getStock();
            int dstStock = r.getDestProduct().getStock();
            if (i > 0) sb.append(',');
            sb.append('{')
              .append("\"businessId\":").append(Json.str(r.getBusiness().getBusinessId())).append(',')
              .append("\"sourceOutletCode\":").append(Json.str(r.getSourceOutlet().getOutletCode())).append(',')
              .append("\"destOutletCode\":").append(Json.str(r.getDestOutlet().getOutletCode())).append(',')
              .append("\"sourceProductId\":").append(Json.str(r.getSourceProduct().getId())).append(',')
              .append("\"destProductId\":").append(Json.str(r.getDestProduct().getId())).append(',')
              .append("\"recommendedQty\":").append(r.getRecommendedQuantity()).append(',')
              .append("\"srcExcess\":").append(r.getSourceExcessUnits()).append(',')
              .append("\"srcSafeFloor\":").append(srcStock - r.getSourceExcessUnits()).append(',')
              .append("\"destNeeded\":").append(r.getDestNeededUnits()).append(',')
              .append("\"srcStockBefore\":").append(srcStock).append(',')
              .append("\"srcStockAfter\":").append(srcStock - r.getRecommendedQuantity()).append(',')
              .append("\"destStockBefore\":").append(dstStock).append(',')
              .append("\"destStockAfter\":").append(dstStock + r.getRecommendedQuantity()).append(',')
              .append("\"totalStock\":").append(srcStock + dstStock).append(',')
              .append("\"srcDaysBefore\":").append(r.getSourceDaysBefore()).append(',')
              .append("\"srcDaysAfter\":").append(r.getSourceDaysAfter()).append(',')
              .append("\"destDaysBefore\":").append(r.getDestDaysBefore()).append(',')
              .append("\"destDaysAfter\":").append(r.getDestDaysAfter()).append(',')
              .append("\"reason\":").append(Json.str(r.getReason()))
              .append('}');
        }
        return sb.append(']').toString();
    }

    private static String transferPairs(List<Product[]> pairs) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < pairs.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append("{\"sourceProductId\":").append(Json.str(pairs.get(i)[0].getId()))
              .append(",\"destProductId\":").append(Json.str(pairs.get(i)[1].getId())).append('}');
        }
        return sb.append(']').toString();
    }

    private static String productIds(List<Product> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(Json.str(list.get(i).getId()));
        }
        return sb.append(']').toString();
    }

    private static String outletCodes(List<Outlet> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(Json.str(list.get(i).getOutletCode()));
        }
        return sb.append(']').toString();
    }

    private static String strings(List<String> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(Json.str(list.get(i)));
        }
        return sb.append(']').toString();
    }

    private static String intArray(int[] values) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(values[i]);
        }
        return sb.append(']').toString();
    }
}
