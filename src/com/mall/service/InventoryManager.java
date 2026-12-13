package com.mall.service;

import com.mall.exceptions.InvalidQuantityException;
import com.mall.exceptions.OutOfStockException;
import com.mall.exceptions.ProductNotFoundException;
import com.mall.model.Business;
import com.mall.model.Outlet;
import com.mall.model.Product;
import com.mall.model.ReorderSuggestion;
import com.mall.model.SaleTransaction;
import com.mall.model.StockTransfer;
import com.mall.model.TransferRecommendation;
import com.mall.model.UrgencyLevel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * In-memory inventory engine for ONE dataset ("demo" or "custom").
 *
 * Holds the Business -> Outlet -> Product hierarchy and performs every business rule:
 * sales, undo, restock, next day, smart stock transfers, forecasts and reports.
 * It does not talk to the database itself: after each change the web layer asks
 * InventoryRepository to save the dataset (separation of logic and persistence).
 */
public class InventoryManager {

    public static final int UNDO_LIMIT = 20;
    public static final int LEDGER_LIMIT = 200;
    public static final int TRANSFER_LIMIT = 100;

    private final String dataset;
    private int currentDay;
    private int txCounter;

    private final Map<String, Business> businesses;      // LinkedHashMap keeps creation order
    private final Map<String, Outlet> outlets;           // LinkedHashMap keeps creation order
    private final Map<String, Product> productLookup;    // HashMap: O(1) lookup by product ID
    private final LinkedList<String> activityLog;        // newest first, last 20 events
    private final Deque<SaleTransaction> undoStack;      // LIFO stack of SALE entries
    private final List<SaleTransaction> ledger;          // newest first
    private final List<StockTransfer> transferHistory;   // newest first
    private final Set<String> uniqueCategories;

    private final DemandPredictor demandPredictor;

    public InventoryManager() {
        this("demo");
    }

    public InventoryManager(String dataset) {
        this.dataset = dataset;
        this.currentDay = 1;
        this.txCounter = 1001;
        this.businesses = new LinkedHashMap<String, Business>();
        this.outlets = new LinkedHashMap<String, Outlet>();
        this.productLookup = new HashMap<String, Product>();
        this.activityLog = new LinkedList<String>();
        this.undoStack = new ArrayDeque<SaleTransaction>();
        this.ledger = new ArrayList<SaleTransaction>();
        this.transferHistory = new ArrayList<StockTransfer>();
        this.uniqueCategories = new HashSet<String>();
        this.demandPredictor = new DemandPredictor();
    }

    /**
     * Product keeps the demand multiplier in a static field shared by all products.
     * Because the server holds two datasets, each request first re-applies this
     * dataset's multiplier so every calculation uses the right value.
     */
    public synchronized void activate() {
        Product.setGlobalDemandMultiplier(demandPredictor.getDemandMultiplier());
    }

    public synchronized void clearAll() {
        businesses.clear();
        outlets.clear();
        productLookup.clear();
        activityLog.clear();
        undoStack.clear();
        ledger.clear();
        transferHistory.clear();
        uniqueCategories.clear();
        currentDay = 1;
        txCounter = 1001;
    }

    private int nextTxNumber() {
        return txCounter++;
    }

    // =========================================================================
    // BUSINESS & OUTLET MANAGEMENT
    // =========================================================================

    public synchronized void registerBusiness(Business business) {
        if (business == null) {
            return;
        }
        String key = business.getBusinessId().toUpperCase();
        if (businesses.containsKey(key)) {
            throw new IllegalArgumentException("Business ID '" + business.getBusinessId() + "' already exists.");
        }
        businesses.put(key, business);
        logActivity("Business registered: [" + business.getBusinessId() + "] " + business.getName());
    }

    public synchronized void registerOutlet(Outlet outlet) {
        if (outlet == null) {
            return;
        }
        String key = outlet.getOutletCode().toUpperCase();
        if (outlets.containsKey(key)) {
            throw new IllegalArgumentException("Outlet code '" + outlet.getOutletCode() + "' already exists.");
        }
        Business parent = businesses.get(outlet.getBusinessId().toUpperCase());
        if (parent == null) {
            throw new IllegalArgumentException("Business '" + outlet.getBusinessId() + "' does not exist.");
        }
        outlets.put(key, outlet);
        parent.addOutlet(outlet);
        logActivity("Outlet registered: [" + outlet.getOutletCode() + "] " + outlet.getName());
    }

