package com.mall.service;

import com.mall.util.DataSeeder;

import java.io.File;
import java.io.IOException;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Holds the two datasets the website can switch between, each in its own InventoryManager:
 *   "demo"   - the Live Demo (seeded with FreshMart, UrbanWear and TechHub on first start)
 *   "custom" - "My Businesses", created by the user (starts empty)
 *
 * MySQL is the permanent copy. On startup each dataset is loaded from the database;
 * after every change the web layer calls save(), which writes the dataset back.
 */
public class DataStore {

    public static final String DEMO = "demo";
    public static final String CUSTOM = "custom";

    private final Map<String, InventoryManager> managers = new LinkedHashMap<String, InventoryManager>();
    private final InventoryRepository repository = new InventoryRepository();

    /** Creates the tables, then loads (or seeds) both datasets. */
    public void init(File schemaFile) throws SQLException, IOException {
        DatabaseSetup.createTables(schemaFile);
        managers.put(DEMO, loadOrSeed(DEMO));
        managers.put(CUSTOM, loadOrSeed(CUSTOM));
    }

    private InventoryManager loadOrSeed(String dataset) throws SQLException {
        InventoryManager manager = new InventoryManager(dataset);
        boolean loaded = repository.loadDataset(manager);
        if (!loaded) {
            if (DEMO.equals(dataset)) {
                DataSeeder.seedDemoData(manager);
            }
            repository.saveDataset(manager);
            System.out.println("[DB] Created dataset '" + dataset + "' in MySQL.");
        } else {
            System.out.println("[DB] Loaded dataset '" + dataset + "' from MySQL ("
                    + manager.getTotalProductCount() + " products).");
        }
        return manager;
    }

    /** Returns the manager for "demo" or "custom"; anything else is rejected. */
    public InventoryManager get(String dataset) {
        InventoryManager manager = managers.get(dataset == null ? DEMO : dataset.trim().toLowerCase());
        if (manager == null) {
            throw new IllegalArgumentException("Unknown dataset '" + dataset + "'. Use 'demo' or 'custom'.");
        }
        manager.activate();
        return manager;
    }

    /** Looks at a dataset without changing which multiplier is active (used for simple counts). */
    public InventoryManager peek(String dataset) {
        return managers.get(dataset);
    }

    /**
     * Saves a dataset after a change. If MySQL rejects the save, the in-memory copy is
     * reloaded from the database so memory and MySQL never disagree, and the error is passed on.
     */
    public void save(InventoryManager manager) throws SQLException {
        try {
            repository.saveDataset(manager);
        } catch (SQLException e) {
            try {
                repository.loadDataset(manager);
            } catch (SQLException ignored) {
                // The original error is the one worth reporting
            }
            throw e;
        }
    }

    /** Throws away a dataset's changes and loads it again from MySQL. */
    public void reload(InventoryManager manager) throws SQLException {
        repository.loadDataset(manager);
    }

    /** Resets a dataset: demo goes back to the seed data, custom becomes empty. */
    public void reset(InventoryManager manager) throws SQLException {
        manager.clearAll();
        manager.getDemandPredictor().setDemandMultiplier(1.0);
        if (DEMO.equals(manager.getDataset())) {
            DataSeeder.seedDemoData(manager);
        }
        save(manager);
    }
}
