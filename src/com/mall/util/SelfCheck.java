package com.mall.util;

import com.mall.model.NonPerishableProduct;
import com.mall.model.PerishableProduct;
import com.mall.model.Product;
import com.mall.model.ReorderSuggestion;
import com.mall.model.ShopZone;
import com.mall.model.UrgencyLevel;
import com.mall.service.DatabaseConnection;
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
 * Automated verification harness for StockHome formulas, collections,
 * Streams, multithreading pause/resume, file I/O, and JDBC fallback.
 */
public class SelfCheck {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        System.out.println("==================================================================");
        System.out.println("       STOCKHOME SELF-CHECK VERIFICATION HARNESS (JAVA 8)         ");
        System.out.println("==================================================================");

        testSimpleAverageDailySales();
        testDaysUntilStockoutAndEdgeCases();
        testReorderPointAndSuggestedQuantity();
        testPriorityQueueUrgencyRanking();
        testUndoRestoresStockAndTodaysSales();
        testCloseDayKeepsHistoryAt14();
        testStreamApiQueries();
        testSimulationPauseResumeWaitNotify();
        testCsvBufferedReaderWriterRoundTrip();
        testDatabaseConnectionSafeFallback();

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

    private static void testSimpleAverageDailySales() {
        DemandPredictor predictor = new DemandPredictor();
        predictor.setDemandMultiplier(1.0);
        List<Integer> hist = Arrays.asList(10, 20, 30); // sum = 60, days = 3 -> avg = 20.0
        Product p = new PerishableProduct("T1", "Test Salad", 120.0, 50, "Food", 3, hist);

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

        Product normal = new PerishableProduct("T2", "Test Juice", 60.0, 50, "Food", 3, Arrays.asList(10, 20, 30));
        Product zeroStock = new PerishableProduct("T3", "Out Of Stock", 60.0, 0, "Food", 3, Arrays.asList(5, 5));
        Product emptyHist = new NonPerishableProduct("T4", "New Item", 500.0, 15, "Gadgets", 12, Collections.<Integer>emptyList());
        Product zeroDemand = new NonPerishableProduct("T5", "Zero Sales", 500.0, 15, "Gadgets", 12, Arrays.asList(0, 0, 0));

        int dNormal = predictor.estimateDaysUntilStockout(normal);       // floor(50/20) = 2
        int dZeroStock = predictor.estimateDaysUntilStockout(zeroStock); // 0
        int dEmpty = predictor.estimateDaysUntilStockout(emptyHist);     // 999
        int dZeroDemand = predictor.estimateDaysUntilStockout(zeroDemand); // 999

        boolean ok = (dNormal == 2) && (dZeroStock == 0) && (dEmpty == 999) && (dZeroDemand == 999);
        printResult("Stockout Days & Zero/Empty Edge Cases", ok,
                String.format("normal=%d, zeroStock=%d, empty=%d, zeroDemand=%d",
                        dNormal, dZeroStock, dEmpty, dZeroDemand));
    }

    private static void testReorderPointAndSuggestedQuantity() {
        DemandPredictor predictor = new DemandPredictor();
        predictor.setDemandMultiplier(1.0);

        // ADS = 20.0, Perishable leadTime = 2, safetyStock = ceil(20 * 1.5) = 30
        // ROP = (20 * 2) + 30 = 70.0; stock = 50 -> suggestedQty = ceil(70 - 50) = 20
        Product p = new PerishableProduct("T6", "Fresh Milk", 65.0, 50, "Food", 3, Arrays.asList(10, 20, 30));
        ReorderSuggestion sug = predictor.evaluateReorder(p);

        boolean ok = Math.abs(sug.getReorderPoint() - 70.0) < 0.0001
                && sug.getSuggestedQuantity() == 20
                && sug.getUrgency() == UrgencyLevel.CRITICAL
                && sug.getCalculationSteps() != null
                && sug.getCalculationSteps().contains("ROP =");

        printResult("Simplified ROP & Suggested Reorder Qty", ok,
                String.format("ROP=%.1f, qty=%d, urgency=%s",
                        sug.getReorderPoint(), sug.getSuggestedQuantity(), sug.getUrgency().getLabel()));
    }

    private static void testPriorityQueueUrgencyRanking() {
        InventoryManager manager = new InventoryManager();
        manager.getDemandPredictor().setDemandMultiplier(1.0);
        ShopZone z = new ShopZone("FOOD", "Food Court", "Food");
        manager.registerZone(z);

        try {
            // Safe: 200 units, ADS=10 -> 20 days
            manager.addProduct("FOOD", new PerishableProduct("S1", "Safe Item", 50.0, 200, "Food", 3, Arrays.asList(10, 10)));
            // Critical: 15 units, ADS=10 -> 1 day
            manager.addProduct("FOOD", new PerishableProduct("C1", "Critical Item", 50.0, 15, "Food", 3, Arrays.asList(10, 10)));
            // Warning: 40 units, ADS=10 -> 4 days
            manager.addProduct("FOOD", new PerishableProduct("W1", "Warning Item", 50.0, 40, "Food", 3, Arrays.asList(10, 10)));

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

    private static void testUndoRestoresStockAndTodaysSales() {
        InventoryManager manager = new InventoryManager();
        ShopZone z = new ShopZone("FOOD", "Food Court", "Food");
        manager.registerZone(z);
        try {
            Product p = new PerishableProduct("U1", "Undo Burger", 150.0, 30, "Food", 3, Arrays.asList(5, 6));
            manager.addProduct("FOOD", p);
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
        ShopZone z = new ShopZone("GROC", "Grocery", "Grocery");
        manager.registerZone(z);
        try {
            Product p = new NonPerishableProduct("D1", "Rice Pack", 240.0, 100, "Grocery", 12,
                    Arrays.asList(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14));
            manager.addProduct("GROC", p);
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
        DataSeeder.seedMallData(manager);

        List<Product> critical = manager.getCriticalProductsStream();
        List<Product> top3 = manager.getTopSellingProducts(3);
        List<String> cats = manager.getDistinctCategoriesStream();

        boolean ok = !critical.isEmpty() && top3.size() == 3 && cats.size() == 4;
        printResult("Java 8 Streams (filter, sorted, limit, distinct)", ok,
                String.format("critical=%d, top3=%d, categories=%s", critical.size(), top3.size(), cats));
    }

    private static void testSimulationPauseResumeWaitNotify() {
        InventoryManager manager = new InventoryManager();
        DataSeeder.seedMallData(manager);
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
                bw.write("ID,Name,Zone,Price,Stock,Type,Param");
                bw.newLine();
                bw.write("F199,Check Muffin,FOOD,120.00,25,Perishable,3");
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
            boolean ok = lines == 2 && dataRow.startsWith("F199,Check Muffin");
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
        // Without local MySQL configured, testConnection() must safely return false without crashing
        boolean alive = DatabaseConnection.testConnection();
        String msg = DatabaseConnection.getLastStatusMessage();
        boolean ok = (msg != null && !msg.isEmpty());
        printResult("JDBC DatabaseConnection Graceful Fallback", ok,
                "connected=" + alive + " (" + msg + ")");
    }
}
