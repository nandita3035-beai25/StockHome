package com.mall.util;

import com.mall.model.Business;
import com.mall.model.NonPerishableProduct;
import com.mall.model.Outlet;
import com.mall.model.PerishableProduct;
import com.mall.service.InventoryManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Seeds realistic Multi-Business & Multi-Outlet retail demo data for StockHome:
 * 1. FreshMart Grocery (3 outlets)
 * 2. UrbanWear Clothing (2 outlets)
 * 3. TechHub Electronics (1 outlet)
 *
 * Includes shared cross-outlet SKUs with imbalances so Smart Stock Transfers
 * and PriorityQueue reorder rankings trigger immediately on launch.
 */
public class DataSeeder {

    public static void seedMallData(InventoryManager manager) {
        seedDemoData(manager);
    }

    public static void seedDemoData(InventoryManager manager) {
        if (manager == null) return;

        // 1. Register Businesses (String property for business type)
        Business freshMart = new Business("BIZ-FRESH", "FreshMart Grocery", "Grocery", "Aarav Sharma");
        Business urbanWear = new Business("BIZ-URBAN", "UrbanWear Clothing", "Clothing", "Aarav Sharma");
        Business techHub = new Business("BIZ-TECH", "TechHub Electronics", "Electronics", "Aarav Sharma");

        manager.registerBusiness(freshMart);
        manager.registerBusiness(urbanWear);
        manager.registerBusiness(techHub);

        // 2. Register Outlets under each Business
        Outlet fmNorth = new Outlet("FM-NORTH", "BIZ-FRESH", "FreshMart North", "Sector 17 Plaza");
        Outlet fmCentral = new Outlet("FM-CENT", "BIZ-FRESH", "FreshMart Central", "Elante Promenade");
        Outlet fmSouth = new Outlet("FM-SOUTH", "BIZ-FRESH", "FreshMart South", "Phase 7 Market");

        Outlet uwMain = new Outlet("UW-MAIN", "BIZ-URBAN", "UrbanWear Flagship", "High Street Galleria");
        Outlet uwEast = new Outlet("UW-EAST", "BIZ-URBAN", "UrbanWear Eastside", "IT Park Square");

        Outlet thHub = new Outlet("TH-HUB", "BIZ-TECH", "TechHub City Center", "Sector 22 Electronics Hub");

        manager.registerOutlet(fmNorth);
        manager.registerOutlet(fmCentral);
        manager.registerOutlet(fmSouth);
        manager.registerOutlet(uwMain);
        manager.registerOutlet(uwEast);
        manager.registerOutlet(thHub);

        // =========================================================================
        // BUSINESS 1: FRESHMART GROCERY (3 Outlets — cross-outlet transfer pairs!)
        // =========================================================================
        List<Integer> highDairy = Arrays.asList(18, 20, 19, 22, 21, 24, 23, 25, 22, 24, 25, 26, 24, 27);
        List<Integer> modDairy = Arrays.asList(10, 11, 10, 12, 11, 12, 13, 12, 11, 12, 13, 12, 12, 13);
        List<Integer> southDairy = Arrays.asList(14, 15, 16, 15, 14, 16, 17, 16, 15, 16, 17, 18, 16, 17);
        List<Integer> breadRate = Arrays.asList(8, 9, 10, 9, 11, 10, 12, 11, 10, 12, 13, 12, 11, 12);
        List<Integer> riceSlow = Arrays.asList(5, 6, 5, 6, 7, 6, 5, 6, 7, 6, 7, 6, 8, 7);
        List<Integer> zeroSales = Arrays.asList(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);

        addSafe(manager, "FM-NORTH", new PerishableProduct(
                "FMN-MILK1L", "MILK1L", "Farm Fresh A2 Milk 1L", 75.00, 22,
                "Dairy & Chilled", "pack", "Expiry: +3 Days", 3, highDairy));
        addSafe(manager, "FM-CENT", new PerishableProduct(
                "FMC-MILK1L", "MILK1L", "Farm Fresh A2 Milk 1L", 75.00, 185,
                "Dairy & Chilled", "pack", "Expiry: +4 Days", 4, modDairy));
        addSafe(manager, "FM-SOUTH", new PerishableProduct(
                "FMS-MILK1L", "MILK1L", "Farm Fresh A2 Milk 1L", 75.00, 56,
                "Dairy & Chilled", "pack", "Expiry: +3 Days", 3, southDairy));

        addSafe(manager, "FM-NORTH", new PerishableProduct(
                "FMN-BREAD", "BREAD-S", "Ancient Grain Sourdough", 140.00, 42,
                "Artisan Bakery", "loaf", "Expiry: +2 Days", 2, breadRate));
        addSafe(manager, "FM-CENT", new PerishableProduct(
                "FMC-BREAD", "BREAD-S", "Ancient Grain Sourdough", 140.00, 12,
                "Artisan Bakery", "loaf", "Expiry: +2 Days", 2, breadRate));

        addSafe(manager, "FM-NORTH", new NonPerishableProduct(
                "FMN-RICE5K", "RICE5K", "Royal Basmati Rice 5kg", 540.00, 155,
                "Pantry Staples", "bag", "Packaged Harvest 2026", 18, riceSlow));
        addSafe(manager, "FM-SOUTH", new NonPerishableProduct(
                "FMS-RICE5K", "RICE5K", "Royal Basmati Rice 5kg", 540.00, 18,
                "Pantry Staples", "bag", "Packaged Harvest 2026", 18, riceSlow));

        addSafe(manager, "FM-CENT", new PerishableProduct(
                "FMC-TRUF", "TRUF-G", "Artisan Pistachio Fudge", 260.00, 48,
                "Confectionery", "box", "Expiry: +14 Days", 14, zeroSales));

        // =========================================================================
        // BUSINESS 2: URBANWEAR CLOTHING (2 Outlets)
        // =========================================================================
        List<Integer> fastShirt = Arrays.asList(7, 8, 9, 8, 10, 9, 11, 10, 11, 12, 10, 12, 13, 12);
        List<Integer> modShirt = Arrays.asList(4, 5, 4, 5, 6, 5, 5, 6, 5, 6, 5, 6, 6, 5);
        List<Integer> cottonTee = Arrays.asList(9, 10, 11, 10, 12, 11, 12, 13, 12, 11, 13, 12, 14, 15);

        addSafe(manager, "UW-MAIN", new NonPerishableProduct(
                "UWM-LINEN", "LINEN-M", "Washed Linen Overshirt", 1999.00, 14,
                "Men's Outerwear", "pcs", "Size M · Forest Sage", 12, fastShirt));
        addSafe(manager, "UW-EAST", new NonPerishableProduct(
                "UWE-LINEN", "LINEN-M", "Washed Linen Overshirt", 1999.00, 135,
                "Men's Outerwear", "pcs", "Size M · Forest Sage", 12, modShirt));

        addSafe(manager, "UW-MAIN", new NonPerishableProduct(
                "UWM-TEE", "COTN-L", "Organic Raw Cotton Tee", 699.00, 140,
                "Core Essentials", "pcs", "Size L · Warm Ivory", 6, cottonTee));
        addSafe(manager, "UW-EAST", new NonPerishableProduct(
                "UWE-KNIT", "WOOL-HD", "Merino Knit Weekend Hoodie", 2499.00, 40,
                "Winter Collection", "pcs", "Size L · Charcoal (New Arrival)", 12, Collections.<Integer>emptyList()));

        // =========================================================================
        // BUSINESS 3: TECHHUB ELECTRONICS (1 Outlet)
        // =========================================================================
        List<Integer> ancDemand = Arrays.asList(8, 9, 10, 11, 10, 12, 13, 14, 15, 16, 14, 17, 16, 19);
        List<Integer> watchDemand = Arrays.asList(4, 5, 4, 5, 6, 5, 6, 7, 6, 7, 6, 7, 8, 7);
        List<Integer> keybDemand = Arrays.asList(5, 6, 5, 6, 7, 6, 7, 6, 8, 7, 8, 7, 9, 8);

        addSafe(manager, "TH-HUB", new NonPerishableProduct(
                "TH-EARBD", "EARBD-X", "Nordic Studio ANC Headphones", 3499.00, 18,
                "Audio & Acoustics", "pcs", "Brand: NordicAudio · ANC-X2", 24, ancDemand));
        addSafe(manager, "TH-HUB", new NonPerishableProduct(
                "TH-WATCH", "WATCH-E", "Minimalist E-Ink Smartwatch", 4999.00, 110,
                "Wearables", "pcs", "Brand: Chronos · InkS4", 24, watchDemand));
        addSafe(manager, "TH-HUB", new NonPerishableProduct(
                "TH-KEYB", "KEYB-M", "Brass Mechanical Keyboard", 2899.00, 32,
                "Workstation", "pcs", "Brand: KeyCraft · Tactile 75%", 12, keybDemand));
        addSafe(manager, "TH-HUB", new NonPerishableProduct(
                "TH-DOCK", "DOCK-C", "Braided USB-C Audio DAC", 899.00, 64,
                "Accessories", "pcs", "Brand: CoreLink · DAC-Mini", 12, zeroSales));
    }

    private static void addSafe(InventoryManager manager, String outletCode,
                                com.mall.model.Product product) {
        try {
            manager.addProduct(outletCode, product);
        } catch (Exception e) {
            System.err.println("Seeding error for " + outletCode + ": " + e.getMessage());
        }
    }
}