    public synchronized void updateOutlet(String outletCode, String name, String location) {
        Outlet outlet = getOutlet(outletCode);
        if (outlet == null) {
            throw new IllegalArgumentException("Outlet '" + outletCode + "' does not exist.");
        }
        outlet.setName(name);
        outlet.setLocation(location);
        logActivity("Outlet updated: [" + outlet.getOutletCode() + "] " + outlet.getName());
    }

    /** Removes an outlet and every product stocked there. */
    public synchronized void removeOutlet(String outletCode) {
        Outlet outlet = getOutlet(outletCode);
        if (outlet == null) {
            throw new IllegalArgumentException("Outlet '" + outletCode + "' does not exist.");
        }
        List<Product> toRemove = new ArrayList<Product>(outlet.getAllProducts());
        for (Product p : toRemove) {
            removeProductInternal(p);
        }
        outlets.remove(outlet.getOutletCode().toUpperCase());
        Business parent = getBusiness(outlet.getBusinessId());
        if (parent != null) {
            parent.removeOutlet(outlet.getOutletCode());
        }
        logActivity("Outlet removed: [" + outlet.getOutletCode() + "] " + outlet.getName());
    }

    /** Removes a business, all its outlets and all their products. */
    public synchronized void removeBusiness(String businessId) {
        Business biz = getBusiness(businessId);
        if (biz == null) {
            throw new IllegalArgumentException("Business '" + businessId + "' does not exist.");
        }
        for (Outlet outlet : biz.getOutlets()) {
            removeOutlet(outlet.getOutletCode());
        }
        businesses.remove(biz.getBusinessId().toUpperCase());
        logActivity("Business removed: [" + biz.getBusinessId() + "] " + biz.getName());
    }

    public synchronized Business getBusiness(String businessId) {
        if (businessId == null) return null;
        return businesses.get(businessId.trim().toUpperCase());
    }

    public synchronized Map<String, Business> getBusinesses() {
        return Collections.unmodifiableMap(businesses);
    }

    public synchronized Outlet getOutlet(String outletCode) {
        if (outletCode == null) return null;
        return outlets.get(outletCode.trim().toUpperCase());
    }

    public synchronized Map<String, Outlet> getOutlets() {
        return Collections.unmodifiableMap(outlets);
    }

    public synchronized List<Outlet> getOutletsForBusiness(String businessId) {
        if (businessId == null || "ALL".equalsIgnoreCase(businessId)) {
            return new ArrayList<Outlet>(outlets.values());
        }
        Business biz = getBusiness(businessId);
        return biz != null ? biz.getOutlets() : Collections.<Outlet>emptyList();
    }

    public synchronized List<Product> getScopedProducts(String businessId, String outletCode) {
        List<Product> result = new ArrayList<Product>();
        boolean filterBiz = businessId != null && !businessId.trim().isEmpty() && !"ALL".equalsIgnoreCase(businessId);
        boolean filterOut = outletCode != null && !outletCode.trim().isEmpty() && !"ALL".equalsIgnoreCase(outletCode);

        for (Outlet outlet : outlets.values()) {
            if (filterBiz && !outlet.getBusinessId().equalsIgnoreCase(businessId)) {
                continue;
            }
            if (filterOut && !outlet.getOutletCode().equalsIgnoreCase(outletCode)) {
                continue;
            }
            result.addAll(outlet.getAllProducts());
        }
        return result;
    }

    // =========================================================================
    // PRODUCT CRUD
    // =========================================================================

    public synchronized void addProduct(String outletCode, Product product) throws ProductNotFoundException {
        if (outletCode == null || product == null) {
            throw new IllegalArgumentException("Outlet code and product cannot be null.");
        }
        Outlet outlet = getOutlet(outletCode);
        if (outlet == null) {
            throw new ProductNotFoundException("Outlet with code '" + outletCode + "' does not exist.");
        }
        // Product IDs must be unique across all outlets, otherwise productLookup and the outlet maps disagree
        if (productLookup.containsKey(product.getId().toUpperCase())) {
            throw new IllegalArgumentException("Product ID '" + product.getId() + "' already exists. Choose a different ID.");
        }
        outlet.addProduct(product);
        productLookup.put(product.getId().toUpperCase(), product);
        uniqueCategories.add(product.getCategory());
        logActivity(String.format("Added [%s] %s (%d %s) to %s",
                product.getId(), product.getName(), product.getStock(), product.getUnit(), outlet.getName()));
    }

