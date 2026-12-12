-- ============================================================================
-- StockHome — Smart Inventory Demand Predictor
-- MySQL Database Schema (Compatible with MySQL 8.0+ and MariaDB)
-- ============================================================================

CREATE DATABASE IF NOT EXISTS stockhome_db;
USE stockhome_db;

-- 1. Shopping Mall Zones (Food Court, Electronics, Fashion, Grocery)
CREATE TABLE IF NOT EXISTS shop_zones (
    zone_id VARCHAR(20) PRIMARY KEY,
    zone_name VARCHAR(100) NOT NULL,
    location VARCHAR(100) NOT NULL
);

-- 2. Products Catalog (Perishable & Non-Perishable SKUs)
CREATE TABLE IF NOT EXISTS products (
    product_id VARCHAR(20) PRIMARY KEY,
    zone_id VARCHAR(20) NOT NULL,
    product_name VARCHAR(120) NOT NULL,
    product_type ENUM('PERISHABLE', 'NON_PERISHABLE') NOT NULL,
    category VARCHAR(60) NOT NULL,
    price DECIMAL(10, 2) NOT NULL DEFAULT 0.00,
    stock INT NOT NULL DEFAULT 0,
    todays_sales INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_product_zone FOREIGN KEY (zone_id) REFERENCES shop_zones(zone_id)
        ON UPDATE CASCADE ON DELETE RESTRICT
);

-- 3. 14-Day Historical Sales Records per Product
CREATE TABLE IF NOT EXISTS sales_history (
    id INT AUTO_INCREMENT PRIMARY KEY,
    product_id VARCHAR(20) NOT NULL,
    day_index INT NOT NULL,
    units_sold INT NOT NULL DEFAULT 0,
    CONSTRAINT fk_history_product FOREIGN KEY (product_id) REFERENCES products(product_id)
        ON DELETE CASCADE,
    UNIQUE KEY uk_product_day (product_id, day_index)
);

-- 4. Individual Sale & Restock Transactions Log
CREATE TABLE IF NOT EXISTS sale_transactions (
    id INT AUTO_INCREMENT PRIMARY KEY,
    product_id VARCHAR(20) NOT NULL,
    action_type ENUM('SALE', 'RESTOCK', 'UNDO') NOT NULL,
    quantity INT NOT NULL,
    note VARCHAR(200),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_tx_product FOREIGN KEY (product_id) REFERENCES products(product_id)
        ON DELETE CASCADE
);
