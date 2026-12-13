# StockHome — Multi-Business & Multi-Outlet Smart Inventory Demand Predictor

A complete retail inventory management and demand forecasting system built for **Programming in Java** (Chitkara University · 25CSE0202). StockHome enables an owner to operate multiple distinct businesses across multiple outlets, predict stockouts from rolling 14-day sales histories, rank urgent reorders, and balance surplus inventory across outlets via Smart Stock Transfers.

---

## Key Features

### 1. Multi-Business & Multi-Outlet Architecture
- **Portfolio Hierarchy:** Manage multiple businesses (`FreshMart Grocery`, `UrbanWear Clothing`, `TechHub Electronics`, or custom domains) where each `Business` owns one or more `Outlet` locations with isolated stock ledgers.
- **Global Business & Outlet Scoping:** Filter dashboards, catalogs, reorder queues, transfers, and reports dynamically by Business or specific Outlet.

### 2. Demand Forecasting & Urgency Ranking
- **Simple Average Daily Sales (ADS):**
  $$\text{ADS} = \left(\frac{\sum \text{salesHistory}}{\text{recordedDays}}\right) \times \text{demandMultiplier}$$
- **Stockout Estimation:** `floor(Stock / ADS)` (handles `0` stock as `0` days and `0` demand / empty history safely as `999` days).
- **Polymorphic Lead Time & Safety Buffer:**
  - `PerishableProduct`: `2` days lead time, `ceil(ADS * 1.5)` safety stock.
  - `NonPerishableProduct`: `5` days lead time, `ceil(ADS * 3.0)` safety stock.
- **Reorder Point (ROP) & Suggested Order:** `ROP = (ADS * LeadTime) + SafetyStock`, `Order = max(0, ceil(ROP - Stock))`.
- **PriorityQueue Urgency Ranking:** Min-heap sorting items into **CRITICAL** (`<= 2d`), **WARNING** (`<= 5d`), and **SAFE** (`> 5d`).

### 3. Smart Inter-Outlet Stock Transfers
- Automatically detects sibling outlets of the **same business** carrying the **same SKU & unit** where one outlet holds excess stock above its ROP safety floor and another is low/critical.
- Validates compatibility, protects the sender's ROP safety floor, and conserves total stock across outlets.

### 4. Redesigned Phase 3 Web Studio (`webapp/`)
- **Architectural Homepage:** 3D-inspired isometric inventory ecosystem SVG with interactive outlet cards, pathways, moving inventory packages, and scroll animations (`#29483D`, `#829D89`, `#DDE6DB`, `#F5F3EC`, `#C9AA75`, `Manrope` & `Inter`).
- **4-Step Business Onboarding:** Create custom businesses and multiple outlets with starter SKU templates, stored separately from **Live Demo** data in `localStorage`.
- **7 Workspace Sections:** `Overview`, `Businesses & Outlets` (tabbed Businesses + Outlets), `Inventory & Sales` (tabbed SKU CRUD + POS Sales & LIFO Undo + Next Day), `Demand Predictor` (standalone page with depletion curve & demand surge slider), `Stock Replenishment` (tabbed Urgency Reorder Queue + Smart Stock Transfers with animated route simulation), `Reports & Analytics` (CSV export), and `Settings`.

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
│   │   └── gui/                      # Swing GUI (GuiMain, MainFrame, GuiMediator, DashboardPanel,
│   │                                 # BusinessNetworkPanel, ProductsPanel, ReorderPanel, ReportsPanel,
│   │                                 # SimulationPanel, ImportExportPanel, InventoryDialogs, Theme, etc.)
│   └── util/                         # DataSeeder, SelfCheck (14 automated verification checks)
├── webapp/                           # Phase 3 Redesigned Web Studio (index.html, style.css, app.js)
├── schema.sql                        # MySQL 8.0+ relational schema (6 tables with foreign keys)
├── run.bat / run.sh                  # Compile & launch scripts for Windows / Linux-macOS
├── open_webapp.bat / open_webapp.sh  # Launch local browser web studio
├── VIVA_GUIDE.md                     # Beginner-friendly walkthrough & expected viva Q&A
├── CHO_MAPPING.md                    # Java syllabus concepts mapped to actual classes & methods
└── README.md
```

---

## Execution Commands

### 1. Compile the Java Project (Java 8+)
```powershell
mkdir bin -Force
javac -d bin src\com\mall\*.java src\com\mall\exceptions\*.java src\com\mall\model\*.java src\com\mall\service\*.java src\com\mall\ui\*.java src\com\mall\ui\gui\*.java src\com\mall\util\*.java
```
*(Or simply run `run.bat` on Windows / `./run.sh` on macOS/Linux.)*

### 2. Run Automated Self-Verification (`SelfCheck`)
```powershell
java -cp bin com.mall.util.SelfCheck
```
Runs 14 checks covering business/outlet CRUD, ADS + multiplier, stockout edge cases, ROP calculation, `PriorityQueue` urgency ranking, smart stock transfers & guardrails, LIFO undo stack, 14-day history rollover, Java 8 Streams, `SimulationService` `wait()`/`notifyAll()`, CSV File I/O, polymorphism/exceptions, and JDBC offline fallback.

### 3. Launch Desktop Swing GUI or Console CLI
```powershell
# Desktop Swing GUI
java -cp "bin;lib\*" com.mall.Main --gui

# Terminal Console Interface (with optional flags)
java -cp "bin;lib\*" com.mall.Main
java -cp "bin;lib\*" com.mall.Main --no-ansi --no-anim --event 1.3
```

### 4. Open the Redesigned Web Studio
Open `webapp/index.html` directly in a browser, run `open_webapp.bat`, or serve locally:
```powershell
jwebserver -p 8765 -d webapp
```

---

## Database Setup (Optional MySQL 8.0+ JDBC)

StockHome runs out-of-the-box in **in-memory seeded mode** without any database required. To enable MySQL persistence:
1. Run `schema.sql` in MySQL 8.0+ to create `stockhome_db` (`businesses`, `outlets`, `products`, `sales_history`, `sale_transactions`, `stock_transfers`).
2. Place the MySQL Connector/J `.jar` inside `lib/`.
3. Provide credentials via environment variables (`DB_URL`, `DB_USER`, `DB_PASSWORD`) or a local `db.properties` file (`db.url`, `db.user`, `db.password`).

---

## Verification Scope & Known Limitations

- **Verified:** Java compilation on JDK 26; all 14 `SelfCheck` automated tests pass; redesigned web studio inspected in live browser across desktop (`1440x900`) and mobile (`390x844`) with 0 console errors across all 10 views and 4-step onboarding.
- **Not Live-Tested Against MySQL Server:** `DatabaseConnection` and `InventoryRepository` compile cleanly and `SelfCheck` verifies graceful offline fallback when `com.mysql.cj.jdbc.Driver` is absent from `lib/`, but end-to-end persistence against a live MySQL instance was not executed in this environment.
- **Desktop Swing GUI & Console:** Compiled cleanly; interactive Swing windows were not visually launched in a desktop display session during this web-focused phase.