    public synchronized boolean hasProduct(String productId) {
        return productId != null && productLookup.containsKey(productId.trim().toUpperCase());
    }

    public synchronized Product getProductById(String productId) throws ProductNotFoundException {
        if (productId == null) {
            throw new ProductNotFoundException("Product ID cannot be null.");
        }
        Product p = productLookup.get(productId.trim().toUpperCase());
        if (p == null) {
            throw new ProductNotFoundException(productId);
        }
        return p;
    }

    /**
     * Replaces a product with an edited copy (same ID). Used when the product
     * details are edited, including a change between perishable and non-perishable.
     */
    public synchronized void replaceProduct(Product updated) throws ProductNotFoundException {
        Product old = getProductById(updated.getId());
        Outlet outlet = getOutlet(old.getOutletCode());
        if (outlet == null) {
            throw new ProductNotFoundException("Outlet '" + old.getOutletCode() + "' does not exist.");
        }
        outlet.removeProduct(old.getId());
        outlet.addProduct(updated);
        productLookup.put(updated.getId().toUpperCase(), updated);
        uniqueCategories.add(updated.getCategory());
        logActivity("Updated product [" + updated.getId() + "] " + updated.getName());
    }

    public synchronized Product removeProduct(String productId) throws ProductNotFoundException {
        Product p = getProductById(productId);
        removeProductInternal(p);
        logActivity("Removed product [" + p.getId() + "] " + p.getName());
        return p;
    }

    private void removeProductInternal(Product p) {
        productLookup.remove(p.getId().toUpperCase());
        Outlet outlet = outlets.get(p.getOutletCode().toUpperCase());
        if (outlet != null) {
            outlet.removeProduct(p.getId());
        }
        // Drop this product's sales from the undo stack so Undo cannot get stuck on a deleted product
        Iterator<SaleTransaction> undoIt = undoStack.iterator();
        while (undoIt.hasNext()) {
            if (undoIt.next().getProductId().equalsIgnoreCase(p.getId())) {
                undoIt.remove();
            }
        }
    }

    public synchronized List<Product> searchProducts(String query) {
        List<Product> results = new ArrayList<Product>();
        if (query == null || query.trim().isEmpty()) {
            return results;
        }
        String cleanQuery = query.trim().toLowerCase();
        Iterator<Product> it = productLookup.values().iterator();
        while (it.hasNext()) {
            Product p = it.next();
            if (p.getName().toLowerCase().contains(cleanQuery)
                    || p.getId().toLowerCase().contains(cleanQuery)
                    || p.getProductCode().toLowerCase().contains(cleanQuery)
                    || p.getCategory().toLowerCase().contains(cleanQuery)
                    || p.getOutletCode().toLowerCase().contains(cleanQuery)) {
                results.add(p);
            }
        }
        return results;
    }

    // =========================================================================
    // SALES, UNDO, RESTOCK & DAY ROLLOVER
    // =========================================================================

    public synchronized SaleTransaction recordSale(String productId, int quantity)
            throws ProductNotFoundException, OutOfStockException, InvalidQuantityException {
        return recordSale(productId, quantity, "");
    }

    public synchronized SaleTransaction recordSale(String productId, int quantity, String note)
            throws ProductNotFoundException, OutOfStockException, InvalidQuantityException {

        if (quantity <= 0) {
            throw new InvalidQuantityException(quantity);
        }
        Product product = getProductById(productId);
        if (product.getStock() < quantity) {
            throw new OutOfStockException(product.getId(), quantity, product.getStock());
        }

        product.deductStock(quantity);
        product.recordSaleEntry(quantity);

        int txNo = nextTxNumber();
        String cleanNote = (note == null || note.trim().isEmpty()) ? "Sale #" + txNo : note.trim();
        SaleTransaction tx = new SaleTransaction(txNo, product.getId(), product.getProductCode(),
                product.getOutletCode(), product.getName(), SaleTransaction.SALE, quantity,
                quantity * product.getPrice(), cleanNote, currentDay, false);
        addLedgerEntry(tx);
        undoStack.push(tx);
        while (undoStack.size() > UNDO_LIMIT) {
            undoStack.removeLast();
        }

        logActivity(String.format("Sale @%s: %dx '%s' (INR %.2f). Left: %d %s",
                product.getOutletCode(), quantity, product.getName(), tx.getTotalAmount(),
                product.getStock(), product.getUnit()));
        return tx;
    }

