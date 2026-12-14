package com.mall.util;

import com.mall.exceptions.InvalidQuantityException;
import com.mall.exceptions.OutOfStockException;
import com.mall.exceptions.ProductNotFoundException;
import com.mall.model.Business;
import com.mall.model.NonPerishableProduct;
import com.mall.model.Outlet;
import com.mall.model.PerishableProduct;
import com.mall.model.Product;
import com.mall.model.ReorderSuggestion;
import com.mall.model.StockTransfer;
import com.mall.model.TransferRecommendation;
import com.mall.model.UrgencyLevel;
import com.mall.service.DatabaseConnection;
import com.mall.service.DatabaseSetup;
import com.mall.service.InventoryRepository;
import com.mall.service.DemandPredictor;
import com.mall.service.InventoryManager;
import com.mall.service.SimulationService;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.PriorityQueue;

/**
 * Automated verification harness for StockHome Multi-Business & Multi-Outlet formulas,
 * collections, Smart Stock Transfers, Streams, pause/resume threads, CSV I/O, and JDBC fallback.
 */
public class SelfCheck {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        System.out.println("==================================================================");
        System.out.println("     STOCKHOME SELF-CHECK VERIFICATION HARNESS (MULTI-OUTLET)     ");
        System.out.println("==================================================================");

        testBusinessAndOutletCreationAndCrud();
        testSimpleAverageDailySales();
        testDaysUntilStockoutAndEdgeCases();
        testReorderPointAndSuggestedQuantity();
        testPriorityQueueUrgencyRanking();
        testSmartStockTransferLogic();
        testUndoRestoresStockAndTodaysSales();
        testCloseDayKeepsHistoryAt14();
        testStreamApiQueries();
        testSimulationPauseResumeWaitNotify();
        testCsvBufferedReaderWriterRoundTrip();
        testDatabaseConnectionSafeFallback();
        testTransferGuardrailsCrossBusinessAndSafetyFloor();
        testCustomExceptionsAndPolymorphism();

        System.out.println("==================================================================");
        System.out.printf("SUMMARY: %d PASSED, %d FAILED%n", passed, failed);
        System.out.println("==================================================================");

        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void printResult(String checkName, boolean ok, String detail) {
        if (ok) {
            passed++;
            System.out.printf("[PASS] %-46s | %s%n", checkName, detail);
        } else {
            failed++;
            System.out.printf("[FAIL] %-46s | %s%n", checkName, detail);
        }
    }

    private static void testBusinessAndOutletCreationAndCrud() {
        InventoryManager manager = new InventoryManager();
        Business biz = new Business("BIZ-PHARM", "MedCare Pharmacy", "Pharmacy", "Riya");
        Outlet o1 = new Outlet("MC-1", "BIZ-PHARM", "MedCare East", "Sector 10");
        Outlet o2 = new Outlet("MC-2", "BIZ-PHARM", "MedCare West", "Sector 20");
        manager.registerBusiness(biz);
        manager.registerOutlet(o1);
        manager.registerOutlet(o2);
        try {
            Product item = new PerishableProduct("MC1-VIT", "VITC", "Vitamin C Pack", 180.0, 25, "Pharmacy", "box", "Expiry 2027", 90, Arrays.asList(4, 6));
            manager.addProduct("MC-1", item);
            Product found = manager.getProductById("MC1-VIT");
            boolean ok = biz.getOutletCount() == 2 && found != null && "MC-1".equals(found.getOutletCode());
            manager.removeProduct("MC1-VIT");
            boolean removed = o1.getProductCount() == 0;
            printResult("Business & Outlet Creation + Product CRUD", ok && removed,
                    String.format("outlets=%d, removed=%s", biz.getOutletCount(), removed));
        } catch (Exception e) {
            printResult("Business & Outlet Creation + Product CRUD", false, e.getMessage());
        }
    }

