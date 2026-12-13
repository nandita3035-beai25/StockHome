package com.mall.ui;

import com.mall.exceptions.InvalidQuantityException;
import com.mall.exceptions.OutOfStockException;
import com.mall.exceptions.ProductNotFoundException;
import com.mall.model.Business;
import com.mall.model.NonPerishableProduct;
import com.mall.model.Outlet;
import com.mall.model.PerishableProduct;
import com.mall.model.Product;
import com.mall.model.ReorderSuggestion;
import com.mall.model.SaleTransaction;
import com.mall.model.StockTransfer;
import com.mall.model.TransferRecommendation;
import com.mall.model.UrgencyLevel;
import com.mall.service.DemandPredictor;
import com.mall.service.InventoryManager;
import com.mall.service.SimulationService;

import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Scanner;
import java.util.Set;

/**
 * Interactive Console Interface for StockHome Multi-Business & Multi-Outlet Inventory Predictor.
 */
public class MenuController {

    private final InventoryManager manager;
    private final OutletNetworkRenderer networkRenderer;
    private final Scanner scanner;

    public MenuController(InventoryManager manager) {
        this.manager = manager;
        this.networkRenderer = new OutletNetworkRenderer(manager);
        this.scanner = new Scanner(System.in);
    }

    public void start() {
        ConsoleAnimation.playIntroAnimation();

        boolean exitRequested = false;
        while (!exitRequested) {
            printMainMenu();
            int choice = readIntInput("Enter menu selection (1 - 14): ", 1, 14);

            try {
                switch (choice) {
                    case 1:
                        handleViewNetwork();
                        break;
                    case 2:
                        handleViewProductsByOutlet();
                        break;
                    case 3:
                        handleRecordSale();
                        break;
                    case 4:
                        handleRestockProduct();
                        break;
                    case 5:
                        handleAddBusinessOutletOrProduct();
                        break;
                    case 6:
                        handlePredictStockouts();
                        break;
                    case 7:
                        handleReorderSuggestions();
                        break;
                    case 8:
                        handleUrgencyRankingPriorityQueue();
                        break;
                    case 9:
                        handleSmartStockTransfers();
                        break;
                    case 10:
                        handleReportsMenu();
                        break;
                    case 11:
                        handleUndoLastSale();
                        break;
                    case 12:
                        handleLiveSimulationMode();
                        break;
                    case 13:
                        handleNextDay();
                        break;
                    case 14:
                        exitRequested = true;
                        System.out.println(ConsoleColors.bold("\nClosing StockHome console session. Goodbye!\n"));
                        break;
                }
            } catch (Exception e) {
                System.out.println(ConsoleColors.red("An unexpected error occurred: " + e.getMessage()));
            } finally {
                if (!exitRequested && choice != 12) {
                    pauseForEnter();
                }
            }
        }
    }

    private void printMainMenu() {
        System.out.println("\n" + ConsoleColors.cyan("================================================================================"));
        System.out.println(ConsoleColors.bold("     STOCKHOME — MULTI-BUSINESS & MULTI-OUTLET INVENTORY DEMAND PREDICTOR"));
        System.out.println(ConsoleColors.cyan("================================================================================"));

        Set<String> criticalAlerts = manager.getActiveCriticalAlerts();
        if (!criticalAlerts.isEmpty()) {
            StringBuilder alertMsg = new StringBuilder();
            int count = 0;
            for (String a : criticalAlerts) {
                if (count++ >= 3) break;
                alertMsg.append(a).append(" | ");
            }
            System.out.println(ConsoleColors.red("  ALERT: " + alertMsg.toString()));
        }

        System.out.println("  1.  View Business & Outlet Network Health");
        System.out.println("  2.  View Inventory by Business & Outlet");
        System.out.println("  3.  Record Customer Sale (Synchronized, Undo Stack)");
        System.out.println("  4.  Restock Product at Outlet");
        System.out.println("  5.  Add Business, Outlet, or Product");
        System.out.println("  6.  Predict Stock-outs (Average Daily Sales)");
        System.out.println("  7.  Generate Restock Suggestions (Reorder Level, Safety Stock & Steps)");
        System.out.println("  8.  Urgency Ranking (PriorityQueue Min-Heap)");
        System.out.println("  9.  Smart Stock Transfers (Same-Business Inter-Outlet Balancing)");
        System.out.println("  10. Inventory Reports & 14-Day Sales Table");
        System.out.println("  11. Undo Last Sale (LIFO ArrayDeque)");
        System.out.println("  12. Live Sales Simulation (Runnable + wait/notifyAll)");
        System.out.println("  13. Advance to Next Day (Close Day & Roll History)");
        System.out.println("  14. Exit Application");
        System.out.println(ConsoleColors.cyan("--------------------------------------------------------------------------------"));
        System.out.printf("  [Businesses: %d | Outlets: %d | Products: %d | Demand Multiplier: %.2fx]\n",
                manager.getBusinesses().size(), manager.getOutlets().size(),
                manager.getTotalProductCount(), manager.getDemandPredictor().getDemandMultiplier());
        System.out.println(ConsoleColors.cyan("================================================================================"));
    }