    /**
     * Reverts the most recent sale (LIFO). Restores stock and today's sales,
     * marks the sale as undone and records an UNDO entry in the ledger.
     */
    public synchronized SaleTransaction undoLastSale() throws IllegalStateException, ProductNotFoundException {
        if (undoStack.isEmpty()) {
            throw new IllegalStateException("Undo stack is empty! No sales transactions to revert.");
        }
        // Pop first: if the product no longer exists, the stale entry is discarded instead of blocking Undo forever
        SaleTransaction lastTx = undoStack.pop();
        Product product = getProductById(lastTx.getProductId());

        product.addStock(lastTx.getQuantity());
        product.deductTodaysSales(lastTx.getQuantity());
        lastTx.markUndone();

        SaleTransaction undoEntry = new SaleTransaction(nextTxNumber(), product.getId(), product.getProductCode(),
                product.getOutletCode(), product.getName(), SaleTransaction.UNDO, lastTx.getQuantity(), 0.0,
                "Reverted Sale #" + lastTx.getTransactionId(), currentDay, false);
        addLedgerEntry(undoEntry);

        logActivity(String.format("Undo #%d @%s: Restored %d units of '%s'. Stock now: %d",
                lastTx.getTransactionId(), product.getOutletCode(), lastTx.getQuantity(),
                product.getName(), product.getStock()));
        return lastTx;
    }

    public synchronized void restockProduct(String productId, int quantity)
            throws ProductNotFoundException, InvalidQuantityException {
        restockProduct(productId, quantity, "");
    }

    public synchronized SaleTransaction restockProduct(String productId, int quantity, String note)
            throws ProductNotFoundException, InvalidQuantityException {

        if (quantity <= 0) {
            throw new InvalidQuantityException("Restock quantity must be positive", quantity);
        }
        Product product = getProductById(productId);
        product.addStock(quantity);

        int txNo = nextTxNumber();
        String cleanNote = (note == null || note.trim().isEmpty()) ? "Restock +" + quantity : note.trim();
        SaleTransaction entry = new SaleTransaction(txNo, product.getId(), product.getProductCode(),
                product.getOutletCode(), product.getName(), SaleTransaction.RESTOCK, quantity, 0.0,
                cleanNote, currentDay, false);
        addLedgerEntry(entry);

        logActivity(String.format("Restock @%s: +%d %s of '%s'. Stock: %d",
                product.getOutletCode(), quantity, product.getUnit(), product.getName(), product.getStock()));
        return entry;
    }

    /** Closes the day: today's sales move into each product's 14-day history. Returns units sold today. */
    public synchronized int nextDay() {
        int totalDayUnits = 0;
        for (Product p : productLookup.values()) {
            totalDayUnits += p.getTodaysSales();
            p.closeDay();
        }
        currentDay++;
        logActivity(String.format("Next Day: Closed sales day for %d products (%d total units sold). Now Day %d.",
                productLookup.size(), totalDayUnits, currentDay));
        return totalDayUnits;
    }

    private void addLedgerEntry(SaleTransaction entry) {
        ledger.add(0, entry);
        while (ledger.size() > LEDGER_LIMIT) {
            ledger.remove(ledger.size() - 1);
        }
    }

    // =========================================================================
    // SMART INTER-OUTLET STOCK TRANSFERS
    // =========================================================================

