package com.mall.service;

import com.mall.exceptions.InvalidQuantityException;
import com.mall.exceptions.OutOfStockException;
import com.mall.exceptions.ProductNotFoundException;
import com.mall.model.Product;
import com.mall.model.SaleTransaction;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Background worker service simulating customer demand across business outlets.
 *
 * Demonstrates:
 * - Multithreading: implements java.lang.Runnable
 * - Thread lifecycle: start, sleep, wait(), notifyAll(), interrupt, join
 * - Synchronization: synchronized stock updates in InventoryManager
 */
public class SimulationService implements Runnable {

    private final InventoryManager inventoryManager;
    private final Runnable onTick;
    private final Random random;
    private volatile boolean running;
    private volatile boolean paused;
    private volatile int simulationTicks;
    private volatile int successfulPurchases;
    private volatile int outOfStockIncidents;
    private volatile String lastEvent;

    public SimulationService(InventoryManager inventoryManager) {
        this(inventoryManager, null);
    }

    public SimulationService(InventoryManager inventoryManager, Runnable onTick) {
        this.inventoryManager = inventoryManager;
        this.onTick = onTick;
        this.random = new Random();
        this.running = true;
        this.paused = false;
        this.simulationTicks = 0;
        this.successfulPurchases = 0;
        this.outOfStockIncidents = 0;
        this.lastEvent = "Simulation initialized. Waiting for customer traffic.";
    }

    @Override
    public void run() {
        this.running = true;
        this.lastEvent = "Mall footfall simulation active! Shoppers entering zones...";

        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                // Pause/resume support using standard Java monitor wait() / notifyAll()
                synchronized (this) {
                    while (paused && running) {
                        this.lastEvent = "Simulation paused (thread waiting).";
                        wait();
                    }
                }
                if (!running) {
                    break;
                }

                Thread.sleep(1000);
                simulationTicks++;

                List<Product> products = new ArrayList<Product>();
                synchronized (inventoryManager) {
                    for (Product p : inventoryManager.getAlphabeticalCatalog().values()) {
                        products.add(p);
                    }
                }

                if (!products.isEmpty()) {
                    Product targetProduct = products.get(random.nextInt(products.size()));
                    int purchaseQty = 1 + random.nextInt(3);

                    try {
                        SaleTransaction tx = inventoryManager.recordSale(targetProduct.getId(), purchaseQty);
                        successfulPurchases++;
                        lastEvent = String.format("Customer bought %d x '%s' for \u20B9%.2f (Stock left: %d)",
                                purchaseQty, targetProduct.getName(), tx.getTotalAmount(), targetProduct.getStock());
                    } catch (OutOfStockException oos) {
                        outOfStockIncidents++;
                        lastEvent = String.format("Customer wanted %d x '%s' but STORE IS OUT OF STOCK!",
                                purchaseQty, targetProduct.getName());
                    } catch (ProductNotFoundException e) {
                        lastEvent = "Error: Target product vanished during simulation.";
                    } catch (InvalidQuantityException e) {
                        lastEvent = "Error: Invalid simulation quantity.";
                    }
                }
                if (onTick != null) {
                    onTick.run();
                }
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                this.running = false;
                break;
            }
        }

        this.lastEvent = "Simulation stopped cleanly.";
    }

    /**
     * Pauses the worker loop; the thread blocks at wait() until resumed or stopped.
     */
    public synchronized void pauseSimulation() {
        this.paused = true;
    }

    /**
     * Resumes a paused simulation thread using notifyAll().
     */
    public synchronized void resumeSimulation() {
        this.paused = false;
        this.lastEvent = "Simulation resumed!";
        notifyAll();
    }

    /**
     * Signals the simulation thread to terminate and wakes it if paused.
     */
    public synchronized void stopSimulation() {
        this.running = false;
        this.paused = false;
        notifyAll();
    }

    public boolean isRunning() { return running; }
    public boolean isPaused() { return paused; }
    public synchronized int getSimulationTicks() { return simulationTicks; }
    public synchronized int getSuccessfulPurchases() { return successfulPurchases; }
    public synchronized int getOutOfStockIncidents() { return outOfStockIncidents; }
    public synchronized String getLastEvent() { return lastEvent; }
}