    private static void testSimpleAverageDailySales() {
        DemandPredictor predictor = new DemandPredictor();
        predictor.setDemandMultiplier(1.0);
        List<Integer> hist = Arrays.asList(10, 20, 30); // avg = 20.0
        Product p = new PerishableProduct("T1", "Test Salad", 120.0, 50, "Grocery", 3, hist);

        double adsModel = p.calculateAverageDailySales();
        double adsPredictor = predictor.calculateAverageDailySales(p);

        predictor.setDemandMultiplier(1.5);
        double boostedAds = predictor.calculateAverageDailySales(p);
        predictor.setDemandMultiplier(1.0);

        boolean ok = Math.abs(adsModel - 20.0) < 0.0001
                && Math.abs(adsPredictor - 20.0) < 0.0001
                && Math.abs(boostedAds - 30.0) < 0.0001;
        printResult("Simple Average Daily Sales + Multiplier", ok,
                String.format("1.0x=%.2f, 1.5x=%.2f", adsPredictor, boostedAds));
    }

    private static void testDaysUntilStockoutAndEdgeCases() {
        DemandPredictor predictor = new DemandPredictor();
        predictor.setDemandMultiplier(1.0);

        Product normal = new PerishableProduct("T2", "Test Juice", 60.0, 50, "Grocery", 3, Arrays.asList(10, 20, 30));
        Product zeroStock = new PerishableProduct("T3", "Out Of Stock", 60.0, 0, "Grocery", 3, Arrays.asList(5, 5));
        Product emptyHist = new NonPerishableProduct("T4", "New Item", 500.0, 15, "Electronics", 12, Collections.<Integer>emptyList());
        Product zeroDemand = new NonPerishableProduct("T5", "Zero Sales", 500.0, 15, "Electronics", 12, Arrays.asList(0, 0, 0));

        int dNormal = predictor.estimateDaysUntilStockout(normal);
        int dZeroStock = predictor.estimateDaysUntilStockout(zeroStock);
        int dEmpty = predictor.estimateDaysUntilStockout(emptyHist);
        int dZeroDemand = predictor.estimateDaysUntilStockout(zeroDemand);

        boolean ok = (dNormal == 2) && (dZeroStock == 0) && (dEmpty == 999) && (dZeroDemand == 999);
        printResult("Stockout Days & Zero/Empty Edge Cases", ok,
                String.format("normal=%d, zeroStock=%d, empty=%d, zeroDemand=%d",
                        dNormal, dZeroStock, dEmpty, dZeroDemand));
    }

    private static void testReorderPointAndSuggestedQuantity() {
        DemandPredictor predictor = new DemandPredictor();
        predictor.setDemandMultiplier(1.0);

        Product p = new PerishableProduct("T6", "Fresh Milk", 65.0, 50, "Grocery", 3, Arrays.asList(10, 20, 30));
        ReorderSuggestion sug = predictor.evaluateReorder(p);

        // Avg = 20/day, Reorder Level = 20*2 + 30 = 70, Target = 70 + 20*7 = 210, Restock = 210 - 50 = 160
        boolean ok = Math.abs(sug.getReorderLevel() - 70.0) < 0.0001
                && sug.getSuggestedQuantity() == 160
                && sug.getUrgency() == UrgencyLevel.CRITICAL
                && sug.getCalculationSteps() != null
                && sug.getCalculationSteps().contains("Reorder Level =");

        printResult("Reorder Level & Suggested Restock Qty", ok,
                String.format("reorderLevel=%.1f, qty=%d, urgency=%s",
                        sug.getReorderLevel(), sug.getSuggestedQuantity(), sug.getUrgency().getLabel()));
    }