    /**
     * Finds outlets of the same business where one outlet is low on a product and a
     * sibling outlet holds extra stock of the same Product ID and unit.
     */
    public synchronized List<TransferRecommendation> generateTransferRecommendations(String businessIdFilter, String outletCodeFilter) {
        List<TransferRecommendation> recommendations = new ArrayList<TransferRecommendation>();

        for (Business biz : businesses.values()) {
            if (businessIdFilter != null && !"ALL".equalsIgnoreCase(businessIdFilter)
                    && !biz.getBusinessId().equalsIgnoreCase(businessIdFilter)) {
                continue;
            }
            List<Outlet> bizOutlets = biz.getOutlets();
            if (bizOutlets.size() < 2) {
                continue;
            }

            for (Outlet destOutlet : bizOutlets) {
                for (Product destProd : destOutlet.getAllProducts()) {
                    double destAvgSales = demandPredictor.calculateAverageDailySales(destProd);
                    if (destAvgSales <= 0.0001) {
                        continue;
                    }
                    double destLevel = demandPredictor.calculateReorderLevel(destProd);
                    int destDaysBefore = demandPredictor.estimateDaysUntilStockout(destProd);
                    if (destProd.getStock() >= destLevel && destDaysBefore > 5) {
                        continue;
                    }
                    int destNeeded = Math.max(1, (int) Math.ceil(destLevel) - destProd.getStock());

                    for (Outlet srcOutlet : bizOutlets) {
                        if (srcOutlet.getOutletCode().equalsIgnoreCase(destOutlet.getOutletCode())) {
                            continue;
                        }
                        if (outletCodeFilter != null && !"ALL".equalsIgnoreCase(outletCodeFilter)
                                && !srcOutlet.getOutletCode().equalsIgnoreCase(outletCodeFilter)
                                && !destOutlet.getOutletCode().equalsIgnoreCase(outletCodeFilter)) {
                            continue;
                        }

                        Product srcProd = srcOutlet.findByProductCode(destProd.getProductCode());
                        if (srcProd == null || !srcProd.getUnit().equalsIgnoreCase(destProd.getUnit())) {
                            continue;
                        }

                        double srcLevel = demandPredictor.calculateReorderLevel(srcProd);
                        int srcSafeFloor = Math.max(5, (int) Math.ceil(srcLevel));
                        int srcExcess = srcProd.getStock() - srcSafeFloor;
                        if (srcExcess <= 0) {
                            continue;
                        }

                        int recommendedQty = Math.min(srcExcess, destNeeded);
                        if (recommendedQty <= 0) {
                            continue;
                        }

                        int srcDaysBefore = demandPredictor.estimateDaysUntilStockout(srcProd);
                        double srcAvgSales = demandPredictor.calculateAverageDailySales(srcProd);
                        int srcDaysAfter = srcAvgSales <= 0.0001 ? 999 : (int) Math.floor((srcProd.getStock() - recommendedQty) / srcAvgSales);
                        int destDaysAfter = (int) Math.floor((destProd.getStock() + recommendedQty) / destAvgSales);

                        String reason = String.format(
                                "%s is %s (%dd left, %d %s); %s has +%d extra above its Reorder Level (%d).",
                                destOutlet.getName(),
                                demandPredictor.determineUrgency(destDaysBefore).getLabel(),
                                destDaysBefore, destProd.getStock(), destProd.getUnit(),
                                srcOutlet.getName(), srcExcess, srcSafeFloor);

                        recommendations.add(new TransferRecommendation(
                                biz, srcOutlet, destOutlet, srcProd, destProd,
                                recommendedQty, srcExcess, destNeeded,
                                srcDaysBefore, srcDaysAfter, destDaysBefore, destDaysAfter, reason));
                    }
                }
            }
        }

        // Most urgent destination first, then the biggest transfer
        Collections.sort(recommendations, new Comparator<TransferRecommendation>() {
            @Override
            public int compare(TransferRecommendation a, TransferRecommendation b) {
                if (a.getDestDaysBefore() != b.getDestDaysBefore()) {
                    return Integer.compare(a.getDestDaysBefore(), b.getDestDaysBefore());
                }
                return Integer.compare(b.getRecommendedQuantity(), a.getRecommendedQuantity());
            }
        });
        return recommendations;
    }

