package com.mall.ui.gui;

import com.mall.service.InventoryManager;
import com.mall.util.DataSeeder;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Dedicated Graphical Launcher for StockHome Multi-Business Inventory Intelligence.
 */
public class GuiMain {

    public static void main(String[] args) {
        // Set system look and feel for native dialog fonts and widgets
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
        }

        // Initialize backend (Zero Swing dependencies in backend layers)
        final InventoryManager manager = new InventoryManager();
        if (args != null) {
            for (int i = 0; i < args.length; i++) {
                if (args[i].equalsIgnoreCase("--event") && i + 1 < args.length) {
                    try {
                        double mult = Double.parseDouble(args[i + 1]);
                        manager.getDemandPredictor().setDemandMultiplier(mult);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        }
        boolean loadedFromDb = false;
        try {
            loadedFromDb = manager.loadFromDatabase();
        } catch (Exception ignored) {
        }
        if (!loadedFromDb) {
            DataSeeder.seedDemoData(manager);
            try {
                if (com.mall.service.DatabaseConnection.testConnection()) {
                    manager.saveToDatabase();
                }
            } catch (Exception ignored) {
            }
        }

        // Launch on Event Dispatch Thread (EDT)
        SwingUtilities.invokeLater(new Runnable() {
            @Override
            public void run() {
                // Show 1.75s animated splash screen with rolling shutter
                SplashScreen splash = new SplashScreen(new Runnable() {
                    @Override
                    public void run() {
                        MainFrame mainFrame = new MainFrame(manager);
                        mainFrame.setVisible(true);
                    }
                });
                splash.showSplash();
            }
        });
    }
}
