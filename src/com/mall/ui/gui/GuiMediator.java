package com.mall.ui.gui;

import com.mall.service.InventoryManager;
import com.mall.service.SimulationService;

import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;

/**
 * Central state coordinator and Mediator between GUI panels,
 * background simulation worker thread, and InventoryManager backend.
 */
public class GuiMediator {

    public interface Navigator {
        void navigateTo(String screenName, Object parameter);
    }

    public interface DeliveryTruckListener {
        void onTruckDispatched(String targetZoneCode);
    }

    public interface StatusListener {
        void onStatusMessage(String message);
    }

    private final InventoryManager inventoryManager;
    private SimulationService simulationService;
    private Thread simulationThread;
    private final List<InventoryListener> listeners;
    private Navigator navigator;
    private DeliveryTruckListener deliveryTruckListener;
    private StatusListener statusListener;

    public GuiMediator(InventoryManager inventoryManager) {
        this.inventoryManager = inventoryManager;
        this.listeners = new ArrayList<InventoryListener>();
    }

    public InventoryManager getInventoryManager() {
        return inventoryManager;
    }

    public synchronized void addInventoryListener(InventoryListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
        }
    }

    public synchronized void removeInventoryListener(InventoryListener listener) {
        listeners.remove(listener);
    }

    /**
     * Broadcasts an inventory update event to all registered listeners.
     * Guaranteed to execute safely on the Event Dispatch Thread (EDT).
     */
    public void notifyInventoryUpdated() {
        if (SwingUtilities.isEventDispatchThread()) {
            fireListeners();
        } else {
            SwingUtilities.invokeLater(new Runnable() {
                @Override
                public void run() {
                    fireListeners();
                }
            });
        }
    }

    private void fireListeners() {
        List<InventoryListener> snapshot;
        synchronized (this) {
            snapshot = new ArrayList<InventoryListener>(listeners);
        }
        for (InventoryListener listener : snapshot) {
            try {
                listener.onInventoryUpdated();
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    public void setNavigator(Navigator navigator) {
        this.navigator = navigator;
    }

    public void navigateTo(final String screenName, final Object parameter) {
        if (navigator != null) {
            if (SwingUtilities.isEventDispatchThread()) {
                navigator.navigateTo(screenName, parameter);
            } else {
                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        navigator.navigateTo(screenName, parameter);
                    }
                });
            }
        }
    }

    public void setDeliveryTruckListener(DeliveryTruckListener listener) {
        this.deliveryTruckListener = listener;
    }

    public void dispatchDeliveryTruck(final String targetZoneCode) {
        if (deliveryTruckListener != null) {
            if (SwingUtilities.isEventDispatchThread()) {
                deliveryTruckListener.onTruckDispatched(targetZoneCode);
            } else {
                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        deliveryTruckListener.onTruckDispatched(targetZoneCode);
                    }
                });
            }
        }
    }

    public void setStatusListener(StatusListener listener) {
        this.statusListener = listener;
    }

    public void notifyStatus(final String message) {
        if (statusListener != null && message != null) {
            if (SwingUtilities.isEventDispatchThread()) {
                statusListener.onStatusMessage(message);
            } else {
                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        statusListener.onStatusMessage(message);
                    }
                });
            }
        }
    }

    // =========================================================================
    // SIMULATION SERVICE LIFECYCLE (Multithreading on EDT-safe boundary)
    // =========================================================================

    public synchronized boolean isSimulationActive() {
        return simulationService != null && simulationService.isRunning();
    }

    public synchronized boolean isSimulationPaused() {
        return simulationService != null && simulationService.isRunning() && simulationService.isPaused();
    }

    public synchronized String getSimulationThreadState() {
        if (simulationThread == null || !isSimulationActive()) {
            return "STOPPED";
        }
        if (simulationService.isPaused()) {
            return "WAITING (Paused)";
        }
        return simulationThread.getState().toString();
    }

    public synchronized void pauseSimulation() {
        if (simulationService != null && simulationService.isRunning()) {
            simulationService.pauseSimulation();
            notifyStatus("Simulation paused (thread waiting via Object.wait()).");
            notifyInventoryUpdated();
        }
    }

    public synchronized void resumeSimulation() {
        if (simulationService != null && simulationService.isRunning()) {
            simulationService.resumeSimulation();
            notifyStatus("Simulation resumed via Object.notifyAll().");
            notifyInventoryUpdated();
        }
    }

    public synchronized SimulationService getSimulationService() {
        return simulationService;
    }

    public synchronized Thread getSimulationThread() {
        return simulationThread;
    }

    public synchronized void startSimulation() {
        if (isSimulationActive()) {
            return;
        }

        this.simulationService = new SimulationService(inventoryManager);
        this.simulationThread = new Thread(new Runnable() {
            @Override
            public void run() {
                simulationService.run();
            }
        }, "MallGuiSimThread");

        simulationThread.setDaemon(true);
        simulationThread.start();
        notifyInventoryUpdated();
    }

    public synchronized void stopSimulation() {
        if (simulationService != null) {
            simulationService.stopSimulation();
        }
        final Thread threadToStop = simulationThread;
        simulationThread = null;

        if (threadToStop != null) {
            threadToStop.interrupt();
            new Thread(new Runnable() {
                @Override
                public void run() {
                    try {
                        threadToStop.join(1000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }
            }, "GuiSimStopperThread").start();
        }
        notifyInventoryUpdated();
    }
}
