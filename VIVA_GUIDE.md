# StockHome — Viva & Walkthrough Guide

A clear, beginner-friendly guide to explaining **StockHome** (Multi-Business and Multi-Outlet Smart Inventory Demand Predictor) during project demonstrations and viva exams.

---

## 1. Elevator Pitch (30-Second Overview)

> "StockHome is a multi-business and multi-outlet smart inventory demand predictor. A single owner can manage multiple retail businesses (such as **FreshMart Grocery**, **UrbanWear Clothing**, and **TechHub Electronics**) across multiple physical outlets. Instead of waiting until shelves go empty, StockHome calculates each product's Average Daily Sales, estimates how many days of stock remain, ranks urgent reorders in a min-heap `PriorityQueue`, and recommends **Smart Stock Transfers** between outlets of the same business before buying new stock from suppliers."

---

## 2. How the 5 Mandatory Project Requirements Work

1. **Stock and Sales Records**
   - Each `Outlet` maintains its own `Map<String, Product>` so the same Product ID (e.g., `MILK1L`) can have different stock levels and daily sales rates at `FM-NORTH` vs. `FM-CENT`.
   - Daily sales during an active shift accumulate in `product.todaysSales` while `stock` is deducted immediately.
   - Calling **Next Day (`closeDay()`)** appends `todaysSales` into the rolling 14-day `salesHistory` list (trimming oldest days past 14) and resets `todaysSales` to `0`.
   - Mistakes can be reversed using the **LIFO Undo Stack (`ArrayDeque<SaleTransaction>`)**, capped at 20 operations.

2. **Average Daily Sales**
   - Implemented in `DemandPredictor.calculateAverageDailySales(Product)` and `Product.calculateAverageDailySales()`:
     $$\text{Average Daily Sales} = \left(\frac{\sum \text{salesHistory}}{\text{number of recorded days}}\right) \times \text{demandMultiplier}$$
   - If `salesHistory` is empty (new product), Average Daily Sales safely returns `0.0` instead of dividing by zero.
   - The `demandMultiplier` (default `1.0x`, adjustable via slider or `--event`) models weekend or festival rush.

3. **Stockout Estimation**
   - Implemented in `DemandPredictor.estimateDaysUntilStockout(Product)`:
     $$\text{Days Left} = \left\lfloor \frac{\text{Current Stock}}{\text{Average Daily Sales}} \right\rfloor$$
   - Edge cases:
     - `stock <= 0` returns `0` days (already out of stock).
     - `Average Daily Sales <= 0.0001` (zero sales or empty history) returns `999` (no active sales).

4. **Restock Suggestions & Reorder Level**
   - Implemented in `DemandPredictor.evaluateReorder(Product, ...)` using polymorphic parameters from `Product` subclasses:
     - **Perishable (`PerishableProduct`):** `deliveryDays = 2` days, `safetyStock = ceil(Avg Daily Sales * 1.5)` (smaller buffer to prevent spoilage).
     - **Non-Perishable (`NonPerishableProduct`):** `deliveryDays = 5` days, `safetyStock = ceil(Avg Daily Sales * 3.0)` (larger buffer for slower supplier delivery).
   - Formula:
     $$\text{Reorder Level} = (\text{Average Daily Sales} \times \text{Delivery Time}) + \text{Safety Stock}$$
     $$\text{Target Stock} = \text{Reorder Level} + (\text{Average Daily Sales} \times 7)$$
     $$\text{Suggested Restock} = \max(0, \lceil \text{Target Stock} - \text{Current Stock} \rceil)$$
   - A restock is suggested when stock is below the Reorder Level **or** only 5 days or fewer are left (WARNING/CRITICAL), so urgency and restock never disagree.
   - The extra 7 days of sales (`DemandPredictor.COVER_DAYS`) mean a restocked item lands back at SAFE instead of sitting on the Reorder Level and triggering again after the next sale.

5. **Urgency Ranking**
   - `UrgencyLevel` classifies items into three tiers:
     - **CRITICAL** (`priorityRank = 1`): `daysLeft <= 2`
     - **WARNING** (`priorityRank = 2`): `daysLeft <= 5`
     - **SAFE** (`priorityRank = 3`): `daysLeft > 5`
   - `InventoryManager.generateUrgencyQueue()` inserts all `ReorderSuggestion` objects into a `PriorityQueue<ReorderSuggestion>` whose `compareTo` sorts by urgency rank first, then fewest `daysUntilStockout`, then highest `suggestedQuantity`.

---

## 3. Distinctive Multi-Outlet Feature: Smart Stock Transfers

Before placing a supplier order, `InventoryManager.generateTransferRecommendations(...)` checks outlets belonging to the **same business** carrying the **same Product ID and compatible unit**:
- If Destination Outlet is below Reorder Level (or `<= 5` days left) and Source Outlet holds stock above `max(5, ceil(sourceReorderLevel))`, it computes:
  $$\text{recommendedQty} = \min(\text{sourceExcess}, \text{destNeeded})$$
- Executing `executeStockTransfer(...)` validates:
  1. Source and destination outlets are different and belong to the **same `businessId`**.
  2. Both Product IDs and units match (`MILK1L` / `pack`).
  3. Deducting the transfer leaves the source outlet at or above its Reorder Level.
  4. Total inventory across both outlets is strictly conserved (`sourceBefore + destBefore == sourceAfter + destAfter`).

---

## 4. Architecture Comparison: Java Backend vs. Browser Studio