    private void handleViewNetwork() {
        networkRenderer.renderNetwork();
        networkRenderer.print2DOutletMatrixArchitecture();
    }

    private void handleViewProductsByOutlet() {
        System.out.println("\n" + ConsoleColors.bold("--- INVENTORY DIRECTORY BY BUSINESS & OUTLET ---"));
        for (Business biz : manager.getBusinesses().values()) {
            System.out.println("\n" + ConsoleColors.cyan("=== BUSINESS: " + biz.getName() + " [" + biz.getBusinessId() + "] (" + biz.getBusinessType() + ") ==="));
            for (Outlet outlet : biz.getOutlets()) {
                System.out.println("  " + ConsoleColors.yellow(">> Outlet [" + outlet.getOutletCode() + "] " + outlet.getName()
                        + " (" + outlet.getLocation() + ") - Health: " + manager.getOutletStockHealth(outlet).getLabel()));
                System.out.printf("     %-10s | %-10s | %-26s | %-8s | %-6s | %-10s | %-10s%n",
                        "Entry ID", "Product ID", "Product Name", "Price", "Stock", "Days Left", "Type");
                System.out.println("     -----------------------------------------------------------------------------------------");

                Iterator<Product> it = outlet.getAllProducts().iterator();
                while (it.hasNext()) {
                    Product p = it.next();
                    int daysLeft = manager.getDemandPredictor().estimateDaysUntilStockout(p);
                    String daysStr = (daysLeft >= 999) ? "No Sales" : (daysLeft + " days");
                    String typeStr = (p instanceof PerishableProduct) ? "Perish" : "Durable";
                    String colorCode = daysLeft <= 2 ? ConsoleColors.BOLD_RED : (daysLeft <= 5 ? ConsoleColors.BOLD_YELLOW : ConsoleColors.GREEN);

                    System.out.printf("     %-10s | %-10s | %-26s | INR %-4.0f | %-6d | %s | %-10s%n",
                            p.getId(), p.getProductCode(), p.getName(), p.getPrice(), p.getStock(),
                            ConsoleColors.colorize(String.format("%-10s", daysStr), colorCode), typeStr);
                }
            }
        }
    }

    private void handleRecordSale() {
        String id = readStringInput("\nEnter Product ID (e.g. FMN-MILK1L, TH-EARBD): ").toUpperCase();
        int qty = readIntInput("Enter units sold: ", 1, 10000);
        try {
            SaleTransaction tx = manager.recordSale(id, qty);
            System.out.println(ConsoleColors.green("[SUCCESS] " + tx.toString()));
        } catch (ProductNotFoundException e) {
            System.out.println(ConsoleColors.red("[NOT FOUND] " + e.getMessage()));
        } catch (OutOfStockException e) {
            System.out.println(ConsoleColors.red("[OUT OF STOCK] " + e.getMessage()));
        } catch (InvalidQuantityException e) {
            System.out.println(ConsoleColors.red("[INVALID QTY] " + e.getMessage()));
        }
    }

