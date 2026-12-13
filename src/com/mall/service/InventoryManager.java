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

import java.sql.SQLException;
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
import java.util.stream.Collectors;

/**
 * Core Multi-Business & Multi-Outlet Inventory Management Facade.
 *
 * Coordinates:
 * - Businesses -> Outlets -> Products hierarchy
 * - Synchronized Sales, Restock, Undo (ArrayDeque), Next Day, and Smart Stock Transfers
 * - Simple Average Demand Predictions & Min-Heap Urgency Queue (PriorityQueue)
 * - Java 8 Stream API analytical queries & MySQL JDBC persistence
 */
public class InventoryManager {

    private final Map<String, Business> businesses;
    private final Map<String, Outlet> outlets;
    private final Map<String, Product> productLookup;
    private final LinkedList<String> activityLog;
    private final Deque<SaleTransaction> undoStack;
    private final List<StockTransfer> transferHistory;
    private final Set<String> uniqueCategories;

    private final DemandPredictor demandPredictor;
    private final InventoryRepository repository;

    public InventoryManager() {
        this.businesses = new LinkedHashMap<String, Business>();
        this.outlets = new LinkedHashMap<String, Outlet>();
        this.productLookup = new HashMap<String, Product>();
        this.activityLog = new LinkedList<String>();
        this.undoStack = new ArrayDeque<SaleTransaction>();
        this.transferHistory = new ArrayList<StockTransfer>();
        this.uniqueCategories = new HashSet<String>();
        this.demandPredictor = new DemandPredictor();
        this.repository = new InventoryRepository();
    }

    public synchronized void clearAll() {
        businesses.clear();
        outlets.clear();
        productLookup.clear();
        activityLog.clear();
        undoStack.clear();
        transferHistory.clear();
        uniqueCategories.clear();
    }

    // =========================================================================
    // BUSINESS & OUTLET MANAGEMENT
    // =========================================================================

    public synchronized void registerBusiness(Business business) {
        if (business != null) {
            businesses.put(business.getBusinessId().toUpperCase(), business);
            logActivity("Business registered: [" + business.getBusinessId() + "] " + business.getName() + " (" + business.getBusinessType() + ")");
            repository.upsertBusiness(business);
        }
    }

