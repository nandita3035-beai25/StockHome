package com.mall.ui.gui;

import com.mall.model.Business;
import com.mall.model.Outlet;
import com.mall.model.Product;
import com.mall.model.ReorderSuggestion;
import com.mall.model.UrgencyLevel;
import com.mall.service.InventoryManager;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.List;
import java.util.PriorityQueue;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/**
 * Home Screen: Executive Inventory Dashboard using standard Swing components.
 *
 * Shows:
 * - 4 KPI summary cards (Total Products, Critical Alerts, Warning Buffer, Today's Sales)
 * - Top 5 Urgent Items pulled from PriorityQueue with quick Sell & Restock actions
 * - Outlet Comparison table (On-Hand Stock vs. 14-Day Sales Velocity)
 */
public class DashboardPanel extends JPanel {

    private final MainFrame mainFrame;

    private final JLabel lblValProducts;
    private final JLabel lblValCritical;
    private final JLabel lblValWarning;
    private final JLabel lblValTodaysSales;

    private final JPanel urgentRowsContainer;
    private final DefaultTableModel outletSummaryModel;
    private final JTable outletSummaryTable;

    public DashboardPanel(final MainFrame mainFrame) {
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout(0, Theme.SPACE_MD));
        setOpaque(false);
        setBorder(new EmptyBorder(Theme.SPACE_MD, Theme.SPACE_LG, Theme.SPACE_MD, Theme.SPACE_LG));

        // 1. Top KPI Summary Cards Row (4 Cards)
        JPanel kpiRow = new JPanel(new GridLayout(1, 4, Theme.SPACE_MD, 0));
        kpiRow.setOpaque(false);

        lblValProducts = new JLabel("0", SwingConstants.CENTER);
        lblValCritical = new JLabel("0", SwingConstants.CENTER);
        lblValWarning = new JLabel("0", SwingConstants.CENTER);
        lblValTodaysSales = new JLabel("0", SwingConstants.CENTER);

        kpiRow.add(createKpiCard("TOTAL PRODUCTS", lblValProducts, Theme.TEAL, "Products in selected view"));
        kpiRow.add(createKpiCard("CRITICAL ALERTS", lblValCritical, Theme.RED_ALERT, "Stockout in <= 2 days"));
        kpiRow.add(createKpiCard("WARNING BUFFER", lblValWarning, Theme.YELLOW_WARN, "Stockout in 3-5 days"));
        kpiRow.add(createKpiCard("TODAY'S SALES", lblValTodaysSales, Theme.INDIGO, "Units sold today"));

        add(kpiRow, BorderLayout.NORTH);

