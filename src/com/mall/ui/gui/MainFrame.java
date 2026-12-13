package com.mall.ui.gui;

import com.mall.model.Business;
import com.mall.model.Outlet;
import com.mall.service.InventoryManager;
import com.mall.service.SimulationService;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.Set;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * Main Application Frame for StockHome Desktop Inventory Demand Predictor.
 *
 * Uses only basic Swing components (JFrame, JPanel, JLabel, JButton, JComboBox, CardLayout)
 * and simple SwingUtilities.invokeLater() updates for thread safety without Mediator or Observer layers.
 */
public class MainFrame extends JFrame {

    private final InventoryManager inventoryManager;
    private String activeBusinessId = "ALL";
    private String activeOutletCode = "ALL";

    private SimulationService simulationService;
    private Thread simulationThread;

    private final JPanel rootPanel;
    private final JPanel headerPanel;
    private final SidebarPanel sidebarPanel;
    private final JPanel contentPanel;
    private final CardLayout cardLayout;
    private final JPanel statusBar;

    // Screen Panels (8 screens)
    private final DashboardPanel dashboardPanel;
    private final BusinessNetworkPanel networkPanel;
    private final ProductsPanel productsPanel;
    private final ReorderPanel reorderPanel;
    private final ReportsPanel reportsPanel;
    private final SimulationPanel simulationPanel;
    private final ImportExportPanel importExportPanel;
    private final HelpPanel helpPanel;

    // Header & Status Bar Components
    private JLabel screenTitleLabel;
    private JLabel brandTitleLabel;
    private JButton bellBtn;
    private JButton fontBtn;
    private JButton themeToggleBtn;
    private JComboBox<String> bizScopeCombo;
    private JComboBox<String> outScopeCombo;
    private JLabel bottomAlertsLabel;
    private JLabel bottomStatusLabel;
    private boolean updatingScopeCombos = false;

