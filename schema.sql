-- ============================================================================
-- StockHome — Multi-Business & Multi-Outlet Smart Inventory Demand Predictor
-- MySQL Database Schema (Compatible with MySQL 8.0+)
-- ============================================================================

CREATE DATABASE IF NOT EXISTS stockhome_db;
USE stockhome_db;

-- 1. Businesses owned by the user (Grocery, Clothing, Electronics, Custom, etc.)
CREATE TABLE IF NOT EXISTS businesses (
    business_id VARCHAR(24) PRIMARY KEY,
    business_name VARCHAR(120) NOT NULL,
    business_type VARCHAR(60) NOT NULL,
    owner_name VARCHAR(100) NOT NULL DEFAULT 'Business Owner',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 2. Outlets belonging to each Business
CREATE TABLE IF NOT EXISTS outlets (
    outlet_code VARCHAR(24) PRIMARY KEY,
    business_id VARCHAR(24) NOT NULL,
    outlet_name VARCHAR(120) NOT NULL,
    location VARCHAR(120) NOT NULL DEFAULT 'Main Branch',
    CONSTRAINT fk_outlet_business FOREIGN KEY (business_id) REFERENCES businesses(business_id)
        ON UPDATE CASCADE ON DELETE CASCADE
);

-- 3. Outlet-Specific Product Inventory Records (with shared SKU for transfers)
CREATE TABLE IF NOT EXISTS products (
    product_id VARCHAR(32) PRIMARY KEY,
    sku VARCHAR(24) NOT NULL,
    outlet_code VARCHAR(24) NOT NULL,
    product_name VARCHAR(120) NOT NULL,
    product_type ENUM('PERISHABLE', 'NON_PERISHABLE') NOT NULL,
    category VARCHAR(60) NOT NULL,
    unit VARCHAR(24) NOT NULL DEFAULT 'pcs',
    attribute_note VARCHAR(120) DEFAULT '',
    price DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    stock INT NOT NULL DEFAULT 0,
    todays_sales INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_product_outlet FOREIGN KEY (outlet_code) REFERENCES outlets(outlet_code)
        ON UPDATE CASCADE ON DELETE CASCADE
);

-- 4. Rolling 14-Day Historical Sales Records per Product at each Outlet
CREATE TABLE IF NOT EXISTS sales_history (
    id INT AUTO_INCREMENT PRIMARY KEY,
    product_id VARCHAR(32) NOT NULL,
    day_index INT NOT NULL,
    units_sold INT NOT NULL DEFAULT 0,
    CONSTRAINT fk_history_product FOREIGN KEY (product_id) REFERENCES products(product_id)
        ON DELETE CASCADE,
    UNIQUE KEY uk_product_day (product_id, day_index)
);

-- 5. Individual Customer Sale, Undo & Restock Transactions Log
CREATE TABLE IF NOT EXISTS sale_transactions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    product_id VARCHAR(32) NOT NULL,
    outlet_code VARCHAR(24) NOT NULL,
    sku VARCHAR(24) NOT NULL,
    action_type ENUM('SALE', 'RESTOCK', 'UNDO') NOT NULL,
    quantity INT NOT NULL,
    note VARCHAR(200),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tx_product FOREIGN KEY (product_id) REFERENCES products(product_id)
        ON DELETE CASCADE
);

-- 6. Inter-Outlet Stock Transfers (recorded separately from customer sales)
CREATE TABLE IF NOT EXISTS stock_transfers (
    id INT AUTO_INCREMENT PRIMARY KEY,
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
    note VARCHAR(200),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_transfer_business FOREIGN KEY (business_id) REFERENCES businesses(business_id)
        ON DELETE CASCADE
);
