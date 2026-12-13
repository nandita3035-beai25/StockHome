# StockHome — Multi-Business & Multi-Outlet Smart Inventory Demand Predictor

A complete retail inventory management and demand forecasting system built for **Programming in Java** (Chitkara University · 25CSE0202). StockHome enables an owner to operate multiple distinct businesses across multiple outlets, predict stockouts from rolling 14-day sales histories, rank urgent reorders, and balance surplus inventory across outlets via Smart Stock Transfers.

---

## Key Features

### 1. Multi-Business & Multi-Outlet Architecture
- **Portfolio Hierarchy:** Manage multiple businesses (`FreshMart Grocery`, `UrbanWear Clothing`, `TechHub Electronics`, or custom domains) where each `Business` owns one or more `Outlet` locations with isolated stock ledgers.
- **Global Business & Outlet Scoping:** Filter dashboards, catalogs, reorder queues, transfers, and reports dynamically by Business or specific Outlet.

### 2. Demand Forecasting & Urgency Ranking
- **Simple Average Daily Sales:**
  $$\text{Average Daily Sales} = \left(\frac{\sum \text{salesHistory}}{\text{recordedDays}}\right) \times \text{demandMultiplier}$$
- **Stockout Estimation:** `floor(Stock / Average Daily Sales)` (handles `0` stock as `0` days and `0` sales / empty history safely as `999` days).
- **Polymorphic Delivery Time & Safety Buffer:**
  - `PerishableProduct`: `2` days delivery time, `ceil(Avg Daily Sales * 1.5)` safety stock.
  - `NonPerishableProduct`: `5` days delivery time, `ceil(Avg Daily Sales * 3.0)` safety stock.
- **Reorder Level & Suggested Restock:** `Reorder Level = (Average Daily Sales * Delivery Time) + Safety Stock`, `Target Stock = Reorder Level + (Average Daily Sales * 7)`, `Restock Qty = max(0, ceil(Target Stock - Stock))`, suggested whenever stock is below the Reorder Level or only 5 days or fewer are left, so a restocked item returns to SAFE.
- **PriorityQueue Urgency Ranking:** Min-heap sorting items into **CRITICAL** (`<= 2d`), **WARNING** (`<= 5d`), and **SAFE** (`> 5d`).

### 3. Smart Inter-Outlet Stock Transfers
- Automatically detects sibling outlets of the **same business** carrying the **same Product ID & unit** where one outlet holds extra stock above its Reorder Level and another is low/critical.
- Validates compatibility, protects the sender's Reorder Level buffer, and preserves total stock across outlets.

### 4. Redesigned Phase 3 Web Studio (`webapp/`)
- **Architectural Homepage:** 3D-inspired isometric inventory ecosystem SVG with interactive outlet cards, pathways, moving inventory packages, and scroll animations (`#29483D`, `#829D89`, `#C9AA75`, `#C26B4D`, `#6F9AB8`, `#8E7FA8`, `#D9A74A`, `#F5F3EC`, `Manrope` & `Inter`).
- **4-Step Business Onboarding:** Create custom businesses across 9 supported types (`Grocery`, `Clothing`, `Electronics`, `Pharmacy`, `Bakery`, `Cosmetics`, `Stationery`, `Furniture`, `Custom`) with multiple outlets and starter product templates, stored separately from **Live Demo** data in `localStorage`.
- **7 Workspace Sections:** `Overview`, `Businesses & Outlets` (tabbed Businesses + Outlets), `Inventory & Sales` (tabbed Product CRUD + POS Sales & LIFO Undo + Next Day), `Demand Predictor` (standalone page with 14-day stock forecast, daily sales bars & demand surge presets), `Restock & Transfers` (tabbed Priority Queue + Smart Stock Transfers with animated route simulation), `Reports & Analytics` (revenue bar chart, top sellers, slow/zero-sales products & CSV export), and `Settings`.

> **Important Distinction & Architecture:** The browser application in `webapp/` runs 100% client-side in your browser using isolated `localStorage` stores (`Live Demo` vs. `My Businesses`). The Java Swing/Console application in `src/com/mall/` runs locally on the JVM (`run.bat`) with `PriorityQueue`, Stream API reports, `SimulationService` multithreading (`wait()`/`notifyAll()`), and optional MySQL 8.0+ persistence via JDBC (`DatabaseConnection`, `InventoryRepository`, `schema.sql`).

---

## Project Structure