    public MainFrame(InventoryManager inventoryManager) {
        super("StockHome - Multi-Business & Multi-Outlet Inventory Predictor");
        this.inventoryManager = inventoryManager;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 700));
        setSize(1280, 820);
        setLocationRelativeTo(null);

        rootPanel = new JPanel(new BorderLayout());
        rootPanel.setBackground(Theme.bg());
        setContentPane(rootPanel);

        // 1. Top Header Bar
        headerPanel = createHeaderPanel();
        rootPanel.add(headerPanel, BorderLayout.NORTH);

        // 2. Left Navigation Sidebar
        sidebarPanel = new SidebarPanel(this);
        rootPanel.add(sidebarPanel, BorderLayout.WEST);

        // 3. Center CardLayout Area
        cardLayout = new CardLayout();
        contentPanel = new JPanel(cardLayout);
        contentPanel.setOpaque(false);

        dashboardPanel = new DashboardPanel(this);
        networkPanel = new BusinessNetworkPanel(this);
        productsPanel = new ProductsPanel(this);
        reorderPanel = new ReorderPanel(this);
        reportsPanel = new ReportsPanel(this);
        simulationPanel = new SimulationPanel(this);
        importExportPanel = new ImportExportPanel(this);
        helpPanel = new HelpPanel();

        contentPanel.add(dashboardPanel, "DASHBOARD");
        contentPanel.add(networkPanel, "NETWORK");
        contentPanel.add(productsPanel, "PRODUCTS");
        contentPanel.add(reorderPanel, "REORDERS");
        contentPanel.add(reportsPanel, "REPORTS");
        contentPanel.add(simulationPanel, "SIMULATION");
        contentPanel.add(importExportPanel, "IMPORT_EXPORT");
        contentPanel.add(helpPanel, "HELP");

        rootPanel.add(contentPanel, BorderLayout.CENTER);

        // 4. Simple Bottom Status Bar (replaces scrolling marquee TickerPanel)
        statusBar = createStatusBar();
        rootPanel.add(statusBar, BorderLayout.SOUTH);

        installKeyboardShortcuts();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                stopSimulation();
            }
        });

        navigateTo("DASHBOARD", null);
    }

    public InventoryManager getInventoryManager() {
        return inventoryManager;
    }

    public synchronized String getActiveBusinessId() {
        return activeBusinessId;
    }

    public synchronized String getActiveOutletCode() {
        return activeOutletCode;
    }

    public synchronized void setScope(String businessId, String outletCode) {
        this.activeBusinessId = (businessId == null || businessId.trim().isEmpty())
                ? "ALL" : businessId.trim().toUpperCase();
        this.activeOutletCode = (outletCode == null || outletCode.trim().isEmpty())
                ? "ALL" : outletCode.trim().toUpperCase();
        refreshAllPanels();
    }

    /**
     * Refreshes all screens safely on the Swing Event Dispatch Thread (EDT).
     */
    public void refreshAllPanels() {
        Runnable task = new Runnable() {
            @Override
            public void run() {
                rootPanel.setBackground(Theme.bg());
                headerPanel.setBackground(Theme.headerBg());
                brandTitleLabel.setFont(Theme.FONT_TITLE);
                brandTitleLabel.setForeground(Theme.titleAccent());
                screenTitleLabel.setFont(Theme.FONT_BODY_BOLD);
                screenTitleLabel.setForeground(Theme.textMuted());
                statusBar.setBackground(Theme.headerBg());

                updateBellBadge();
                updateBottomAlerts();
                reloadScopeCombos();

                sidebarPanel.refreshData();
                dashboardPanel.refreshData();
                networkPanel.refreshData();
                productsPanel.refreshData();
                reorderPanel.refreshData();
                reportsPanel.refreshData();
                simulationPanel.refreshData();
                helpPanel.refreshData();

                rootPanel.revalidate();
                rootPanel.repaint();
            }
        };

        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    public void setStatusMessage(final String message) {
        if (message == null || bottomStatusLabel == null) {
            return;
        }
        Runnable task = new Runnable() {
            @Override
            public void run() {
                bottomStatusLabel.setText(message);
            }
        };
        if (SwingUtilities.isEventDispatchThread()) {
            task.run();
        } else {
            SwingUtilities.invokeLater(task);
        }
    }

    // =========================================================================
    // SIMULATION LIFECYCLE (Thread-safe worker management)
    // =========================================================================

    public synchronized boolean isSimulationActive() {
        return simulationService != null && simulationService.isRunning();
    }

    public synchronized boolean isSimulationPaused() {
        return simulationService != null && simulationService.isRunning() && simulationService.isPaused();
    }

    public synchronized SimulationService getSimulationService() {
        return simulationService;
    }

    public synchronized String getSimulationStatusLabel() {
        if (simulationThread == null || !isSimulationActive()) {
            return "STOPPED";
        }
        if (simulationService.isPaused()) {
            return "PAUSED (wait)";
        }
        return "RUNNING (" + simulationThread.getState() + ")";
    }

    public synchronized void startSimulation() {
        if (isSimulationActive()) {
            return;
        }
        this.simulationService = new SimulationService(inventoryManager, new Runnable() {
            @Override
            public void run() {
                refreshAllPanels();
            }
        });
        this.simulationThread = new Thread(simulationService, "StockHomeSimThread");
        this.simulationThread.setDaemon(true);
        this.simulationThread.start();
        setStatusMessage("Live customer simulation started on background thread.");
        refreshAllPanels();
    }

    public synchronized void pauseSimulation() {
        if (simulationService != null && simulationService.isRunning()) {
            simulationService.pauseSimulation();
            setStatusMessage("Simulation paused (worker thread waiting via Object.wait()).");
            refreshAllPanels();
        }
    }

    public synchronized void resumeSimulation() {
        if (simulationService != null && simulationService.isRunning()) {
            simulationService.resumeSimulation();
            setStatusMessage("Simulation resumed via Object.notifyAll().");
            refreshAllPanels();
        }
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
            }, "SimStopperThread").start();
        }
        setStatusMessage("Simulation stopped cleanly.");
        refreshAllPanels();
    }

    // =========================================================================
    // HEADER, NAVIGATION, SHORTCUTS & STATUS BAR
    // =========================================================================

    private JPanel createHeaderPanel() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(true);
        header.setBackground(Theme.headerBg());
        header.setPreferredSize(new Dimension(1100, 54));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.cardBorder()),
                new EmptyBorder(8, 16, 8, 16)));

        JPanel leftBrand = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        leftBrand.setOpaque(false);

        brandTitleLabel = new JLabel("STOCKHOME.");
        brandTitleLabel.setFont(Theme.FONT_TITLE);
        brandTitleLabel.setForeground(Theme.titleAccent());

        screenTitleLabel = new JLabel("|  Dashboard");
        screenTitleLabel.setFont(Theme.FONT_BODY_BOLD);
        screenTitleLabel.setForeground(Theme.textMuted());

        leftBrand.add(brandTitleLabel);
        leftBrand.add(screenTitleLabel);
        header.add(leftBrand, BorderLayout.WEST);

        JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        rightControls.setOpaque(false);

        bizScopeCombo = new JComboBox<String>(new String[]{"ALL BUSINESSES"});
        bizScopeCombo.setFont(Theme.FONT_SMALL);
        bizScopeCombo.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (updatingScopeCombos) return;
                Object sel = bizScopeCombo.getSelectedItem();
                String bizId = (sel == null || "ALL BUSINESSES".equals(sel.toString()))
                        ? "ALL" : sel.toString().split(" ")[0].trim();
                setScope(bizId, "ALL");
            }
        });

        outScopeCombo = new JComboBox<String>(new String[]{"ALL OUTLETS"});
        outScopeCombo.setFont(Theme.FONT_SMALL);
        outScopeCombo.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (updatingScopeCombos) return;
                Object sel = outScopeCombo.getSelectedItem();
                String outCode = (sel == null || "ALL OUTLETS".equals(sel.toString()))
                        ? "ALL" : sel.toString().split(" ")[0].trim();
                setScope(getActiveBusinessId(), outCode);
            }
        });

        bellBtn = Theme.createOutlineButton("Alerts (0)");
        bellBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showAlertsPopup();
            }
        });

        fontBtn = Theme.createOutlineButton("A+");
        fontBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                Theme.toggleFontSize();
                fontBtn.setText(Theme.isLargeFont() ? "A-" : "A+");
                refreshAllPanels();
            }
        });

        themeToggleBtn = Theme.createButton("Dark Mode", Theme.TEAL);
        themeToggleBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                Theme.toggleTheme();
                themeToggleBtn.setText(Theme.isDarkMode() ? "Light Mode" : "Dark Mode");
                refreshAllPanels();
            }
        });

        rightControls.add(bizScopeCombo);
        rightControls.add(outScopeCombo);
        rightControls.add(bellBtn);
        rightControls.add(fontBtn);
        rightControls.add(themeToggleBtn);
        header.add(rightControls, BorderLayout.EAST);

        return header;
    }

    private JPanel createStatusBar() {
        JPanel bar = new JPanel(new BorderLayout(16, 0));
        bar.setOpaque(true);
        bar.setBackground(Theme.headerBg());
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.cardBorder()),
                new EmptyBorder(6, 16, 6, 16)));

        bottomAlertsLabel = new JLabel("ALERTS: Checking outlet health...");
        bottomAlertsLabel.setFont(Theme.FONT_SMALL);
        bottomAlertsLabel.setForeground(Theme.RED_ALERT);
        bar.add(bottomAlertsLabel, BorderLayout.WEST);

        bottomStatusLabel = new JLabel("Ready");
        bottomStatusLabel.setFont(Theme.FONT_SMALL);
        bottomStatusLabel.setForeground(Theme.textMuted());
        bar.add(bottomStatusLabel, BorderLayout.EAST);

        return bar;
    }

    private void updateBottomAlerts() {
        if (bottomAlertsLabel == null) return;
        Set<String> alerts = inventoryManager.getActiveCriticalAlerts();
        if (alerts.isEmpty()) {
            bottomAlertsLabel.setText("ALERTS: All business outlets operating within safe thresholds.");
            bottomAlertsLabel.setForeground(Theme.GREEN_SAFE);
        } else {
            String first = alerts.iterator().next();
            bottomAlertsLabel.setText("CRITICAL (" + alerts.size() + "): " + first);
            bottomAlertsLabel.setForeground(Theme.RED_ALERT);
        }
    }

    private void updateBellBadge() {
        int critCount = inventoryManager.getActiveCriticalAlerts().size();
        bellBtn.setText("Alerts (" + critCount + ")");
        bellBtn.setForeground(critCount > 0 ? Theme.RED_ALERT : Theme.GREEN_SAFE);
    }

    private void showAlertsPopup() {
        JPopupMenu menu = new JPopupMenu();
        Set<String> alerts = inventoryManager.getActiveCriticalAlerts();
        if (alerts.isEmpty()) {
            JMenuItem healthy = new JMenuItem("All outlets healthy - 0 critical alerts");
            healthy.setEnabled(false);
            menu.add(healthy);
        } else {
            JMenuItem hdr = new JMenuItem("CRITICAL STOCK ALERTS (" + alerts.size() + "):");
            hdr.setEnabled(false);
            menu.add(hdr);
            menu.addSeparator();
            for (String a : alerts) {
                JMenuItem item = new JMenuItem(a);
                item.addActionListener(new ActionListener() {
                    @Override
                    public void actionPerformed(ActionEvent e) {
                        navigateTo("REORDERS", null);
                    }
                });
                menu.add(item);
            }
        }
        menu.show(bellBtn, 0, bellBtn.getHeight());
    }

    private void reloadScopeCombos() {
        if (bizScopeCombo == null || outScopeCombo == null) return;
        updatingScopeCombos = true;
        String activeBiz = getActiveBusinessId();
        String activeOut = getActiveOutletCode();

        bizScopeCombo.removeAllItems();
        bizScopeCombo.addItem("ALL BUSINESSES");
        int bIdx = 0;
        int idx = 1;
        for (Business b : inventoryManager.getBusinesses().values()) {
            bizScopeCombo.addItem(b.getBusinessId() + " - " + b.getName());
            if (b.getBusinessId().equalsIgnoreCase(activeBiz)) {
                bIdx = idx;
            }
            idx++;
        }
        bizScopeCombo.setSelectedIndex(bIdx);

        outScopeCombo.removeAllItems();
        outScopeCombo.addItem("ALL OUTLETS");
        int oIdx = 0;
        idx = 1;
        for (Outlet o : inventoryManager.getOutletsForBusiness(activeBiz)) {
            outScopeCombo.addItem(o.getOutletCode() + " - " + o.getName());
            if (o.getOutletCode().equalsIgnoreCase(activeOut)) {
                oIdx = idx;
            }
            idx++;
        }
        outScopeCombo.setSelectedIndex(oIdx);
        updatingScopeCombos = false;
    }

    private void installKeyboardShortcuts() {
        JComponent root = getRootPane();

        bindShortcut(root, "SHORTCUT_SALE", KeyStroke.getKeyStroke(KeyEvent.VK_S, InputEvent.CTRL_DOWN_MASK), new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                productsPanel.openRecordSaleDialog();
            }
        });

        bindShortcut(root, "SHORTCUT_RESTOCK", KeyStroke.getKeyStroke(KeyEvent.VK_R, InputEvent.CTRL_DOWN_MASK), new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                productsPanel.openRestockDialog();
            }
        });

        bindShortcut(root, "SHORTCUT_REFRESH", KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0), new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                refreshAllPanels();
                setStatusMessage("Refreshed all screens and reorder queues.");
            }
        });

        bindShortcut(root, "SHORTCUT_DASHBOARD", KeyStroke.getKeyStroke(KeyEvent.VK_D, InputEvent.CTRL_DOWN_MASK), new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                navigateTo("DASHBOARD", null);
            }
        });

        bindShortcut(root, "SHORTCUT_NETWORK", KeyStroke.getKeyStroke(KeyEvent.VK_M, InputEvent.CTRL_DOWN_MASK), new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                navigateTo("NETWORK", null);
            }
        });
    }

    private void bindShortcut(JComponent comp, String key, KeyStroke stroke, AbstractAction action) {
        comp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(stroke, key);
        comp.getActionMap().put(key, action);
    }

    public void navigateTo(String screenName, Object parameter) {
        cardLayout.show(contentPanel, screenName);
        sidebarPanel.setActiveScreen(screenName);
        screenTitleLabel.setText("|  " + getScreenLabel(screenName));

        if ("PRODUCTS".equals(screenName) && parameter instanceof String) {
            productsPanel.filterByOutlet((String) parameter);
        }

        refreshAllPanels();
    }

    private String getScreenLabel(String screenName) {
        if ("DASHBOARD".equals(screenName)) return "Dashboard";
        if ("NETWORK".equals(screenName)) return "Businesses, Outlets & Smart Transfers";
        if ("PRODUCTS".equals(screenName)) return "Outlet Inventory Catalog";
        if ("REORDERS".equals(screenName)) return "Priority Reorder Queue";
        if ("REPORTS".equals(screenName)) return "Reports & Demand Multiplier";
        if ("SIMULATION".equals(screenName)) return "Live Customer Simulation";
        if ("IMPORT_EXPORT".equals(screenName)) return "CSV Import / Export & MySQL DB";
        if ("HELP".equals(screenName)) return "How It Works & Formulas";
        return screenName;
    }
}