    public synchronized void registerOutlet(Outlet outlet) {
        if (outlet != null) {
            outlets.put(outlet.getOutletCode().toUpperCase(), outlet);
            Business parent = businesses.get(outlet.getBusinessId().toUpperCase());
            if (parent != null) {
                parent.addOutlet(outlet);
            }
            logActivity("Outlet registered: [" + outlet.getOutletCode() + "] " + outlet.getName());
            repository.upsertOutlet(outlet);
        }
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

    public synchronized Business getBusinessForOutlet(String outletCode) {
        Outlet outlet = getOutlet(outletCode);
        if (outlet == null) return null;
        return getBusiness(outlet.getBusinessId());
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
    // PRODUCT CRUD OPERATIONS
    // =========================================================================

    public synchronized void addProduct(String outletCode, Product product) throws ProductNotFoundException {
        if (outletCode == null || product == null) {
            throw new IllegalArgumentException("Outlet code and product cannot be null.");
        }
        Outlet outlet = getOutlet(outletCode);
        if (outlet == null) {
            throw new ProductNotFoundException("Outlet with code '" + outletCode + "' does not exist.");
        }
        outlet.addProduct(product);
        productLookup.put(product.getId().toUpperCase(), product);
        uniqueCategories.add(product.getCategory());
        logActivity(String.format("Added [%s] %s (%d %s) to %s",
                product.getId(), product.getName(), product.getStock(), product.getUnit(), outlet.getName()));
        repository.upsertProduct(outlet.getOutletCode(), product);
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

    public synchronized Product removeProduct(String productId) throws ProductNotFoundException {
        Product p = getProductById(productId);
        productLookup.remove(p.getId().toUpperCase());
        for (Outlet outlet : outlets.values()) {
            if (outlet.hasProduct(p.getId())) {
                outlet.removeProduct(p.getId());
                break;
            }
        }
        logActivity("Removed product [" + p.getId() + "] " + p.getName());
        repository.deleteProduct(p.getId());
        return p;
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

        if (quantity <= 0) {
            throw new InvalidQuantityException(quantity);
        }
        Product product = getProductById(productId);
        if (product.getStock() < quantity) {
            throw new OutOfStockException(product.getId(), quantity, product.getStock());
        }

        product.deductStock(quantity);
        product.recordSaleEntry(quantity);

        SaleTransaction tx = new SaleTransaction(
                product.getId(), product.getProductCode(), product.getOutletCode(),
                product.getName(), quantity, product.getPrice());
        undoStack.push(tx);
        while (undoStack.size() > 20) {
            undoStack.removeLast();
        }

        logActivity(String.format("Sale @%s: %dx '%s' (INR %.2f). Left: %d %s",
                product.getOutletCode(), quantity, product.getName(), tx.getTotalAmount(), product.getStock(), product.getUnit()));

        repository.recordTransaction(product.getId(), product.getOutletCode(), product.getProductCode(),
                "SALE", product.getStock(), product.getTodaysSales(), quantity, "Sale #" + tx.getTransactionId());
        return tx;
    }

    public synchronized SaleTransaction undoLastSale() throws IllegalStateException, ProductNotFoundException {
        if (undoStack.isEmpty()) {
            throw new IllegalStateException("Undo stack is empty! No sales transactions to revert.");
        }
        SaleTransaction lastTx = undoStack.peek();
        Product product = getProductById(lastTx.getProductId());
        undoStack.pop();

        product.addStock(lastTx.getQuantity());
        product.deductTodaysSales(lastTx.getQuantity());

        logActivity(String.format("Undo #%d @%s: Restored %d units of '%s'. Stock now: %d",
                lastTx.getTransactionId(), product.getOutletCode(), lastTx.getQuantity(), product.getName(), product.getStock()));

        repository.recordTransaction(product.getId(), product.getOutletCode(), product.getProductCode(),
                "UNDO", product.getStock(), product.getTodaysSales(), lastTx.getQuantity(), "Undo Sale #" + lastTx.getTransactionId());
        return lastTx;
    }

    public synchronized void restockProduct(String productId, int quantity)
            throws ProductNotFoundException, InvalidQuantityException {

        if (quantity <= 0) {
            throw new InvalidQuantityException("Restock quantity must be positive", quantity);
        }
        Product product = getProductById(productId);
        product.addStock(quantity);

        logActivity(String.format("Restock @%s: +%d %s of '%s'. Stock: %d",
                product.getOutletCode(), quantity, product.getUnit(), product.getName(), product.getStock()));

        repository.recordTransaction(product.getId(), product.getOutletCode(), product.getProductCode(),
                "RESTOCK", product.getStock(), product.getTodaysSales(), quantity, "Restock +" + quantity);
    }

    public synchronized void nextDay() {
        int totalDayUnits = 0;
        for (Product p : productLookup.values()) {
            totalDayUnits += p.getTodaysSales();
            p.closeDay();
        }
        logActivity(String.format("Next Day: Closed sales day for %d products (%d total units sold). History rolled.",
                productLookup.size(), totalDayUnits));
        try {
            if (DatabaseConnection.isDriverAvailable()) {
                repository.saveAll(this);
            }
        } catch (SQLException ignored) {
        }
    }

    // =========================================================================
    // SMART INTER-OUTLET STOCK TRANSFERS (Distinctive Project Feature)
    // =========================================================================

    /**
     * Evaluates all outlets within each business to identify excess stock at one outlet
     * that can safely help a low/critical outlet carrying the same Product ID & compatible unit.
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

            // Compare outlet pairs for matching products where one needs stock and another has extra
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
                                "%s is %s (%dd left, %d %s); %s holds +%d extra above its Reorder Level (%d).",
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
        return recommendations;
    }

    /**
     * Executes a synchronized stock transfer between two compatible outlets of the SAME business.
     * Validates matching Product ID, compatible unit, positive quantity, and source safety buffer.
     * Preserves total stock across both outlets.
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
            throw new IllegalArgumentException("Product ID mismatch: cannot transfer '" + srcProd.getProductCode() + "' into '" + dstProd.getProductCode() + "'.");
        }
        if (!srcProd.getUnit().equalsIgnoreCase(dstProd.getUnit())) {
            throw new IllegalArgumentException("Unit mismatch: '" + srcProd.getUnit() + "' vs '" + dstProd.getUnit() + "'.");
        }
        if (srcProd.getStock() < quantity) {
            throw new OutOfStockException(srcProd.getId(), quantity, srcProd.getStock());
        }

        // Preserve source safety buffer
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

        int srcAfter = srcProd.getStock();
        int dstAfter = dstProd.getStock();

        StockTransfer transfer = new StockTransfer(
                srcOutlet.getBusinessId(), srcOutlet.getOutletCode(), dstOutlet.getOutletCode(),
                srcProd.getProductCode(), srcProd.getName(), srcProd.getUnit(), quantity,
                srcBefore, srcAfter, dstBefore, dstAfter, note);
        transferHistory.add(0, transfer);
        logActivity(transfer.toString());

        repository.recordStockTransfer(srcProd.getId(), srcAfter, dstProd.getId(), dstAfter, transfer);
        return transfer;
    }

    public synchronized void addLoadedTransferRecord(StockTransfer transfer) {
        if (transfer != null) {
            transferHistory.add(transfer);
        }
    }

    public synchronized List<StockTransfer> getTransferHistory() {
        return Collections.unmodifiableList(new ArrayList<StockTransfer>(transferHistory));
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
            Outlet out = getOutlet(p.getOutletCode());
            Business biz = out != null ? getBusiness(out.getBusinessId()) : null;
            ReorderSuggestion suggestion = demandPredictor.evaluateReorder(
                    p,
                    biz != null ? biz.getName() : "",
                    out != null ? out.getOutletCode() : p.getOutletCode(),
                    out != null ? out.getName() : "");
            if (suggestion != null) {
                pq.offer(suggestion);
            }
        }
        return pq;
    }

    public synchronized Set<String> getActiveCriticalAlerts() {
        Set<String> criticalAlerts = new HashSet<String>();
        for (Product p : productLookup.values()) {
            int days = demandPredictor.estimateDaysUntilStockout(p);
            if (days <= 2) {
                criticalAlerts.add(String.format("CRITICAL @%s: '%s' [%s] — %d %s left (%dd)!",
                        p.getOutletCode(), p.getName(), p.getProductCode(), p.getStock(), p.getUnit(), days));
            }
        }
        return criticalAlerts;
    }

    // =========================================================================
    // STREAM API & REPORT QUERIES
    // =========================================================================

    public synchronized List<Product> getTopSellersReport() {
        return getTopSellingProducts(productLookup.size(), "ALL", "ALL");
    }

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

    // =========================================================================
    // LOGGING & MYSQL PERSISTENCE
    // =========================================================================

    private synchronized void logActivity(String entry) {
        activityLog.addFirst(entry);
        while (activityLog.size() > 20) {
            activityLog.removeLast();
        }
    }

    public synchronized List<String> getRecentActivityLog() {
        return Collections.unmodifiableList(activityLog);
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

    public synchronized Deque<SaleTransaction> getUndoStack() {
        return new ArrayDeque<SaleTransaction>(undoStack);
    }

    public synchronized boolean saveToDatabase() throws SQLException {
        boolean saved = repository.saveAll(this);
        if (saved) {
            logActivity("Saved snapshot (" + businesses.size() + " businesses, "
                    + outlets.size() + " outlets, " + productLookup.size() + " SKUs) to MySQL.");
        }
        return saved;
    }

    public synchronized boolean loadFromDatabase() throws SQLException {
        boolean loaded = repository.loadIntoManager(this);
        if (loaded) {
            logActivity("Loaded snapshot (" + businesses.size() + " businesses, "
                    + outlets.size() + " outlets, " + productLookup.size() + " SKUs) from MySQL.");
        }
        return loaded;
    }
}