        // 2. Scrollable Body (Top 5 Urgent + Outlet Summary Table)
        JPanel body = new JPanel(new GridBagLayout());
        body.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, Theme.SPACE_MD, 0);

        // 2A. Top 5 Urgent Items Card
        JPanel urgentCard = Theme.createCard();
        urgentCard.setLayout(new BorderLayout(0, Theme.SPACE_SM));

        JPanel urgentHeader = new JPanel(new BorderLayout());
        urgentHeader.setOpaque(false);
        JLabel urgentTitle = new JLabel("TOP 5 URGENT ITEMS (PRIORITY QUEUE)");
        urgentTitle.setFont(Theme.FONT_HEADER);
        urgentTitle.setForeground(Theme.titleAccent());
        urgentHeader.add(urgentTitle, BorderLayout.WEST);

        JButton viewAllBtn = Theme.createOutlineButton("Open Reorder Queue ->");
        viewAllBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                mainFrame.navigateTo("REORDERS", null);
            }
        });
        urgentHeader.add(viewAllBtn, BorderLayout.EAST);
        urgentCard.add(urgentHeader, BorderLayout.NORTH);

        urgentRowsContainer = new JPanel(new GridLayout(0, 1, 0, 6));
        urgentRowsContainer.setOpaque(false);
        urgentCard.add(urgentRowsContainer, BorderLayout.CENTER);

        gbc.gridy = 0;
        body.add(urgentCard, gbc);

        // 2B. Outlet Comparison Table Card
        JPanel outletCard = Theme.createCard();
        outletCard.setLayout(new BorderLayout(0, Theme.SPACE_SM));

        JPanel outletHeader = new JPanel(new BorderLayout());
        outletHeader.setOpaque(false);
        JLabel outletTitle = new JLabel("OUTLET STOCK & 14-DAY DEMAND OVERVIEW");
        outletTitle.setFont(Theme.FONT_HEADER);
        outletTitle.setForeground(Theme.titleAccent());
        outletHeader.add(outletTitle, BorderLayout.WEST);

        JButton transfersBtn = Theme.createOutlineButton("Smart Transfers ->");
        transfersBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                mainFrame.navigateTo("NETWORK", null);
            }
        });
        outletHeader.add(transfersBtn, BorderLayout.EAST);
        outletCard.add(outletHeader, BorderLayout.NORTH);

        String[] cols = {"Outlet Code", "Outlet Name", "Business", "Products", "On-Hand Stock", "14d Sales", "Health"};
        outletSummaryModel = new DefaultTableModel(cols, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        outletSummaryTable = new JTable(outletSummaryModel);
        Theme.styleTable(outletSummaryTable);
        JScrollPane tableScroll = new JScrollPane(outletSummaryTable);
        tableScroll.setPreferredSize(new Dimension(700, 220));
        Theme.styleScrollPane(tableScroll);
        outletCard.add(tableScroll, BorderLayout.CENTER);

        gbc.gridy = 1;
        gbc.insets = new Insets(0, 0, 0, 0);
        body.add(outletCard, gbc);

        JScrollPane mainScroll = new JScrollPane(body);
        mainScroll.setOpaque(false);
        mainScroll.getViewport().setOpaque(false);
        mainScroll.setBorder(BorderFactory.createEmptyBorder());
        mainScroll.getVerticalScrollBar().setUnitIncrement(16);
        add(mainScroll, BorderLayout.CENTER);

        refreshData();
    }

    private JPanel createKpiCard(String title, JLabel valLabel, Color accent, String subtitle) {
        JPanel card = Theme.createCard();
        card.setLayout(new BorderLayout(0, 6));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 1, 1, 1, accent),
                new EmptyBorder(Theme.SPACE_SM, Theme.SPACE_MD, Theme.SPACE_SM, Theme.SPACE_MD)));

        JLabel titleLbl = new JLabel(title, SwingConstants.CENTER);
        titleLbl.setFont(Theme.FONT_SMALL);
        titleLbl.setForeground(Theme.textMuted());
        card.add(titleLbl, BorderLayout.NORTH);

        valLabel.setFont(new Font("Segoe UI", Font.BOLD, 30));
        valLabel.setForeground(accent);
        card.add(valLabel, BorderLayout.CENTER);

        JLabel subLbl = new JLabel(subtitle, SwingConstants.CENTER);
        subLbl.setFont(Theme.FONT_SMALL);
        subLbl.setForeground(Theme.textMuted());
        card.add(subLbl, BorderLayout.SOUTH);

        return card;
    }

    public void refreshData() {
        calculateMetrics();
        refreshUrgentItems();
        refreshOutletTable();
    }

    private void calculateMetrics() {
        InventoryManager mgr = mainFrame.getInventoryManager();
        List<Product> scoped = mgr.getScopedProducts(mainFrame.getActiveBusinessId(), mainFrame.getActiveOutletCode());

        int crit = 0;
        int warn = 0;
        int todaySold = 0;

        for (int i = 0; i < scoped.size(); i++) {
            Product p = scoped.get(i);
            todaySold += p.getTodaysSales();
            int days = mgr.getDemandPredictor().estimateDaysUntilStockout(p);
            if (days <= 2) {
                crit++;
            } else if (days <= 5) {
                warn++;
            }
        }

        lblValProducts.setText(String.valueOf(scoped.size()));
        lblValCritical.setText(String.valueOf(crit));
        lblValWarning.setText(String.valueOf(warn));
        lblValTodaysSales.setText(String.valueOf(todaySold));
    }

    private void refreshUrgentItems() {
        urgentRowsContainer.removeAll();
        PriorityQueue<ReorderSuggestion> pq = mainFrame.getInventoryManager().generateUrgencyQueue(
                mainFrame.getActiveBusinessId(), mainFrame.getActiveOutletCode());
        int shown = 0;

        while (!pq.isEmpty() && shown < 5) {
            final ReorderSuggestion sug = pq.poll();
            final Product p = sug.getProduct();
            shown++;

            JPanel row = new JPanel(new BorderLayout(12, 0));
            row.setOpaque(true);
            row.setBackground(Theme.inputBg());
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Theme.cardBorder(), 1),
                    new EmptyBorder(6, 12, 6, 10)));

            JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
            left.setOpaque(false);

            JLabel rankLbl = new JLabel("#" + shown);
            rankLbl.setFont(Theme.FONT_BODY_BOLD);
            rankLbl.setForeground(Theme.titleAccent());

            UrgencyLevel lvl = sug.getUrgency();
            Color badgeCol = lvl == UrgencyLevel.CRITICAL ? Theme.RED_ALERT
                    : (lvl == UrgencyLevel.WARNING ? Theme.YELLOW_WARN : Theme.GREEN_SAFE);
            JLabel badgeLbl = new JLabel(lvl.getLabel());
            badgeLbl.setFont(Theme.FONT_SMALL);
            badgeLbl.setForeground(badgeCol);
            badgeLbl.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(badgeCol, 1),
                    new EmptyBorder(2, 6, 2, 6)));

            String daysTxt = sug.getDaysUntilStockout() >= 999 ? "No Sales" : (sug.getDaysUntilStockout() + "d left");
            JLabel nameLbl = new JLabel("[" + p.getId() + "] " + p.getName() + "  |  Stock: " + p.getStock() + "  (" + daysTxt + ")");
            nameLbl.setFont(Theme.FONT_BODY);
            nameLbl.setForeground(Theme.text());

            left.add(rankLbl);
            left.add(badgeLbl);
            left.add(nameLbl);
            row.add(left, BorderLayout.CENTER);

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            actions.setOpaque(false);

            JButton sellBtn = Theme.createButton("Sell", Theme.GREEN_SAFE);
            sellBtn.setFont(Theme.FONT_SMALL);
            sellBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    InventoryDialogs.showRecordSaleDialog(DashboardPanel.this, mainFrame, p.getId());
                }
            });

            JButton restockBtn = Theme.createButton("Restock", Theme.TEAL);
            restockBtn.setFont(Theme.FONT_SMALL);
            restockBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    InventoryDialogs.showRestockDialog(DashboardPanel.this, mainFrame, p.getId());
                }
            });

            actions.add(sellBtn);
            actions.add(restockBtn);
            row.add(actions, BorderLayout.EAST);

            urgentRowsContainer.add(row);
        }

        if (shown == 0) {
            JLabel emptyLbl = new JLabel("No products found in this scope.", SwingConstants.CENTER);
            emptyLbl.setFont(Theme.FONT_BODY);
            emptyLbl.setForeground(Theme.textMuted());
            urgentRowsContainer.add(emptyLbl);
        }

        urgentRowsContainer.revalidate();
        urgentRowsContainer.repaint();
    }

    private void refreshOutletTable() {
        outletSummaryModel.setRowCount(0);
        InventoryManager mgr = mainFrame.getInventoryManager();
        String activeBiz = mainFrame.getActiveBusinessId();
        String activeOut = mainFrame.getActiveOutletCode();

        for (Outlet outlet : mgr.getOutletsForBusiness(activeBiz)) {
            if (!"ALL".equals(activeOut) && !outlet.getOutletCode().equalsIgnoreCase(activeOut)) {
                continue;
            }
            Business biz = mgr.getBusinesses().get(outlet.getBusinessId());
            String bizName = biz != null ? biz.getName() : outlet.getBusinessId();

            int skus = 0;
            int totalStock = 0;
            int totalSales14 = 0;
            for (Product p : outlet.getAllProducts()) {
                skus++;
                totalStock += p.getStock();
                List<Integer> hist = p.getSalesHistory();
                for (int i = 0; i < hist.size(); i++) {
                    totalSales14 += hist.get(i);
                }
            }
            UrgencyLevel health = mgr.getOutletStockHealth(outlet);

            outletSummaryModel.addRow(new Object[]{
                outlet.getOutletCode(),
                outlet.getName(),
                bizName,
                skus,
                totalStock,
                totalSales14,
                health.getLabel()
            });
        }
    }
}