    private static void testPriorityQueueUrgencyRanking() {
        InventoryManager manager = new InventoryManager();
        manager.getDemandPredictor().setDemandMultiplier(1.0);
        manager.registerBusiness(new Business("BIZ1", "FreshMart", "Grocery"));
        manager.registerOutlet(new Outlet("OUT1", "BIZ1", "North", "Sector 1"));

        try {
            manager.addProduct("OUT1", new PerishableProduct("S1", "Safe Item", 50.0, 200, "Grocery", 3, Arrays.asList(10, 10)));
            manager.addProduct("OUT1", new PerishableProduct("C1", "Critical Item", 50.0, 15, "Grocery", 3, Arrays.asList(10, 10)));
            manager.addProduct("OUT1", new PerishableProduct("W1", "Warning Item", 50.0, 40, "Grocery", 3, Arrays.asList(10, 10)));

            PriorityQueue<ReorderSuggestion> pq = manager.generateUrgencyQueue();
            ReorderSuggestion first = pq.poll();
            ReorderSuggestion second = pq.poll();
            ReorderSuggestion third = pq.poll();

            boolean ok = first != null && "C1".equals(first.getProduct().getId())
                    && second != null && "W1".equals(second.getProduct().getId())
                    && third != null && "S1".equals(third.getProduct().getId());
            printResult("PriorityQueue Min-Heap Urgency Ranking", ok,
                    String.format("Order: %s -> %s -> %s",
                            first.getProduct().getId(), second.getProduct().getId(), third.getProduct().getId()));
        } catch (Exception e) {
            printResult("PriorityQueue Min-Heap Urgency Ranking", false, e.getMessage());
        }
    }

    private static void testSmartStockTransferLogic() {
        InventoryManager manager = new InventoryManager();
        manager.getDemandPredictor().setDemandMultiplier(1.0);
        DataSeeder.seedDemoData(manager);

        try {
            List<TransferRecommendation> recs = manager.generateTransferRecommendations("BIZ-FRESH", "ALL");
            Product srcBefore = manager.getProductById("FMC-MILK1L");
            Product dstBefore = manager.getProductById("FMN-MILK1L");
            int totalBefore = srcBefore.getStock() + dstBefore.getStock();

            StockTransfer tr = manager.executeStockTransfer("FMC-MILK1L", "FMN-MILK1L", 25, "Rescue FM-NORTH dairy");
            int totalAfter = srcBefore.getStock() + dstBefore.getStock();

            boolean ok = !recs.isEmpty()
                    && totalBefore == totalAfter
                    && tr.getQuantity() == 25
                    && !manager.getTransferHistory().isEmpty();
            printResult("Smart Stock Transfer & Stock Conservation", ok,
                    String.format("recs=%d, totalBefore=%d, totalAfter=%d", recs.size(), totalBefore, totalAfter));
        } catch (Exception e) {
            printResult("Smart Stock Transfer & Stock Conservation", false, e.getMessage());
        }
    }

    private static void testUndoRestoresStockAndTodaysSales() {
        InventoryManager manager = new InventoryManager();
        manager.registerBusiness(new Business("BIZ1", "FreshMart", "Grocery"));
        manager.registerOutlet(new Outlet("OUT1", "BIZ1", "North", "Sector 1"));
        try {
            Product p = new PerishableProduct("U1", "Undo Salad", 150.0, 30, "Grocery", 3, Arrays.asList(5, 6));
            manager.addProduct("OUT1", p);
            manager.recordSale("U1", 4);
            boolean afterSale = (p.getStock() == 26 && p.getTodaysSales() == 4);
            manager.undoLastSale();
            boolean afterUndo = (p.getStock() == 30 && p.getTodaysSales() == 0);

            printResult("Undo Restores Stock & todaysSales", afterSale && afterUndo,
                    String.format("stock=%d, todaysSales=%d", p.getStock(), p.getTodaysSales()));
        } catch (Exception e) {
            printResult("Undo Restores Stock & todaysSales", false, e.getMessage());
        }
    }