    private void handleRestockProduct() {
        String id = readStringInput("\nEnter Product ID to restock: ").toUpperCase();
        int qty = readIntInput("Enter restock units: ", 1, 10000);
        try {
            manager.restockProduct(id, qty);
            Product p = manager.getProductById(id);
            System.out.println(ConsoleColors.green("[SUCCESS] Restocked +" + qty + " " + p.getUnit() + ". New Stock: " + p.getStock()));
        } catch (ProductNotFoundException e) {
            System.out.println(ConsoleColors.red("[NOT FOUND] " + e.getMessage()));
        } catch (InvalidQuantityException e) {
            System.out.println(ConsoleColors.red("[INVALID QTY] " + e.getMessage()));
        }
    }

    private void handleAddBusinessOutletOrProduct() {
        System.out.println("\n1. Add New Business   2. Add New Outlet   3. Add New Product to Outlet");
        int sub = readIntInput("Select (1 - 3): ", 1, 3);
        if (sub == 1) {
            String bizId = readStringInput("Business ID (e.g. BIZ-BAKERY): ").toUpperCase();
            String name = readStringInput("Business Name: ");
            String type = readStringInput("Business Type (Grocery/Clothing/Electronics/Pharmacy/Bakery/Custom): ");
            String owner = readStringInput("Owner Name: ");
            manager.registerBusiness(new Business(bizId, name, type, owner));
            System.out.println(ConsoleColors.green("[SUCCESS] Business registered: " + name));
        } else if (sub == 2) {
            String bizId = readStringInput("Parent Business ID: ").toUpperCase();
            if (manager.getBusiness(bizId) == null) {
                System.out.println(ConsoleColors.red("Business ID not found."));
                return;
            }
            String outCode = readStringInput("New Outlet Code (e.g. FM-WEST): ").toUpperCase();
            String outName = readStringInput("Outlet Name: ");
            String loc = readStringInput("Location: ");
            manager.registerOutlet(new Outlet(outCode, bizId, outName, loc));
            System.out.println(ConsoleColors.green("[SUCCESS] Outlet registered under " + bizId));
        } else {
            String outCode = readStringInput("Target Outlet Code: ").toUpperCase();
            Outlet outlet = manager.getOutlet(outCode);
            if (outlet == null) {
                System.out.println(ConsoleColors.red("Outlet '" + outCode + "' does not exist."));
                return;
            }
            String id = readStringInput("Outlet Entry ID (e.g. FMW-MILK1L): ").toUpperCase();
            String productCode = readStringInput("Shared Product ID (e.g. MILK1L): ").toUpperCase();
            String name = readStringInput("Product Name: ");
            String category = readStringInput("Category: ");
            String unit = readStringInput("Unit (pcs/pack/kg/box): ");
            double price = readDoubleInput("Unit Price (INR): ", 0.01, 500000.0);
            int stock = readIntInput("Initial Stock: ", 0, 50000);
            String isPerish = readStringInput("Perishable? (Y/N): ").toUpperCase();
            Product p;
            if (isPerish.startsWith("Y")) {
                int shelf = readIntInput("Shelf life (days): ", 1, 365);
                p = new PerishableProduct(id, productCode, name, price, stock, category, unit, "", shelf, null);
            } else {
                int war = readIntInput("Warranty (months): ", 0, 120);
                p = new NonPerishableProduct(id, productCode, name, price, stock, category, unit, "", war, null);
            }
            try {
                manager.addProduct(outCode, p);
                System.out.println(ConsoleColors.green("[SUCCESS] Added product: " + p.toString()));
            } catch (ProductNotFoundException e) {
                System.out.println(ConsoleColors.red(e.getMessage()));
            }
        }
    }

    private void handlePredictStockouts() {
        System.out.println("\n" + ConsoleColors.cyan("================================================================================"));
        System.out.println(ConsoleColors.bold("             DEMAND FORECASTING & STOCKOUT EXHAUSTION TIMELINES                 "));
        System.out.println(ConsoleColors.cyan("================================================================================"));
        System.out.printf("  %-10s | %-8s | %-24s | %-6s | %-8s | %-8s | %-10s%n",
                "ID", "Outlet", "Name", "Stock", "Base Avg", "Adj Avg", "Days Left");
        System.out.println("  --------------------------------------------------------------------------------");

        DemandPredictor predictor = manager.getDemandPredictor();
        for (Product p : manager.getAlphabeticalCatalog().values()) {
            double baseAvg = p.calculateBaselineDailySales();
            double adjAvg = predictor.calculateAverageDailySales(p);
            int daysLeft = predictor.estimateDaysUntilStockout(p);
            UrgencyLevel lvl = predictor.determineUrgency(daysLeft);
            String daysStr = (daysLeft >= 999) ? "No Sales" : (daysLeft + "d [" + lvl.getLabel() + "]");

            System.out.printf("  %-10s | %-8s | %-24s | %-6d | %-8.2f | %-8.2f | %s%n",
                    p.getId(), p.getOutletCode(), p.getName(), p.getStock(), baseAvg, adjAvg, daysStr);
        }
    }