```text
StockHome/
├── src/com/mall/
│   ├── Main.java                     # CLI/GUI router (--gui, --no-ansi, --no-anim, --event)
│   ├── exceptions/                   # OutOfStockException, InvalidQuantityException, ProductNotFoundException
│   ├── model/                        # Business, Outlet, Product, PerishableProduct, NonPerishableProduct,
│   │                                 # Predictable, ReorderSuggestion, SaleTransaction, StockTransfer,
│   │                                 # TransferRecommendation, UrgencyLevel
│   ├── service/                      # InventoryManager, DemandPredictor, SimulationService,
│   │                                 # DatabaseConnection, InventoryRepository
│   ├── ui/                           # MenuController, OutletNetworkRenderer, ConsoleColors, ConsoleAnimation
│   │   └── gui/                      # Basic Swing GUI (GuiMain, MainFrame, SidebarPanel, DashboardPanel,
│   │                                 # BusinessNetworkPanel, ProductsPanel, ReorderPanel, ReportsPanel,
│   │                                 # SimulationPanel, ImportExportPanel, HelpPanel, InventoryDialogs, Theme)
│   └── util/                         # DataSeeder, SelfCheck (14 automated verification checks)
├── lib/
│   └── mysql-connector-j-8.0.33.jar    # Bundled MySQL 8.0 JDBC driver
├── webapp/                           # Phase 3 Redesigned Web Studio (index.html, style.css, app.js)
├── schema.sql                        # MySQL 8.0+ relational schema (6 tables with foreign keys)
├── db.properties.example             # Sample local JDBC config (copy to db.properties)
├── compile.bat                       # Compile all Java sources with lib\*
├── run.bat / run.sh                  # Compile & launch GUI / --console / --check
├── open_webapp.bat / open_webapp.sh  # Launch local browser web studio
├── VIVA_GUIDE.md                     # Beginner-friendly walkthrough & expected viva Q&A
├── CHO_MAPPING.md                    # Java syllabus concepts mapped to actual classes & methods
└── README.md
```

---

## Execution Commands

### 1. Compile the Java Project (Java 8+)
```powershell
compile.bat
# Equivalent manual command:
# javac -cp "lib\*" -d bin src\com\mall\*.java src\com\mall\exceptions\*.java src\com\mall\model\*.java src\com\mall\service\*.java src\com\mall\ui\*.java src\com\mall\ui\gui\*.java src\com\mall\util\*.java
```
*(Or simply use `./run.sh` on macOS/Linux.)*

### 2. Run Automated Self-Verification (`SelfCheck`)
```powershell
run.bat --check
# Or directly:
# java -cp "bin;lib\*" com.mall.util.SelfCheck
```
Runs 14 checks covering business/outlet CRUD, Average Daily Sales + multiplier, stockout edge cases, Reorder Level calculation, `PriorityQueue` urgency ranking, smart stock transfers & guardrails, LIFO undo stack, 14-day history rollover, Java 8 Streams, `SimulationService` `wait()`/`notifyAll()`, CSV File I/O, polymorphism/exceptions, and live JDBC save/load round-trip (gracefully falling back when unconfigured).

### 3. Launch Desktop Swing GUI or Console CLI
```powershell
# Desktop Swing GUI (default)
run.bat

# Terminal Console Interface
run.bat --console

# Console with custom flags
java -cp "bin;lib\*" com.mall.Main --no-ansi --no-anim --event 1.3
```

### 4. Open the Redesigned Web Studio
Open `webapp/index.html` directly in a browser, run `open_webapp.bat`, or serve locally:
```powershell
jwebserver -p 8765 -d webapp
```

---

## Database Setup (MySQL 8.0+ JDBC Persistence)

StockHome bundles `lib\mysql-connector-j-8.0.33.jar` and runs out-of-the-box in **offline in-memory seeded mode** when no database credentials are configured. To enable live MySQL persistence across application restarts:
1. Ensure MySQL 8.0+ is running and create the database tables:
   ```powershell
   mysql -u root -p < schema.sql
   ```
   *(Creates `stockhome_db` with `businesses`, `outlets`, `products`, `sales_history`, `sale_transactions`, and `stock_transfers`.)*
2. Copy `db.properties.example` to `db.properties` in the project root (ignored by Git via `.gitignore`) and enter your local MySQL username/password:
   ```properties
   db.url=jdbc:mysql://localhost:3306/stockhome_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
   db.user=root
   db.password=YOUR_LOCAL_MYSQL_PASSWORD
   ```
   *(Alternatively, set environment variables `DB_URL`, `DB_USER`, and `DB_PASSWORD`.)*
3. Verify connectivity with `run.bat --check` (`testDatabaseConnectionSafeFallback` runs a live `saveToDatabase()` -> `loadFromDatabase()` round-trip check once connected) and launch `run.bat`. On first startup against an empty schema, StockHome automatically seeds starter records and persists every subsequent sale, restock, transfer, and day close in MySQL.

---

## Verification Scope & Known Limitations

- **Verified:** Java compilation via `compile.bat` with `lib\mysql-connector-j-8.0.33.jar`; all 14 `SelfCheck` automated tests pass via `run.bat --check` (`driverLoaded=true`, safe offline fallback verified); redesigned web studio verified in headless Chrome across desktop (`1440x900`) and mobile (`390x844`) with 0 console errors across all 7 workspace sections, sub-tabs, and 4-step onboarding.
- **Database Persistence Requirement:** `DatabaseConnection` (`com.mysql.cj.jdbc.Driver`) and `InventoryRepository` (`saveToDatabase`, `loadFromDatabase`, `upsertBusiness`, `upsertOutlet`, `upsertProduct`, atomic sales/transfer transactions) compile cleanly and include live round-trip checks in `SelfCheck`; live persistence against a running MySQL server requires creating your local `db.properties` with your MySQL root password and importing `schema.sql`.
- **Desktop Swing GUI & Console:** Compiled cleanly with MySQL Connector/J on the classpath; interactive Swing windows should be launched locally via `run.bat` during your viva demonstration.