    private static void testCloseDayKeepsHistoryAt14() {
        InventoryManager manager = new InventoryManager();
        manager.registerBusiness(new Business("BIZ1", "FreshMart", "Grocery"));
        manager.registerOutlet(new Outlet("OUT1", "BIZ1", "North", "Sector 1"));
        try {
            Product p = new NonPerishableProduct("D1", "Rice Pack", 240.0, 100, "Grocery", 12,
                    Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14));
            manager.addProduct("OUT1", p);
            manager.recordSale("D1", 25);
            manager.nextDay();

            List<Integer> hist = p.getSalesHistory();
            boolean ok = hist.size() == 14
                    && hist.get(0) == 2
                    && hist.get(13) == 25
                    && p.getTodaysSales() == 0;
            printResult("closeDay Keeps Sales History Bounded at 14", ok,
                    String.format("size=%d, oldest=%d, newest=%d", hist.size(), hist.get(0), hist.get(13)));
        } catch (Exception e) {
            printResult("closeDay Keeps Sales History Bounded at 14", false, e.getMessage());
        }
    }

    private static void testStreamApiQueries() {
        InventoryManager manager = new InventoryManager();
        manager.getDemandPredictor().setDemandMultiplier(1.0);
        DataSeeder.seedDemoData(manager);

        List<Product> critical = manager.getCriticalProductsStream();
        List<Product> top3 = manager.getTopSellingProducts(3);
        List<String> cats = manager.getDistinctCategoriesStream();

        boolean ok = !critical.isEmpty() && top3.size() == 3 && cats.size() >= 4;
        printResult("Java 8 Streams (filter, sorted, limit, distinct)", ok,
                String.format("critical=%d, top3=%d, categories=%d", critical.size(), top3.size(), cats.size()));
    }

    private static void testSimulationPauseResumeWaitNotify() {
        InventoryManager manager = new InventoryManager();
        DataSeeder.seedDemoData(manager);
        SimulationService sim = new SimulationService(manager);
        Thread t = new Thread(sim, "SelfCheckSimThread");
        t.setDaemon(true);
        t.start();

        try {
            Thread.sleep(250);
            sim.pauseSimulation();
            Thread.sleep(150);
            boolean pausedOk = sim.isPaused() && sim.isRunning();
            sim.resumeSimulation();
            Thread.sleep(150);
            boolean resumedOk = !sim.isPaused() && sim.isRunning();
            sim.stopSimulation();
            t.interrupt();
            t.join(1500);
            boolean stoppedOk = !sim.isRunning() && !t.isAlive();

            printResult("Simulation wait()/notifyAll() Pause & Resume", pausedOk && resumedOk && stoppedOk,
                    String.format("paused=%s, resumed=%s, stopped=%s", pausedOk, resumedOk, stoppedOk));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            printResult("Simulation wait()/notifyAll() Pause & Resume", false, "Interrupted");
        }
    }

    private static void testCsvBufferedReaderWriterRoundTrip() {
        File temp = null;
        try {
            temp = File.createTempFile("stockhome_check_", ".csv");
            try (BufferedWriter bw = new BufferedWriter(new FileWriter(temp))) {
                bw.write("ID,Name,Outlet,Price,Stock,Type,Param");
                bw.newLine();
                bw.write("FMN-T1,Check Muffin,FM-NORTH,120.00,25,Perishable,3");
                bw.newLine();
            }
            int lines = 0;
            String dataRow = "";
            try (BufferedReader br = new BufferedReader(new FileReader(temp))) {
                String line;
                while ((line = br.readLine()) != null) {
                    lines++;
                    dataRow = line;
                }
            }
            boolean ok = lines == 2 && dataRow.startsWith("FMN-T1,Check Muffin");
            printResult("CSV FileReader/FileWriter Round-Trip", ok, "lines=" + lines);
        } catch (Exception e) {
            printResult("CSV FileReader/FileWriter Round-Trip", false, e.getMessage());
        } finally {
            if (temp != null && temp.exists()) {
                temp.delete();
            }
        }
    }

    private static void testDatabaseConnectionSafeFallback() {
        boolean driverLoaded = DatabaseConnection.isDriverAvailable();
        if (!DatabaseConnection.isConfigured()) {
            printResult("JDBC Save & Load Round-Trip (skipped)", driverLoaded,
                    "driverLoaded=" + driverLoaded + ", db.properties not found so MySQL was not tested");
            return;
        }
        String checkDataset = "selfcheck";
        InventoryRepository repo = new InventoryRepository();
        try {
            DatabaseSetup.createTables(new File("schema.sql"));

            InventoryManager writer = new InventoryManager(checkDataset);
            DataSeeder.seedDemoData(writer);
            writer.recordSale("FMN-MILK1L", 3, "SelfCheck sale");
            int expectedProducts = writer.getTotalProductCount();
            int expectedStock = writer.getProductById("FMN-MILK1L").getStock();
            repo.saveDataset(writer);

            // Simulate a server restart: load the same dataset into a fresh manager
            InventoryManager reader = new InventoryManager(checkDataset);
            boolean loaded = repo.loadDataset(reader);
            boolean ok = loaded
                    && reader.getTotalProductCount() == expectedProducts
                    && reader.getBusinesses().size() == writer.getBusinesses().size()
                    && reader.getProductById("FMN-MILK1L").getStock() == expectedStock
                    && reader.getUndoStack().size() == 1
                    && reader.getLedger().size() == 1;
            printResult("JDBC Save & Load Round-Trip (MySQL)", ok,
                    String.format("businesses=%d, products=%d, milkStock=%d, undo=%d",
                            reader.getBusinesses().size(), reader.getTotalProductCount(),
                            reader.getProductById("FMN-MILK1L").getStock(), reader.getUndoStack().size()));
        } catch (Exception e) {
            printResult("JDBC Save & Load Round-Trip (MySQL)", false, e.getMessage());
        } finally {
            try {
                repo.deleteDataset(checkDataset);
            } catch (Exception ignored) {
                // nothing to clean up if the database was unreachable
            }
        }
    }

    private static void testTransferGuardrailsCrossBusinessAndSafetyFloor() {
        InventoryManager manager = new InventoryManager();
        manager.getDemandPredictor().setDemandMultiplier(1.0);
        DataSeeder.seedDemoData(manager);

        boolean crossBizBlocked = false;
        try {
            // FreshMart (BIZ-FRESH) -> UrbanWear (BIZ-URBAN) must be rejected
            manager.executeStockTransfer("FMC-MILK1L", "UWM-LINEN", 5, "Invalid cross-biz");
        } catch (IllegalArgumentException ex) {
            crossBizBlocked = true;
        } catch (Exception ignored) {
        }

        boolean safetyFloorBlocked = false;
        try {
            // Attempting to drain FMC-MILK1L below its ROP safety floor must be rejected
            manager.executeStockTransfer("FMC-MILK1L", "FMN-MILK1L", 170, "Exceeds surplus");
        } catch (IllegalArgumentException ex) {
            safetyFloorBlocked = ex.getMessage() != null && ex.getMessage().contains("minimum reorder level");
        } catch (Exception ignored) {
        }

        printResult("Transfer Guardrails (Same-Biz & Safety Buffer)", crossBizBlocked && safetyFloorBlocked,
                String.format("crossBizBlocked=%s, safetyFloorBlocked=%s", crossBizBlocked, safetyFloorBlocked));
    }

    private static void testCustomExceptionsAndPolymorphism() {
        InventoryManager manager = new InventoryManager();
        manager.registerBusiness(new Business("B1", "VerifyMart", "Grocery"));
        manager.registerOutlet(new Outlet("O1", "B1", "Main", "Sector 1"));
        Product perish = new PerishableProduct("P1", "Milk", 50.0, 5, "Dairy", 3, Arrays.asList(10, 10));
        Product nonPerish = new NonPerishableProduct("N1", "Headphones", 1500.0, 5, "Audio", 12, Arrays.asList(10, 10));

        boolean polyOk = perish.calculateDeliveryTimeDays() == 2
                && nonPerish.calculateDeliveryTimeDays() == 5
                && perish.calculateSafetyStock() == 15
                && nonPerish.calculateSafetyStock() == 30;

        boolean oosCaught = false;
        boolean invalidQtyCaught = false;
        boolean notFoundCaught = false;
        try {
            manager.addProduct("O1", perish);
            try {
                manager.recordSale("P1", 10);
            } catch (OutOfStockException e) {
                oosCaught = true;
            }
            try {
                manager.recordSale("P1", 0);
            } catch (InvalidQuantityException e) {
                invalidQtyCaught = true;
            }
            try {
                manager.getProductById("DOES-NOT-EXIST");
            } catch (ProductNotFoundException e) {
                notFoundCaught = true;
            }
        } catch (Exception ignored) {
        }

        boolean ok = polyOk && oosCaught && invalidQtyCaught && notFoundCaught;
        printResult("Polymorphism & Custom Checked Exceptions", ok,
                String.format("poly=%s, OOS=%s, InvalidQty=%s, NotFound=%s",
                        polyOk, oosCaught, invalidQtyCaught, notFoundCaught));
    }
}