    private void handleReorderSuggestions() {
        System.out.println("\n" + ConsoleColors.cyan("================================================================================"));
        System.out.println(ConsoleColors.bold("                 RESTOCK SUGGESTIONS & CALCULATION STEPS                        "));
        System.out.println(ConsoleColors.cyan("================================================================================"));
        PriorityQueue<ReorderSuggestion> pq = manager.generateUrgencyQueue();
        while (!pq.isEmpty()) {
            ReorderSuggestion sug = pq.poll();
            if (sug.getSuggestedQuantity() > 0) {
                System.out.println(ConsoleColors.yellow(">>> [" + sug.getOutletCode() + "] " + sug.getProduct().getName() + " (" + sug.getUrgency().getLabel() + ")"));
                System.out.println("    " + sug.getReason());
                System.out.println("    Steps: " + sug.getCalculationSteps());
            }
        }
    }

    private void handleUrgencyRankingPriorityQueue() {
        System.out.println("\n" + ConsoleColors.bold("=== PRIORITY QUEUE MIN-HEAP URGENCY RANKING ==="));
        PriorityQueue<ReorderSuggestion> pq = manager.generateUrgencyQueue();
        int rank = 1;
        while (!pq.isEmpty()) {
            ReorderSuggestion item = pq.poll();
            String col = item.getUrgency() == UrgencyLevel.CRITICAL ? ConsoleColors.BOLD_RED
                    : (item.getUrgency() == UrgencyLevel.WARNING ? ConsoleColors.BOLD_YELLOW : ConsoleColors.GREEN);
            System.out.printf("  #%-2d | %s%n", rank++, ConsoleColors.colorize(item.toString(), col));
        }
    }

    private void handleSmartStockTransfers() {
        System.out.println("\n" + ConsoleColors.cyan("=== SMART INTER-OUTLET STOCK TRANSFERS ==="));
        List<TransferRecommendation> recs = manager.generateTransferRecommendations("ALL", "ALL");
        if (recs.isEmpty()) {
            System.out.println("  No excess-to-deficit transfers needed across outlets right now.");
        } else {
            for (int i = 0; i < recs.size(); i++) {
                TransferRecommendation r = recs.get(i);
                System.out.printf("  %d. [%s] %s (%s) -> %s | Product ID: %s | Qty: %d %s | Dest Days: %dd -> %dd%n",
                        i + 1, r.getBusiness().getName(),
                        r.getSourceOutlet().getName(), r.getSourceProduct().getId(),
                        r.getDestOutlet().getName(), r.getSourceProduct().getProductCode(),
                        r.getRecommendedQuantity(), r.getSourceProduct().getUnit(),
                        r.getDestDaysBefore(), r.getDestDaysAfter());
                System.out.println("     Reason: " + r.getReason());
            }
            String ans = readStringInput("\nExecute recommendation #1? (Y/N): ").toUpperCase();
            if (ans.startsWith("Y")) {
                TransferRecommendation top = recs.get(0);
                try {
                    StockTransfer st = manager.executeStockTransfer(
                            top.getSourceProduct().getId(),
                            top.getDestProduct().getId(),
                            top.getRecommendedQuantity(),
                            top.getReason());
                    System.out.println(ConsoleColors.green("[TRANSFER COMPLETE] " + st.toString()));
                } catch (Exception ex) {
                    System.out.println(ConsoleColors.red("[TRANSFER FAILED] " + ex.getMessage()));
                }
            }
        }
    }

