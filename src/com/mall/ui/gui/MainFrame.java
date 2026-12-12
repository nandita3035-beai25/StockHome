package com.mall.ui.gui;

import com.mall.model.Product;
import com.mall.model.ReorderSuggestion;
import com.mall.service.InventoryManager;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.PriorityQueue;
import java.util.Set;
import javax.swing.AbstractAction;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

/**
 * Main Application Window for "Mall of Tomorrow" Graphical Interface.
 *
 * Features:
 * - Starts on Home Dashboard with 4 KPI cards, Top 5 Urgent, and custom Graphics2D charts
 * - Non-blocking ToastManager overlay and Notification Bell with critical alerts list
 * - Global keyboard shortcuts (Ctrl+S Sale, Ctrl+R Restock, F5 Refresh, Ctrl+D Dashboard, Ctrl+M Map)
 * - Guided Demo walkthrough button + Light/Dark theme + Font-size toggle
 */
public class MainFrame extends JFrame implements GuiMediator.Navigator, InventoryListener {

    private final GuiMediator mediator;
    private final SidebarPanel sidebarPanel;
    private final TickerPanel tickerPanel;
    private final JPanel contentPanel;
    private final java.awt.CardLayout cardLayout;
    private final ToastManager toastManager;

    // Screen Panels
    private DashboardPanel dashboardPanel;
    private MallMapPanel mallMapPanel;
    private ProductsPanel productsPanel;
    private ReorderPanel reorderPanel;
    private ReportsPanel reportsPanel;
    private SimulationPanel simulationPanel;
    private ImportExportPanel importExportPanel;
    private ThreadMonitorPanel threadMonitorPanel;
    private RaceConditionLabPanel raceLabPanel;
    private DatabaseBackupPanel databasePanel;
    private HelpPanel helpPanel;

    // Header Components
    private JLabel screenTitleLabel;
    private JLabel brandTitleLabel;
    private JLabel clockLabel;
    private JButton bellBtn;
    private JButton demoBtn;
    private JButton fontBtn;
    private JButton themeToggleBtn;

    private Timer guidedDemoTimer;
    private boolean demoRunning = false;

