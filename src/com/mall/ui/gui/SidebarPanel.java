package com.mall.ui.gui;

import com.mall.model.ShopZone;
import com.mall.model.UrgencyLevel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;

/**
 * Modern Left Sidebar Navigation Panel for Mall of Tomorrow.
 * Features unified vector icons, active highlight bar, tooltips, and live mall health badge.
 */
public class SidebarPanel extends JPanel implements InventoryListener {

    private static class NavItemMeta {
        final JLabel titleLbl;
        final JLabel subLbl;
        final JLabel iconLbl;
        final String iconKind;

        NavItemMeta(JLabel titleLbl, JLabel subLbl, JLabel iconLbl, String iconKind) {
            this.titleLbl = titleLbl;
            this.subLbl = subLbl;
            this.iconLbl = iconLbl;
            this.iconKind = iconKind;
        }
    }

    private final GuiMediator mediator;
    private final Map<String, JButton> navButtons = new HashMap<String, JButton>();
    private final List<NavItemMeta> navMetas = new ArrayList<NavItemMeta>();
    private String activeScreen = "DASHBOARD";
    private JLabel healthStatusLabel;
    private JLabel logoLabel;
    private JLabel subLabel;

    public SidebarPanel(final GuiMediator mediator) {
        this.mediator = mediator;
        mediator.addInventoryListener(this);

        setPreferredSize(new Dimension(232, 700));
        setLayout(new BorderLayout());
        setOpaque(false);

        // Brand Header
        JPanel brandPanel = new JPanel(new BorderLayout(0, 2));
        brandPanel.setOpaque(false);
        brandPanel.setBorder(new EmptyBorder(16, 16, 12, 16));

        logoLabel = new JLabel("MALL OF TOMORROW");
        logoLabel.setFont(Theme.FONT_HEADER);
        logoLabel.setForeground(Theme.titleAccent());
        logoLabel.setHorizontalAlignment(SwingConstants.CENTER);
        brandPanel.add(logoLabel, BorderLayout.NORTH);

        subLabel = new JLabel("Smart Inventory Predictor");
        subLabel.setFont(Theme.FONT_SMALL);
        subLabel.setForeground(Theme.accentText());
        subLabel.setHorizontalAlignment(SwingConstants.CENTER);
        brandPanel.add(subLabel, BorderLayout.SOUTH);

        add(brandPanel, BorderLayout.NORTH);

        // Scrollable Navigation Buttons List
        JPanel navList = new JPanel(new GridBagLayout());
        navList.setOpaque(false);
        navList.setBorder(new EmptyBorder(4, 12, 8, 12));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, 5, 0);

        String[][] items = {
            {"DASHBOARD", "Dashboard", "KPIs, Urgent Top 5 & Charts", "Go to Home Dashboard (Ctrl+D)"},
            {"MALL_MAP", "Mall Map", "Interactive Floorplan & Alerts", "View 2D Floorplan (Ctrl+M)"},
            {"PRODUCTS", "Products & POS", "Search, Filter, Sell & Restock", "Catalog & Inventory Actions (Ctrl+S / Ctrl+R)"},
            {"REORDERS", "Reorder Queue", "Min-Heap Urgency Ranking", "View Priority Reorder Queue"},
            {"REPORTS", "Reports & Matrix", "Demand Surge & 14-Day Matrix", "Velocity Reports & Multiplier"},
            {"SIMULATION", "Live Simulation", "Footfall Traffic & Close Day", "Run Customer Traffic Thread"},
            {"IMPORT_EXPORT", "Import / Export", "CSV Catalog Import & Summary", "Import or Export Catalog CSV"},
            {"THREADS", "Thread Monitor", "Live JVM Thread.getState()", "Inspect Active Threads"},
            {"RACE_LAB", "Race Condition Lab", "Sync vs Unsynced Concurrency", "Test Concurrency & Locking"},
            {"DATABASE", "Data & Backup", "Store Stats & Snapshot Backup", "Check Store Status & Backup"},
            {"HELP", "How It Works", "Formulas & Shortcut Guide", "Plain-Word Formulas & Help"}
        };

        for (int i = 0; i < items.length; i++) {
            gbc.gridy = i;
            navList.add(createNavButton(items[i][0], items[i][1], items[i][2], items[i][3]), gbc);
        }

        // Push items to top
        gbc.gridy = items.length;
        gbc.weighty = 1.0;
        JPanel spacer = new JPanel();
        spacer.setOpaque(false);
        navList.add(spacer, gbc);

        JScrollPane navScroll = new JScrollPane(navList);
        navScroll.setOpaque(false);
        navScroll.getViewport().setOpaque(false);
        navScroll.setBorder(BorderFactory.createEmptyBorder());
        navScroll.getVerticalScrollBar().setUnitIncrement(12);
        add(navScroll, BorderLayout.CENTER);