    private void handleReportsMenu() {
        System.out.println("\n1. Top Sellers (Stream API)  2. Slow Movers  3. Zero-Sales Items  4. Critical (Stream)  5. 14-Day Sales Table");
        int sub = readIntInput("Select (1 - 5): ", 1, 5);
        if (sub == 1) {
            int rank = 1;
            for (Product p : manager.getTopSellingProducts(10, "ALL", "ALL")) {
                System.out.printf("  #%-2d [%s @%s] %-25s Total Sold: %d%n", rank++, p.getId(), p.getOutletCode(), p.getName(), p.getTotalUnitsSold());
            }
        } else if (sub == 2) {
            int rank = 1;
            for (Product p : manager.getSlowMoversReport()) {
                System.out.printf("  #%-2d [%s @%s] %-25s Avg Daily Sales: %.2f/d | Stock: %d%n", rank++, p.getId(), p.getOutletCode(), p.getName(), p.averageDailySales(), p.getStock());
            }
        } else if (sub == 3) {
            for (Product p : manager.getDeadStockReport()) {
                System.out.printf("  [%s @%s] %-25s Stock: %d | Stock Value: INR %.2f%n", p.getId(), p.getOutletCode(), p.getName(), p.getStock(), p.getStock() * p.getPrice());
            }
        } else if (sub == 4) {
            for (Product p : manager.getCriticalProductsStream("ALL", "ALL")) {
                System.out.printf("  CRITICAL [%s @%s] %-25s Days Left: %dd%n", p.getId(), p.getOutletCode(), p.getName(), p.daysUntilStockout());
            }
        } else {
            Map<String, Outlet> outMap = manager.getOutlets();
            int[][] matrix = manager.getDemandPredictor().buildOutletSalesMatrix(outMap, 14);
            int[] rowTotals = manager.getDemandPredictor().calculateOutletTotals(matrix);
            int idx = 0;
            for (Outlet o : outMap.values()) {
                System.out.printf("  %-20s | 14-Day Units: %d%n", o.getName(), rowTotals[idx++]);
            }
        }
    }

    private void handleUndoLastSale() {
        try {
            SaleTransaction reverted = manager.undoLastSale();
            System.out.println(ConsoleColors.green("[UNDO SUCCESS] Reverted: " + reverted.toString()));
        } catch (Exception e) {
            System.out.println(ConsoleColors.red("[UNDO FAILED] " + e.getMessage()));
        }
    }

    private void handleLiveSimulationMode() {
        System.out.println("\nStarting live multi-outlet demand simulation thread (6 seconds)...");
        SimulationService sim = new SimulationService(manager);
        Thread t = new Thread(sim, "StockHomeConsoleSimThread");
        t.start();
        try {
            Thread.sleep(6000);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        sim.stopSimulation();
        t.interrupt();
        try {
            t.join(1500);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
        System.out.printf("Simulation finished: %d ticks | %d sales | %d stockouts%n",
                sim.getSimulationTicks(), sim.getSuccessfulPurchases(), sim.getOutOfStockIncidents());
    }

    private void handleNextDay() {
        manager.nextDay();
        System.out.println(ConsoleColors.green("Day closed across all businesses and outlets. 14-day histories rolled."));
    }

    private int readIntInput(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            if (!scanner.hasNextLine()) return max;
            try {
                int val = Integer.parseInt(scanner.nextLine().trim());
                if (val >= min && val <= max) return val;
            } catch (NumberFormatException ignored) {
            }
            System.out.println(ConsoleColors.red("Enter a whole number between " + min + " and " + max + "."));
        }
    }

    private double readDoubleInput(String prompt, double min, double max) {
        while (true) {
            System.out.print(prompt);
            if (!scanner.hasNextLine()) return min;
            try {
                double val = Double.parseDouble(scanner.nextLine().trim());
                if (val >= min && val <= max) return val;
            } catch (NumberFormatException ignored) {
            }
            System.out.println(ConsoleColors.red("Enter a decimal value between " + min + " and " + max + "."));
        }
    }

    private String readStringInput(String prompt) {
        while (true) {
            System.out.print(prompt);
            if (!scanner.hasNextLine()) return "";
            String s = scanner.nextLine().trim();
            if (!s.isEmpty()) return s;
            System.out.println(ConsoleColors.red("Input cannot be blank."));
        }
    }

    private void pauseForEnter() {
        System.out.print(ConsoleColors.yellow("\nPress [ENTER] to continue..."));
        if (scanner.hasNextLine()) scanner.nextLine();
    }
}