    /**
     * Moves stock between two outlets of the SAME business for the same Product ID and unit.
     * The source must keep at least its Reorder Level; total stock is preserved.
     */
    public synchronized StockTransfer executeStockTransfer(String sourceProductId, String destProductId,
                                                           int quantity, String note)
            throws ProductNotFoundException, InvalidQuantityException, OutOfStockException {

        if (quantity <= 0) {
            throw new InvalidQuantityException("Transfer quantity must be positive", quantity);
        }

        Product srcProd = getProductById(sourceProductId);
        Product dstProd = getProductById(destProductId);

        if (srcProd.getOutletCode().equalsIgnoreCase(dstProd.getOutletCode())) {
            throw new IllegalArgumentException("Source and destination outlets must be different.");
        }

        Outlet srcOutlet = getOutlet(srcProd.getOutletCode());
        Outlet dstOutlet = getOutlet(dstProd.getOutletCode());
        if (srcOutlet == null || dstOutlet == null || !srcOutlet.getBusinessId().equalsIgnoreCase(dstOutlet.getBusinessId())) {
            throw new IllegalArgumentException("Transfers are only allowed between outlets of the same business.");
        }
        if (!srcProd.getProductCode().equalsIgnoreCase(dstProd.getProductCode())) {
            throw new IllegalArgumentException("Product ID mismatch: cannot transfer '" + srcProd.getProductCode()
                    + "' into '" + dstProd.getProductCode() + "'.");
        }
        if (!srcProd.getUnit().equalsIgnoreCase(dstProd.getUnit())) {
            throw new IllegalArgumentException("Unit mismatch: '" + srcProd.getUnit() + "' vs '" + dstProd.getUnit() + "'.");
        }
        if (srcProd.getStock() < quantity) {
            throw new OutOfStockException(srcProd.getId(), quantity, srcProd.getStock());
        }

        // Preserve the source outlet's safety buffer
        int srcFloor = (int) Math.ceil(demandPredictor.calculateReorderLevel(srcProd));
        if (srcProd.getStock() - quantity < srcFloor) {
            throw new IllegalArgumentException(String.format(
                    "Transfer rejected: %s must retain at least %d %s (minimum reorder level).",
                    srcOutlet.getName(), srcFloor, srcProd.getUnit()));
        }

        int srcBefore = srcProd.getStock();
        int dstBefore = dstProd.getStock();
        srcProd.deductStock(quantity);
        dstProd.addStock(quantity);

        StockTransfer transfer = new StockTransfer(nextTxNumber(),
                srcOutlet.getBusinessId(), srcOutlet.getOutletCode(), dstOutlet.getOutletCode(),
                srcProd.getProductCode(), srcProd.getName(), srcProd.getUnit(), quantity,
                srcBefore, srcProd.getStock(), dstBefore, dstProd.getStock(), note, currentDay);
        transferHistory.add(0, transfer);
        while (transferHistory.size() > TRANSFER_LIMIT) {
            transferHistory.remove(transferHistory.size() - 1);
        }
        logActivity(transfer.toString());
        return transfer;
    }

    // =========================================================================
    // PREDICTIONS & PRIORITY QUEUE RANKINGS
    // =========================================================================

    public synchronized PriorityQueue<ReorderSuggestion> generateUrgencyQueue() {
        return generateUrgencyQueue("ALL", "ALL");
    }

    public synchronized PriorityQueue<ReorderSuggestion> generateUrgencyQueue(String businessId, String outletCode) {
        PriorityQueue<ReorderSuggestion> pq = new PriorityQueue<ReorderSuggestion>();
        for (Product p : getScopedProducts(businessId, outletCode)) {
            pq.offer(evaluate(p));
        }
        return pq;
    }

    /** Full forecast for one product, labelled with its business and outlet names. */
    public synchronized ReorderSuggestion evaluate(Product p) {
        Outlet out = getOutlet(p.getOutletCode());
        Business biz = out != null ? getBusiness(out.getBusinessId()) : null;
        return demandPredictor.evaluateReorder(
                p,
                biz != null ? biz.getName() : "",
                out != null ? out.getOutletCode() : p.getOutletCode(),
                out != null ? out.getName() : "");
    }

    public synchronized Set<String> getActiveCriticalAlerts() {
        Set<String> criticalAlerts = new HashSet<String>();
        for (Product p : productLookup.values()) {
            int days = demandPredictor.estimateDaysUntilStockout(p);
            if (days <= 2) {
                criticalAlerts.add(String.format("CRITICAL @%s: '%s' [%s] - %d %s left (%dd)!",
                        p.getOutletCode(), p.getName(), p.getProductCode(), p.getStock(), p.getUnit(), days));
            }
        }
        return criticalAlerts;
    }

    // =========================================================================
    // STREAM API & REPORT QUERIES
    // =========================================================================

    public synchronized List<Product> getTopSellingProducts(int limit) {
        return getTopSellingProducts(limit, "ALL", "ALL");
    }