        // Footer Health Badge
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(10, 14, 14, 14));

        healthStatusLabel = new JLabel("Mall Health: OPTIMAL", SwingConstants.CENTER);
        healthStatusLabel.setFont(Theme.FONT_BODY_BOLD);
        healthStatusLabel.setForeground(Theme.GREEN_SAFE);
        healthStatusLabel.setBorder(new EmptyBorder(6, 8, 6, 8));
        healthStatusLabel.setToolTipText("Worst-case stock health across all 4 mall zones");

        footer.add(healthStatusLabel, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        Theme.addThemeChangeListener(new Runnable() {
            @Override
            public void run() {
                refreshThemeStyles();
            }
        });

        updateHealthBadge();
    }

    private JButton createNavButton(final String screenId, final String title, final String subtitle, String tooltip) {
        final JButton btn = new JButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                boolean isActive = screenId.equals(activeScreen);
                if (isActive) {
                    g2.setColor(Theme.isDarkMode() ? new Color(24, 42, 72) : new Color(214, 228, 248));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), Theme.RADIUS_BTN, Theme.RADIUS_BTN);

                    g2.setColor(Theme.titleAccent());
                    g2.fillRoundRect(2, 6, 4, getHeight() - 12, 4, 4);
                } else if (getModel().isRollover()) {
                    g2.setColor(Theme.isDarkMode() ? new Color(18, 28, 46) : new Color(224, 231, 242));
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), Theme.RADIUS_BTN, Theme.RADIUS_BTN);
                }

                g2.dispose();
                super.paintComponent(g);
            }
        };

        btn.setLayout(new BorderLayout(10, 0));
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(7, 12, 7, 10));
        btn.setToolTipText(tooltip);

        JLabel iconLbl = new JLabel(Theme.createNavIcon(screenId, screenId.equals(activeScreen) ? Theme.titleAccent() : Theme.textMuted()));
        btn.add(iconLbl, BorderLayout.WEST);

        JPanel textCol = new JPanel(new BorderLayout(0, 1));
        textCol.setOpaque(false);

        JLabel lblTitle = new JLabel(title);
        lblTitle.setFont(Theme.FONT_BODY_BOLD);
        lblTitle.setForeground(Theme.text());

        JLabel lblSub = new JLabel(subtitle);
        lblSub.setFont(Theme.FONT_SMALL);
        lblSub.setForeground(Theme.textMuted());

        textCol.add(lblTitle, BorderLayout.NORTH);
        textCol.add(lblSub, BorderLayout.SOUTH);
        btn.add(textCol, BorderLayout.CENTER);

        navMetas.add(new NavItemMeta(lblTitle, lblSub, iconLbl, screenId));

        btn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                setActiveScreen(screenId);
                mediator.navigateTo(screenId, null);
            }
        });

        navButtons.put(screenId, btn);
        return btn;
    }

    private void refreshThemeStyles() {
        logoLabel.setFont(Theme.FONT_HEADER);
        logoLabel.setForeground(Theme.titleAccent());
        subLabel.setFont(Theme.FONT_SMALL);
        subLabel.setForeground(Theme.accentText());
        healthStatusLabel.setFont(Theme.FONT_BODY_BOLD);

        for (NavItemMeta meta : navMetas) {
            boolean isActive = meta.iconKind.equals(activeScreen);
            meta.titleLbl.setFont(Theme.FONT_BODY_BOLD);
            meta.titleLbl.setForeground(isActive ? Theme.titleAccent() : Theme.text());
            meta.subLbl.setFont(Theme.FONT_SMALL);
            meta.subLbl.setForeground(Theme.textMuted());
            meta.iconLbl.setIcon(Theme.createNavIcon(meta.iconKind, isActive ? Theme.titleAccent() : Theme.textMuted()));
        }
        repaint();
    }

    public void setActiveScreen(String screenId) {
        this.activeScreen = screenId;
        refreshThemeStyles();
    }

    @Override
    public void onInventoryUpdated() {
        updateHealthBadge();
    }

    private void updateHealthBadge() {
        UrgencyLevel worst = UrgencyLevel.SAFE;
        for (ShopZone zone : mediator.getInventoryManager().getZones().values()) {
            UrgencyLevel zHealth = mediator.getInventoryManager().getZoneStockHealth(zone);
            if (zHealth == UrgencyLevel.CRITICAL) {
                worst = UrgencyLevel.CRITICAL;
                break;
            } else if (zHealth == UrgencyLevel.WARNING) {
                worst = UrgencyLevel.WARNING;
            }
        }

        if (worst == UrgencyLevel.CRITICAL) {
            healthStatusLabel.setText("Health: CRITICAL");
            healthStatusLabel.setForeground(Theme.RED_ALERT);
        } else if (worst == UrgencyLevel.WARNING) {
            healthStatusLabel.setText("Health: WARNING");
            healthStatusLabel.setForeground(Theme.YELLOW_WARN);
        } else {
            healthStatusLabel.setText("Health: OPTIMAL");
            healthStatusLabel.setForeground(Theme.GREEN_SAFE);
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setColor(Theme.sidebarBg());
        g2.fillRect(0, 0, getWidth(), getHeight());

        g2.setColor(Theme.cardBorder());
        g2.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight());
        g2.dispose();
        super.paintComponent(g);
    }
}