| Aspect | Java Application (`src/com/mall/`) | Browser Studio (`webapp/`) |
| :--- | :--- | :--- |
| **Runtime** | Local JVM (Java 8+), Swing GUI & Console CLI | Client-side HTML/CSS/ES6 JS in browser |
| **Persistence** | Optional MySQL 8.0+ via JDBC (`InventoryRepository`) with offline in-memory fallback | Browser `localStorage` with isolated `Live Demo` and `My Businesses` stores |
| **Simulation** | Background thread (`SimulationService`) using `wait()` / `notifyAll()` | Interactive Demand Surge slider, Next Day rollover & Sales recording |
| **Shared Core** | Identical Average Daily Sales, Stockout Days, Reorder Level, Urgency Tiers, Undo & Transfer rules | Mirrors exact Java formulas transparently in UI |

*Note for viva:* The web studio runs standalone in the browser for quick interactive demos and onboarding; it does not connect directly to the local MySQL JDBC database.

---

## 5. Expected Viva Questions & Crisp Answers

**Q1. Why is `Product` an `abstract` class instead of a regular class?**  
Because every product shares common fields (`id`, `productCode`, `stock`, `price`, `salesHistory`), yet **Perishable** and **Non-Perishable** items have different delivery times (`2d` vs `5d`) and safety buffers (`1.5x` vs `3.0x`). Making `calculateDeliveryTimeDays()`, `calculateSafetyStock()`, and `isReorderNeeded()` abstract enforces that every subclass defines its own domain rule.

**Q2. Why did you use `PriorityQueue` for reorder suggestions instead of sorting an `ArrayList`?**  
`PriorityQueue` implements a binary min-heap where the most urgent item (lowest `priorityRank` and fewest days remaining) is always accessible at the head (`peek()`/`poll()`) in $O(1)$ / $O(\log n)$ time, matching real-time alert queues.

**Q3. How do you prevent race conditions when the simulation thread and Swing UI update stock at the same time?**  
Critical state mutations in `Product`, `Outlet`, `Business`, and `InventoryManager` (`recordSale`, `restockProduct`, `undoLastSale`, `executeStockTransfer`) are marked `synchronized`. GUI updates triggered by the background `SimulationService` thread (`onTick` `Runnable`) are safely dispatched onto Swing's Event Dispatch Thread via `SwingUtilities.invokeLater(...)` inside `MainFrame.refreshAllPanels()`.

**Q4. How does Pause and Resume work in `SimulationService` without wasting CPU cycles?**  
`SimulationService` uses a `synchronized` block with `while (paused && running) { wait(); }` so the thread suspends cleanly, and `resumeSimulation()` / `stopSimulation()` call `notifyAll()` to wake it immediately.

**Q5. What happens if MySQL credentials are not configured yet?**  
`DatabaseConnection.isDriverAvailable()` confirms whether `com.mysql.cj.jdbc.Driver` from `lib/mysql-connector-j-8.0.33.jar` is loaded, and `getConnection()` checks `db.properties` / environment variables before connecting. `Main` and `GuiMain` catch connection errors gracefully and fall back to `DataSeeder.seedDemoData(inventoryManager)` so the app remains 100% functional offline. When MySQL is connected on an empty database, startup automatically saves the starter records via `InventoryRepository.saveToDatabase()`, and every new business, outlet, product, sale, restock, and stock transfer updates MySQL via `PreparedStatement` methods (`upsertBusiness`, `upsertOutlet`, `upsertProduct`, `recordSaleTransactional`, `recordTransferTransactional`).

**Q6. How do you ensure a Smart Stock Transfer never creates a stockout at the sending outlet?**  
`InventoryManager.executeStockTransfer` calculates the source outlet's `srcFloor = ceil(calculateReorderLevel(srcProd))` and rejects the transfer with an `IllegalArgumentException` if `srcProd.getStock() - quantity < srcFloor`.

**Q7. Why are `todaysSales` and `salesHistory` stored separately?**  
During a business day, multiple customer transactions occur. Keeping `todaysSales` separate prevents incomplete intra-day counts from skewing the 14-day daily average until the manager explicitly closes the day (`closeDay()`).

**Q8. How does the redesigned web frontend separate user-created businesses from demo data?**  
`webapp/app.js` maintains two separate `localStorage` keys: `stockhome_demo_store_v3` (Live Demo with FreshMart, UrbanWear, and TechHub) and `stockhome_custom_store_v3` (My Businesses created via the onboarding wizard). Switching modes in the topbar never mixes the two datasets.

---

## 6. Quick 3–5 Minute Viva Demo Script

1. **Homepage (`0:30`):** Point to the 3D inventory network (`FreshMart`, `UrbanWear`, `TechHub`) and click **Explore Live Demo** (or run the **4-Step Business Onboarding** wizard).
2. **Overview & Businesses & Outlets (`1:00`):** Switch scope between **All Businesses** and a single outlet (`FM-NORTH`) to show how KPI cards and charts recalculate dynamically.
3. **Demand Predictor Flagship (`1:00`):** Inspect `MILK1L (FM-NORTH)`, drag the **Demand Surge Multiplier** to **Weekend Rush (1.35x)** or **Festival Surge (1.75x)**, and walk through the 6 step-by-step formulas alongside the depletion chart.
4. **Restock & Transfers (`1:00`):** Open **Restock & Transfers &rarr; Smart Stock Transfers**, inspect `FM-CENT` &rarr; `FM-NORTH`, execute a transfer, and verify total stock is preserved.
5. **Java + MySQL Backend Proof (`1:00`):** Run `run.bat --check` (`14 PASSED`) and show `InventoryRepository` + `DemandPredictor` + `SimulationService` (`wait()`/`notifyAll()`).