    public synchronized List<Product> getTopSellingProducts(int limit, String businessId, String outletCode) {
        return getScopedProducts(businessId, outletCode).stream()
                .sorted((p1, p2) -> Integer.compare(p2.getTotalUnitsSold(), p1.getTotalUnitsSold()))
                .limit(Math.max(1, limit))
                .collect(Collectors.toList());
    }

    public synchronized List<Product> getSlowMoversReport() {
        List<Product> list = new ArrayList<Product>(productLookup.values());
        Collections.sort(list, new Comparator<Product>() {
            @Override
            public int compare(Product p1, Product p2) {
                return Double.compare(p1.averageDailySales(), p2.averageDailySales());
            }
        });
        return list;
    }

    public synchronized List<Product> getDeadStockReport() {
        List<Product> deadStock = new ArrayList<Product>();
        for (Product p : productLookup.values()) {
            if (p.getTotalUnitsSold() == 0 || p.averageDailySales() <= 0.2) {
                deadStock.add(p);
            }
        }
        Collections.sort(deadStock, new Comparator<Product>() {
            @Override
            public int compare(Product p1, Product p2) {
                return Integer.compare(p2.getStock(), p1.getStock());
            }
        });
        return deadStock;
    }

    /** Slow and zero-sales products in a scope: average daily sales of 0.2 or less, or nothing sold. */
    public synchronized List<Product> getDeadStockReport(String businessId, String outletCode) {
        return getScopedProducts(businessId, outletCode).stream()
                .filter(p -> p.getHistoryTotal() == 0 || p.averageDailySales() <= 0.2)
                .sorted((p1, p2) -> Integer.compare(p2.getStock(), p1.getStock()))
                .collect(Collectors.toList());
    }

    /**
     * Total units sold per day across a scope for the last 14 days (index 13 = yesterday).
     * Shorter histories are lined up on the right, so the newest day always sits at index 13.
     */
    public synchronized int[] getDailySalesTotals(String businessId, String outletCode) {
        int[] daily = new int[14];
        for (Product p : getScopedProducts(businessId, outletCode)) {
            List<Integer> history = p.getSalesHistory();
            int offset = 14 - history.size();
            for (int i = 0; i < history.size(); i++) {
                int index = offset + i;
                if (index >= 0 && index < 14) {
                    daily[index] += history.get(i);
                }
            }
        }
        return daily;
    }

    /** Distinct categories in a scope, sorted A-Z (TreeSet keeps them sorted and unique). */
    public synchronized List<String> getCategories(String businessId, String outletCode) {
        TreeSet<String> categories = new TreeSet<String>();
        for (Product p : getScopedProducts(businessId, outletCode)) {
            categories.add(p.getCategory());
        }
        return new ArrayList<String>(categories);
    }

    /**
     * Every (source, destination) pair that a manual transfer could use: the same Product ID
     * stocked at two outlets of the same business. Each pair is a Product[2] {source, destination}.
     */
    public synchronized List<Product[]> getTransferPairs() {
        List<Product[]> pairs = new ArrayList<Product[]>();
        for (Business biz : businesses.values()) {
            List<Outlet> bizOutlets = biz.getOutlets();
            if (bizOutlets.size() < 2) {
                continue;
            }
            List<Product> bizProducts = new ArrayList<Product>();
            for (Outlet outlet : bizOutlets) {
                bizProducts.addAll(outlet.getAllProducts());
            }
            for (Product src : bizProducts) {
                for (Product dst : bizProducts) {
                    if (!src.getId().equals(dst.getId())
                            && src.getProductCode().equalsIgnoreCase(dst.getProductCode())
                            && !src.getOutletCode().equalsIgnoreCase(dst.getOutletCode())) {
                        pairs.add(new Product[] {src, dst});
                    }
                }
            }
        }
        return pairs;
    }

    public synchronized List<Product> getCriticalProductsStream() {
        return getCriticalProductsStream("ALL", "ALL");
    }

    public synchronized List<Product> getCriticalProductsStream(String businessId, String outletCode) {
        return getScopedProducts(businessId, outletCode).stream()
                .filter(p -> demandPredictor.estimateDaysUntilStockout(p) <= 2)
                .sorted((p1, p2) -> Integer.compare(
                        demandPredictor.estimateDaysUntilStockout(p1),
                        demandPredictor.estimateDaysUntilStockout(p2)))
                .collect(Collectors.toList());
    }

