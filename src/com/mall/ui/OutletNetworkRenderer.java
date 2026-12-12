package com.mall.ui;

import com.mall.model.Business;
import com.mall.model.Outlet;
import com.mall.model.UrgencyLevel;
import com.mall.service.InventoryManager;

/**
 * Console renderer for Business -> Outlet Inventory Network & Stock Health.
 * Replaces MallMapRenderer cleanly for the Multi-Business & Multi-Outlet domain.
 */
public class OutletNetworkRenderer {

    private final InventoryManager manager;

    public OutletNetworkRenderer(InventoryManager manager) {
        this.manager = manager;
    }

    public void renderNetwork() {
        System.out.println("\n" + ConsoleColors.cyan("================================================================================"));
        System.out.println(ConsoleColors.bold("          STOCKHOME - MULTI-BUSINESS & MULTI-OUTLET NETWORK OVERVIEW            "));
        System.out.println(ConsoleColors.cyan("================================================================================"));

        for (Business biz : manager.getBusinesses().values()) {
            UrgencyLevel bizHealth = biz.getBusinessHealth();
            System.out.printf("  BUSINESS: %s [%s] (%s) — %s%n",
                    ConsoleColors.bold(biz.getName()),
                    biz.getBusinessId(),
                    biz.getBusinessType(),
                    formatHealthTag(bizHealth));

            for (Outlet outlet : biz.getOutlets()) {
                UrgencyLevel health = manager.getOutletStockHealth(outlet);
                System.out.printf("    |-- Outlet [%-8s] %-22s | %-22s | Items: %-2d | Stock: %-4d | %s%n",
                        outlet.getOutletCode(),
                        outlet.getName(),
                        outlet.getLocation(),
                        outlet.getProductCount(),
                        outlet.getTotalStockCount(),
                        formatHealthTag(health));
            }
            System.out.println("  ------------------------------------------------------------------------------");
        }
        System.out.println("  LEGEND: "
                + ConsoleColors.green("[SAFE > 5d]   ")
                + ConsoleColors.yellow("[WARNING <= 5d]   ")
                + ConsoleColors.red("[CRITICAL <= 2d]"));
        System.out.println("================================================================================");
    }

    public void print2DOutletMatrixArchitecture() {
        int rows = Math.max(1, manager.getOutlets().size());
        char[][] grid = new char[rows][36];
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < 36; c++) {
                grid[r][c] = (c % 2 == 0) ? '.' : ' ';
            }
        }
        System.out.println("\n  [2D Network Matrix Initialized: " + rows + " outlet nodes x 36 slots]");
    }

    private String formatHealthTag(UrgencyLevel level) {
        if (level == UrgencyLevel.CRITICAL) {
            return ConsoleColors.red("CRITICAL");
        } else if (level == UrgencyLevel.WARNING) {
            return ConsoleColors.yellow("WARNING");
        }
        return ConsoleColors.green("SAFE");
    }
}