    public MainFrame(InventoryManager inventoryManager) {
        super("Mall of Tomorrow - Smart Inventory Demand Predictor");
        this.mediator = new GuiMediator(inventoryManager);
        this.mediator.setNavigator(this);
        this.mediator.addInventoryListener(this);

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1100, 700));
        setSize(1280, 820);
        setLocationRelativeTo(null);

        this.toastManager = new ToastManager(this);
        this.mediator.setToastListener(new GuiMediator.ToastListener() {
            @Override
            public void onToast(ToastManager.ToastType type, String title, String message) {
                toastManager.showToast(type, title, message);
            }
        });

        JPanel rootPanel = new JPanel(new BorderLayout());
        rootPanel.setBackground(Theme.bg());
        setContentPane(rootPanel);

        // 1. Top Header
        rootPanel.add(createHeaderPanel(), BorderLayout.NORTH);

        // 2. Left Sidebar
        sidebarPanel = new SidebarPanel(mediator);
        rootPanel.add(sidebarPanel, BorderLayout.WEST);

        // 3. Center Screen Area (CardLayout)
        cardLayout = new java.awt.CardLayout();
        contentPanel = new JPanel(cardLayout);
        contentPanel.setOpaque(false);

        dashboardPanel = new DashboardPanel(mediator);
        mallMapPanel = new MallMapPanel(mediator);
        productsPanel = new ProductsPanel(mediator);
        reorderPanel = new ReorderPanel(mediator);
        reportsPanel = new ReportsPanel(mediator);
        simulationPanel = new SimulationPanel(mediator);
        importExportPanel = new ImportExportPanel(mediator);
        threadMonitorPanel = new ThreadMonitorPanel(mediator);
        raceLabPanel = new RaceConditionLabPanel(mediator);
        databasePanel = new DatabaseBackupPanel(mediator);
        helpPanel = new HelpPanel();

        contentPanel.add(dashboardPanel, "DASHBOARD");
        contentPanel.add(mallMapPanel, "MALL_MAP");
        contentPanel.add(productsPanel, "PRODUCTS");
        contentPanel.add(reorderPanel, "REORDERS");
        contentPanel.add(reportsPanel, "REPORTS");
        contentPanel.add(simulationPanel, "SIMULATION");
        contentPanel.add(importExportPanel, "IMPORT_EXPORT");
        contentPanel.add(threadMonitorPanel, "THREADS");
        contentPanel.add(raceLabPanel, "RACE_LAB");
        contentPanel.add(databasePanel, "DATABASE");
        contentPanel.add(helpPanel, "HELP");

        rootPanel.add(contentPanel, BorderLayout.CENTER);

        // 4. Bottom Ticker Bar
        tickerPanel = new TickerPanel(mediator);
        rootPanel.add(tickerPanel, BorderLayout.SOUTH);

        installKeyboardShortcuts();

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (guidedDemoTimer != null && guidedDemoTimer.isRunning()) {
                    guidedDemoTimer.stop();
                }
                mediator.stopSimulation();
            }
        });

        Theme.addThemeChangeListener(new Runnable() {
            @Override
            public void run() {
                getContentPane().setBackground(Theme.bg());
                brandTitleLabel.setFont(Theme.FONT_TITLE);
                brandTitleLabel.setForeground(Theme.titleAccent());
                screenTitleLabel.setFont(Theme.FONT_BODY_BOLD);
                screenTitleLabel.setForeground(Theme.textMuted());
                clockLabel.setFont(Theme.FONT_MONO);
                clockLabel.setForeground(Theme.accentText());
                updateThemeButtonText();
                updateBellBadge();
                revalidate();
                repaint();
            }
        });

        // Start on Home Dashboard
        navigateTo("DASHBOARD", null);
        updateBellBadge();
    }

    private JPanel createHeaderPanel() {
        JPanel header = new JPanel(new BorderLayout()) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(Theme.headerBg());
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.setColor(Theme.cardBorder());
                g2.drawLine(0, getHeight() - 1, getWidth(), getHeight() - 1);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        header.setPreferredSize(new Dimension(1100, 56));
        header.setBorder(new EmptyBorder(8, 18, 8, 18));

        // Left Branding + Active Screen Title
        JPanel leftBrand = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        leftBrand.setOpaque(false);
        brandTitleLabel = new JLabel("MALL OF TOMORROW");
        brandTitleLabel.setFont(Theme.FONT_TITLE);
        brandTitleLabel.setForeground(Theme.titleAccent());

        screenTitleLabel = new JLabel("|  Executive Dashboard");
        screenTitleLabel.setFont(Theme.FONT_BODY_BOLD);
        screenTitleLabel.setForeground(Theme.textMuted());

        leftBrand.add(brandTitleLabel);
        leftBrand.add(screenTitleLabel);
        header.add(leftBrand, BorderLayout.WEST);

        // Right Controls: Clock, Guided Demo, Bell, Font Size, Theme Toggle
        JPanel rightControls = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 2));
        rightControls.setOpaque(false);

        clockLabel = new JLabel();
        clockLabel.setFont(Theme.FONT_MONO);
        clockLabel.setForeground(Theme.accentText());
        updateClock();

        Timer clockTimer = new Timer(1000, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                updateClock();
            }
        });
        clockTimer.start();

        demoBtn = Theme.createButton("Guided Demo", Theme.INDIGO);
        demoBtn.setToolTipText("Run automated 4-step walkthrough: Sale -> Stockout -> Reorder -> Restock");
        demoBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                runGuidedDemo();
            }
        });

        bellBtn = Theme.createOutlineButton("Alerts (0)");
        bellBtn.setIcon(Theme.createNavIcon("BELL", Theme.RED_ALERT));
        bellBtn.setToolTipText("View list of active Critical Stock Alerts");
        bellBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showAlertsPopup();
            }
        });

        fontBtn = Theme.createOutlineButton(Theme.isLargeFont() ? "A-" : "A+");
        fontBtn.setToolTipText("Toggle larger readable font size");
        fontBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                Theme.toggleFontSize();
                fontBtn.setText(Theme.isLargeFont() ? "A-" : "A+");
            }
        });

        themeToggleBtn = Theme.createButton("Light Mode", new Color(60, 80, 110));
        themeToggleBtn.setToolTipText("Switch between Dark Mode and Light Mode");
        updateThemeButtonText();
        themeToggleBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                Theme.toggleTheme();
            }
        });

        rightControls.add(clockLabel);
        rightControls.add(demoBtn);
        rightControls.add(bellBtn);
        rightControls.add(fontBtn);
        rightControls.add(themeToggleBtn);
        header.add(rightControls, BorderLayout.EAST);

        return header;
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
                mediator.notifyInventoryUpdated();
                mediator.showToast(ToastManager.ToastType.INFO, "Refreshed", "All dashboards, charts, and queues updated.");
            }
        });

        bindShortcut(root, "SHORTCUT_DASHBOARD", KeyStroke.getKeyStroke(KeyEvent.VK_D, InputEvent.CTRL_DOWN_MASK), new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                navigateTo("DASHBOARD", null);
            }
        });

        bindShortcut(root, "SHORTCUT_MAP", KeyStroke.getKeyStroke(KeyEvent.VK_M, InputEvent.CTRL_DOWN_MASK), new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                navigateTo("MALL_MAP", null);
            }
        });
    }

    private void bindShortcut(JComponent comp, String key, KeyStroke stroke, AbstractAction action) {
        comp.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(stroke, key);
        comp.getActionMap().put(key, action);
    }

    private void showAlertsPopup() {
        JPopupMenu menu = new JPopupMenu();
        Set<String> alerts = mediator.getInventoryManager().getActiveCriticalAlerts();
        if (alerts.isEmpty()) {
            JMenuItem healthy = new JMenuItem("All boutiques optimal — 0 critical alerts");
            healthy.setEnabled(false);
            menu.add(healthy);
        } else {
            JMenuItem hdr = new JMenuItem("CRITICAL STOCK ALERTS (" + alerts.size() + ") - Click to Reorder:");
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

    private void runGuidedDemo() {
        if (demoRunning) {
            if (guidedDemoTimer != null) guidedDemoTimer.stop();
            demoRunning = false;
            demoBtn.setText("Guided Demo");
            mediator.showToast(ToastManager.ToastType.INFO, "Demo Stopped", "Guided walkthrough cancelled.");
            return;
        }

        demoRunning = true;
        demoBtn.setText("Stop Demo");
        final int[] step = {0};
        final String[] targetSku = {"F101"};
        final int[] restockQty = {30};

        // Pick top urgent SKU or fallback to F101
        PriorityQueue<ReorderSuggestion> pq = mediator.getInventoryManager().generateUrgencyQueue();
        if (!pq.isEmpty()) {
            ReorderSuggestion top = pq.peek();
            targetSku[0] = top.getProduct().getId();
            restockQty[0] = Math.max(25, top.getSuggestedQuantity());
        }

        guidedDemoTimer = new Timer(2200, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                step[0]++;
                if (step[0] == 1) {
                    navigateTo("PRODUCTS", null);
                    try {
                        Product p = mediator.getInventoryManager().getProductById(targetSku[0]);
                        int sellQty = Math.min(2, Math.max(1, p.getStock()));
                        if (p.getStock() > 0) {
                            mediator.getInventoryManager().recordSale(targetSku[0], sellQty);
                            mediator.notifyInventoryUpdated();
                        }
                        mediator.showToast(ToastManager.ToastType.INFO, "Demo 1/4: Sale Recorded",
                                "Sold " + sellQty + "x " + p.getName() + " [" + targetSku[0] + "].");
                    } catch (Exception ex) {
                        mediator.showToast(ToastManager.ToastType.WARNING, "Demo 1/4: Stockout", ex.getMessage());
                    }
                } else if (step[0] == 2) {
                    navigateTo("MALL_MAP", null);
                    mediator.showToast(ToastManager.ToastType.WARNING, "Demo 2/4: Stockout Risk Alert",
                            "Critical shops pulse red on the 2D Mall Floorplan.");
                } else if (step[0] == 3) {
                    navigateTo("REORDERS", null);
                    mediator.showToast(ToastManager.ToastType.INFO, "Demo 3/4: Min-Heap Reorder Queue",
                            "PriorityQueue ranks lowest days-left SKU [" + targetSku[0] + "] at top.");
                } else if (step[0] == 4) {
                    try {
                        mediator.getInventoryManager().restockProduct(targetSku[0], restockQty[0]);
                        String zone = InventoryDialogs.findZoneForProduct(mediator, targetSku[0]);
                        navigateTo("MALL_MAP", null);
                        mediator.dispatchDeliveryTruck(zone);
                        mediator.notifyInventoryUpdated();
                        mediator.showToast(ToastManager.ToastType.SUCCESS, "Demo 4/4: Restock Dispatched",
                                "Added +" + restockQty[0] + " units & sent courier to " + zone + "!");
                    } catch (Exception ex) {
                        mediator.showToast(ToastManager.ToastType.ERROR, "Demo Error", ex.getMessage());
                    }
                } else {
                    guidedDemoTimer.stop();
                    demoRunning = false;
                    demoBtn.setText("Guided Demo");
                    navigateTo("DASHBOARD", null);
                }
            }
        });
        guidedDemoTimer.setInitialDelay(150);
        guidedDemoTimer.start();
    }

    private void updateClock() {
        SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss");
        clockLabel.setText("MALL " + sdf.format(new Date()));
    }

    private void updateThemeButtonText() {
        themeToggleBtn.setText(Theme.isDarkMode() ? "Light Mode" : "Dark Mode");
    }

    private void updateBellBadge() {
        int critCount = mediator.getInventoryManager().getActiveCriticalAlerts().size();
        bellBtn.setText("Alerts (" + critCount + ")");
        bellBtn.setIcon(Theme.createNavIcon("BELL", critCount > 0 ? Theme.RED_ALERT : Theme.GREEN_SAFE));
    }

    @Override
    public void onInventoryUpdated() {
        updateBellBadge();
    }

    @Override
    public void navigateTo(String screenName, Object parameter) {
        cardLayout.show(contentPanel, screenName);
        sidebarPanel.setActiveScreen(screenName);
        screenTitleLabel.setText("|  " + getScreenLabel(screenName));

        if ("PRODUCTS".equals(screenName) && parameter instanceof String) {
            productsPanel.filterByZone((String) parameter);
        }

        mediator.notifyInventoryUpdated();
    }

    private String getScreenLabel(String screenName) {
        if ("DASHBOARD".equals(screenName)) return "Executive Dashboard";
        if ("MALL_MAP".equals(screenName)) return "2D Interactive Mall Floorplan";
        if ("PRODUCTS".equals(screenName)) return "Products & POS Catalog";
        if ("REORDERS".equals(screenName)) return "Smart Reorder Queue (Min-Heap)";
        if ("REPORTS".equals(screenName)) return "Strategic Reports & Multiplier";
        if ("SIMULATION".equals(screenName)) return "Multi-Threaded Footfall Simulation";
        if ("IMPORT_EXPORT".equals(screenName)) return "CSV Import & Export";
        if ("THREADS".equals(screenName)) return "Live JVM Thread Monitor";
        if ("RACE_LAB".equals(screenName)) return "Concurrency & Race Condition Lab";
        if ("DATABASE".equals(screenName)) return "Data Store Status & Backup";
        if ("HELP".equals(screenName)) return "How It Works & Formulas";
        return screenName;
    }
}
