package com.mall.ui.gui;

import com.mall.model.Outlet;
import com.mall.model.UrgencyLevel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.HashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;

/**
 * Simple Left Sidebar Navigation Panel using standard Swing JButtons and JLabels.
 */
public class SidebarPanel extends JPanel {

    private final MainFrame mainFrame;
    private final Map<String, JButton> navButtons = new HashMap<String, JButton>();
    private final JLabel healthStatusLabel;
    private String activeScreen = "DASHBOARD";

    public SidebarPanel(final MainFrame mainFrame) {
        this.mainFrame = mainFrame;

        setPreferredSize(new Dimension(228, 700));
        setLayout(new BorderLayout());
        setOpaque(true);
        setBackground(Theme.sidebarBg());
        setBorder(BorderFactory.createMatteBorder(0, 0, 0, 1, Theme.cardBorder()));

        // Brand Header
        JPanel brandPanel = new JPanel(new BorderLayout(0, 2));
        brandPanel.setOpaque(false);
        brandPanel.setBorder(new EmptyBorder(16, 14, 12, 14));

        JLabel logoLabel = new JLabel("STOCKHOME", SwingConstants.CENTER);
        logoLabel.setFont(Theme.FONT_HEADER);
        logoLabel.setForeground(Theme.titleAccent());
        brandPanel.add(logoLabel, BorderLayout.NORTH);

        JLabel subLabel = new JLabel("Multi-Business Predictor", SwingConstants.CENTER);
        subLabel.setFont(Theme.FONT_SMALL);
        subLabel.setForeground(Theme.accentText());
        brandPanel.add(subLabel, BorderLayout.SOUTH);

        add(brandPanel, BorderLayout.NORTH);

        // Navigation Button Stack
        JPanel navList = new JPanel(new GridLayout(0, 1, 0, 6));
        navList.setOpaque(false);
        navList.setBorder(new EmptyBorder(6, 12, 10, 12));

        String[][] items = {
            {"DASHBOARD", "Dashboard", "Go to Home Dashboard (Ctrl+D)"},
            {"NETWORK", "Businesses & Transfers", "View Businesses, Outlets & Transfers (Ctrl+M)"},
            {"PRODUCTS", "Inventory Catalog", "Search, Filter, Sell & Restock (Ctrl+S / Ctrl+R)"},
            {"REORDERS", "Reorder Queue", "View PriorityQueue Urgency Ranking"},
            {"REPORTS", "Reports & Matrix", "Demand Surge & 14-Day Reports"},
            {"SIMULATION", "Live Simulation", "Run Demand Simulation & Next Day"},
            {"IMPORT_EXPORT", "Import / Export & DB", "CSV File I/O & MySQL Persistence"},
            {"HELP", "How It Works", "Formulas & Shortcut Reference"}
        };

        for (int i = 0; i < items.length; i++) {
            navList.add(createNavButton(items[i][0], items[i][1], items[i][2]));
        }

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.add(navList, BorderLayout.NORTH);

        JScrollPane navScroll = new JScrollPane(wrapper);
        navScroll.setOpaque(false);
        navScroll.getViewport().setOpaque(false);
        navScroll.setBorder(BorderFactory.createEmptyBorder());
        add(navScroll, BorderLayout.CENTER);

        // Footer Health Badge
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.setBorder(new EmptyBorder(10, 12, 14, 12));

        healthStatusLabel = new JLabel("Health: OPTIMAL", SwingConstants.CENTER);
        healthStatusLabel.setFont(Theme.FONT_BODY_BOLD);
        healthStatusLabel.setForeground(Theme.GREEN_SAFE);
        healthStatusLabel.setOpaque(true);
        healthStatusLabel.setBackground(Theme.cardBg());
        healthStatusLabel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.cardBorder(), 1),
                new EmptyBorder(8, 8, 8, 8)));

        footer.add(healthStatusLabel, BorderLayout.CENTER);
        add(footer, BorderLayout.SOUTH);

        refreshData();
    }

    private JButton createNavButton(final String screenId, String label, String tooltip) {
        final JButton btn = new JButton(label);
        btn.setFont(Theme.FONT_BODY_BOLD);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setToolTipText(tooltip);
        btn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                mainFrame.navigateTo(screenId, null);
            }
        });
        navButtons.put(screenId, btn);
        return btn;
    }

    public void setActiveScreen(String screenId) {
        this.activeScreen = screenId;
        refreshStyles();
    }

    public void refreshData() {
        refreshStyles();
        updateHealthBadge();
    }

    private void refreshStyles() {
        setBackground(Theme.sidebarBg());
        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            boolean isActive = entry.getKey().equals(activeScreen);
            JButton btn = entry.getValue();
            btn.setFont(Theme.FONT_BODY_BOLD);
            if (isActive) {
                btn.setBackground(Theme.TEAL);
                btn.setForeground(Color.WHITE);
                btn.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Theme.GOLD, 1),
                        new EmptyBorder(9, 12, 9, 12)));
            } else {
                btn.setBackground(Theme.cardBg());
                btn.setForeground(Theme.text());
                btn.setBorder(BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(Theme.cardBorder(), 1),
                        new EmptyBorder(9, 12, 9, 12)));
            }
        }
        healthStatusLabel.setFont(Theme.FONT_BODY_BOLD);
        healthStatusLabel.setBackground(Theme.cardBg());
    }

    private void updateHealthBadge() {
        UrgencyLevel worst = UrgencyLevel.SAFE;
        for (Outlet outlet : mainFrame.getInventoryManager().getOutlets().values()) {
            UrgencyLevel oHealth = mainFrame.getInventoryManager().getOutletStockHealth(outlet);
            if (oHealth == UrgencyLevel.CRITICAL) {
                worst = UrgencyLevel.CRITICAL;
                break;
            } else if (oHealth == UrgencyLevel.WARNING) {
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
}
