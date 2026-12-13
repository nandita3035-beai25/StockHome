-- ============================================================================
-- StockHome - MySQL schema (MySQL 8.0+)
--
-- The Java server runs this file automatically on startup (DatabaseSetup.java),
-- so you do not need to import it by hand. Every statement is safe to re-run.
--
-- Two datasets live side by side in the same tables:
--   'demo'   = the Live Demo data (FreshMart, UrbanWear, TechHub), seeded on first start
--   'custom' = the businesses you create yourself ("My Businesses")
-- ============================================================================

-- 1. One settings row per dataset (current day, demand multiplier, transaction counter)
CREATE TABLE IF NOT EXISTS app_settings (
    dataset VARCHAR(10) PRIMARY KEY,
    current_day INT NOT NULL DEFAULT 1,
    demand_multiplier DECIMAL(4, 2) NOT NULL DEFAULT 1.00,
    tx_counter INT NOT NULL DEFAULT 1001
);

-- 2. Businesses owned by the user (Grocery, Clothing, Electronics, Custom, ...)
--    position keeps the order things were created in (used by ORDER BY when loading)
CREATE TABLE IF NOT EXISTS businesses (
    dataset VARCHAR(10) NOT NULL,
    business_id VARCHAR(24) NOT NULL,
    business_name VARCHAR(120) NOT NULL,
    business_type VARCHAR(60) NOT NULL,
    owner_name VARCHAR(100) NOT NULL DEFAULT 'Business Owner',
    position INT NOT NULL DEFAULT 0,
    PRIMARY KEY (dataset, business_id)
);

-- 3. Outlets (shops) belonging to each business
CREATE TABLE IF NOT EXISTS outlets (
    dataset VARCHAR(10) NOT NULL,
    outlet_code VARCHAR(24) NOT NULL,
    business_id VARCHAR(24) NOT NULL,
    outlet_name VARCHAR(120) NOT NULL,
    location VARCHAR(120) NOT NULL DEFAULT 'Main Branch',
    position INT NOT NULL DEFAULT 0,
    PRIMARY KEY (dataset, outlet_code),
    CONSTRAINT fk_outlet_business FOREIGN KEY (dataset, business_id)
        REFERENCES businesses (dataset, business_id) ON DELETE CASCADE
);

-- 4. Products stocked at each outlet (sku is shared across outlets for transfers)
--    extra_param = shelf life in days (perishable) or warranty in months (non-perishable)
CREATE TABLE IF NOT EXISTS products (
    dataset VARCHAR(10) NOT NULL,
    product_id VARCHAR(32) NOT NULL,
    sku VARCHAR(24) NOT NULL,
    outlet_code VARCHAR(24) NOT NULL,
    product_name VARCHAR(120) NOT NULL,
    product_type VARCHAR(16) NOT NULL,
    category VARCHAR(60) NOT NULL,
    unit VARCHAR(24) NOT NULL DEFAULT 'pcs',
    attribute_note VARCHAR(120) NOT NULL DEFAULT '',
    extra_param INT NOT NULL DEFAULT 0,
    price DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    stock INT NOT NULL DEFAULT 0,
    todays_sales INT NOT NULL DEFAULT 0,
    position INT NOT NULL DEFAULT 0,
    PRIMARY KEY (dataset, product_id),
    CONSTRAINT fk_product_outlet FOREIGN KEY (dataset, outlet_code)
        REFERENCES outlets (dataset, outlet_code) ON DELETE CASCADE
);

-- 5. Rolling 14-day sales history (day_index 0 = oldest day)
CREATE TABLE IF NOT EXISTS sales_history (
    dataset VARCHAR(10) NOT NULL,
    product_id VARCHAR(32) NOT NULL,
    day_index INT NOT NULL,
    units_sold INT NOT NULL DEFAULT 0,
    PRIMARY KEY (dataset, product_id, day_index),
    CONSTRAINT fk_history_product FOREIGN KEY (dataset, product_id)
        REFERENCES products (dataset, product_id) ON DELETE CASCADE
);

-- 6. Ledger of sales, restocks and undos (kept even if the product is later deleted)
--    undone = 1 marks a SALE that was reverted, so Undo survives a server restart
CREATE TABLE IF NOT EXISTS sale_transactions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    dataset VARCHAR(10) NOT NULL,
    tx_no INT NOT NULL,
    product_id VARCHAR(32) NOT NULL,
    outlet_code VARCHAR(24) NOT NULL,
    sku VARCHAR(24) NOT NULL,
    product_name VARCHAR(120) NOT NULL,
    action_type VARCHAR(10) NOT NULL,
    quantity INT NOT NULL,
    amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    note VARCHAR(200) NOT NULL DEFAULT '',
    day_no INT NOT NULL DEFAULT 1,
    undone TINYINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 7. Inter-outlet stock transfers (recorded separately from customer sales)
CREATE TABLE IF NOT EXISTS stock_transfers (
    id INT AUTO_INCREMENT PRIMARY KEY,
    dataset VARCHAR(10) NOT NULL,
    transfer_no INT NOT NULL,
    business_id VARCHAR(24) NOT NULL,
    source_outlet_code VARCHAR(24) NOT NULL,
    dest_outlet_code VARCHAR(24) NOT NULL,
    sku VARCHAR(24) NOT NULL,
    product_name VARCHAR(120) NOT NULL,
    unit VARCHAR(24) NOT NULL DEFAULT 'pcs',
    quantity INT NOT NULL,
    source_stock_before INT NOT NULL,
    source_stock_after INT NOT NULL,
    dest_stock_before INT NOT NULL,
    dest_stock_after INT NOT NULL,
    note VARCHAR(200) NOT NULL DEFAULT '',
    day_no INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