    public synchronized List<String> getDistinctCategoriesStream() {
        return productLookup.values().stream()
                .map(Product::getCategory)
                .distinct()
                .sorted()
                .collect(Collectors.toList());
    }

    public synchronized Map<String, Product> getAlphabeticalCatalog() {
        Map<String, Product> treeMap = new TreeMap<String, Product>();
        for (Product p : productLookup.values()) {
            treeMap.put(p.getName() + " [" + p.getId() + "]", p);
        }
        return treeMap;
    }

    public synchronized UrgencyLevel getOutletStockHealth(Outlet outlet) {
        if (outlet == null) return UrgencyLevel.SAFE;
        boolean hasWarning = false;
        for (Product p : outlet.getAllProducts()) {
            int days = demandPredictor.estimateDaysUntilStockout(p);
            if (days <= 2) {
                return UrgencyLevel.CRITICAL;
            } else if (days <= 5) {
                hasWarning = true;
            }
        }
        return hasWarning ? UrgencyLevel.WARNING : UrgencyLevel.SAFE;
    }

    public synchronized UrgencyLevel getBusinessHealth(Business biz) {
        boolean hasWarning = false;
        for (Outlet outlet : biz.getOutlets()) {
            UrgencyLevel level = getOutletStockHealth(outlet);
            if (level == UrgencyLevel.CRITICAL) {
                return UrgencyLevel.CRITICAL;
            }
            if (level == UrgencyLevel.WARNING) {
                hasWarning = true;
            }
        }
        return hasWarning ? UrgencyLevel.WARNING : UrgencyLevel.SAFE;
    }

    // =========================================================================
    // LOGGING, STATE ACCESS & LOADING (used by InventoryRepository)
    // =========================================================================

    private void logActivity(String entry) {
        activityLog.addFirst(entry);
        while (activityLog.size() > 20) {
            activityLog.removeLast();
        }
    }

    /** Returns a copy, so callers can loop over it while other requests add entries. */
    public synchronized List<String> getRecentActivityLog() {
        return new ArrayList<String>(activityLog);
    }

    public String getDataset() {
        return dataset;
    }

    public synchronized int getCurrentDay() {
        return currentDay;
    }

    public synchronized void setCurrentDay(int currentDay) {
        this.currentDay = Math.max(1, currentDay);
    }

    public synchronized int getTxCounter() {
        return txCounter;
    }

    public synchronized void setTxCounter(int txCounter) {
        this.txCounter = Math.max(1, txCounter);
    }

    public synchronized int getTotalProductCount() {
        return productLookup.size();
    }

    public synchronized Set<String> getUniqueCategories() {
        return Collections.unmodifiableSet(uniqueCategories);
    }

    public DemandPredictor getDemandPredictor() {
        return demandPredictor;
    }

    public synchronized Deque<SaleTransaction> getUndoStack() {
        return new ArrayDeque<SaleTransaction>(undoStack);
    }

    public synchronized List<SaleTransaction> getLedger() {
        return new ArrayList<SaleTransaction>(ledger);
    }

    public synchronized List<StockTransfer> getTransferHistory() {
        return new ArrayList<StockTransfer>(transferHistory);
    }

    /** Loading: ledger entries arrive newest first. */
    public synchronized void addLoadedLedgerEntry(SaleTransaction entry) {
        if (entry != null) {
            ledger.add(entry);
        }
    }

    /** Loading: transfers arrive newest first. */
    public synchronized void addLoadedTransfer(StockTransfer transfer) {
        if (transfer != null) {
            transferHistory.add(transfer);
        }
    }

    /**
     * Loading: rebuilds the undo stack from the ledger, so Undo still works after a restart.
     * The newest SALE entries that were not undone go back on the stack (at most UNDO_LIMIT).
     */
    public synchronized void rebuildUndoStack() {
        undoStack.clear();
        for (SaleTransaction entry : ledger) {
            if (undoStack.size() >= UNDO_LIMIT) {
                break;
            }
            if (SaleTransaction.SALE.equals(entry.getActionType()) && !entry.isUndone()
                    && hasProduct(entry.getProductId())) {
                undoStack.addLast(entry);   // ledger is newest first, so addLast keeps the newest on top
            }
        }
    }
}
