package com.mall.ui.gui;

import com.mall.model.Business;
import com.mall.model.Outlet;
import com.mall.model.StockTransfer;
import com.mall.model.TransferRecommendation;
import com.mall.model.UrgencyLevel;
import com.mall.service.InventoryManager;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

/**
 * Architectural Multi-Business & Multi-Outlet Portfolio + Smart Stock Transfers Screen.
 * Replaces the shopping mall floorplan completely.
 */
public class BusinessNetworkPanel extends JPanel implements InventoryListener {

    private final GuiMediator mediator;
    private final JPanel businessCardsContainer;
    private final DefaultTableModel recModel;
    private final JTable recTable;
    private final DefaultTableModel histModel;
    private final JTable histTable;
    private final List<TransferRecommendation> currentRecommendations = new ArrayList<TransferRecommendation>();

    public BusinessNetworkPanel(final GuiMediator mediator) {
        this.mediator = mediator;
        mediator.addInventoryListener(this);

        setLayout(new BorderLayout(0, Theme.SPACE_MD));
        setOpaque(false);
        setBorder(new EmptyBorder(Theme.SPACE_MD, Theme.SPACE_LG, Theme.SPACE_MD, Theme.SPACE_LG));

        // 1. Top Toolbar Card
        JPanel topCard = Theme.createCard();
        topCard.setLayout(new BorderLayout(10, 0));

        JPanel titleBox = new JPanel(new BorderLayout(0, 2));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("BUSINESS PORTFOLIO, OUTLETS & SMART STOCK TRANSFERS");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.titleAccent());
        JLabel sub = new JLabel("Click any outlet card to inspect its inventory, or rebalance surplus stock across compatible outlets.");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.textMuted());
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(sub, BorderLayout.SOUTH);
        topCard.add(titleBox, BorderLayout.WEST);

        JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        btnBar.setOpaque(false);

        JButton addBizBtn = Theme.createOutlineButton("+ Business");
        addBizBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                InventoryDialogs.showAddBusinessDialog(BusinessNetworkPanel.this, mediator);
            }
        });

        JButton addOutBtn = Theme.createOutlineButton("+ Outlet");
        addOutBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                InventoryDialogs.showAddOutletDialog(BusinessNetworkPanel.this, mediator);
            }
        });

        JButton execRecBtn = Theme.createButton("Execute Selected Transfer", Theme.TEAL);
        execRecBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                executeSelectedRecommendation();
            }
        });

        btnBar.add(addBizBtn);
        btnBar.add(addOutBtn);
        btnBar.add(execRecBtn);
        topCard.add(btnBar, BorderLayout.EAST);
        add(topCard, BorderLayout.NORTH);

        // 2. Business & Outlet Hierarchy Grid (scrollable horizontal/wrap strip)
        businessCardsContainer = new JPanel(new GridLayout(1, 0, 14, 14));
        businessCardsContainer.setOpaque(false);
        JScrollPane cardsScroll = new JScrollPane(businessCardsContainer);
        cardsScroll.setOpaque(false);
        cardsScroll.getViewport().setOpaque(false);
        cardsScroll.setBorder(BorderFactory.createEmptyBorder());
        cardsScroll.setPreferredSize(new java.awt.Dimension(900, 210));

        // 3. Transfers Split (Recommendations + History)
        recModel = new DefaultTableModel(new String[]{
            "Business", "Source Outlet", "Dest Outlet", "SKU / Product", "Transfer Qty", "Dest Days (Before -> After)", "Reason"
        }, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        recTable = new JTable(recModel);
        Theme.styleTable(recTable);
        JScrollPane recScroll = new JScrollPane(recTable);
        Theme.styleScrollPane(recScroll);

        JPanel recWrap = Theme.createCard();
        recWrap.setLayout(new BorderLayout(0, 6));
        JLabel recTitle = new JLabel("RECOMMENDED INTER-OUTLET TRANSFERS (SURPLUS -> DEFICIT)");
        recTitle.setFont(Theme.FONT_BODY_BOLD);
        recTitle.setForeground(Theme.titleAccent());
        recWrap.add(recTitle, BorderLayout.NORTH);
        recWrap.add(recScroll, BorderLayout.CENTER);

        histModel = new DefaultTableModel(new String[]{
            "ID", "From -> To", "SKU", "Product", "Qty", "Source After", "Dest After", "Time"
        }, 0) {
            @Override public boolean isCellEditable(int r, int c) { return false; }
        };
        histTable = new JTable(histModel);
        Theme.styleTable(histTable);
        JScrollPane histScroll = new JScrollPane(histTable);
        Theme.styleScrollPane(histScroll);

        JPanel histWrap = Theme.createCard();
        histWrap.setLayout(new BorderLayout(0, 6));
        JLabel histTitle = new JLabel("COMPLETED TRANSFER LEDGER (SEPARATE FROM CUSTOMER SALES)");
        histTitle.setFont(Theme.FONT_BODY_BOLD);
        histTitle.setForeground(Theme.accentText());
        histWrap.add(histTitle, BorderLayout.NORTH);
        histWrap.add(histScroll, BorderLayout.CENTER);

        JSplitPane tablesSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, recWrap, histWrap);
        tablesSplit.setResizeWeight(0.58);
        tablesSplit.setOpaque(false);
        tablesSplit.setBorder(BorderFactory.createEmptyBorder());

        JSplitPane mainSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT, cardsScroll, tablesSplit);
        mainSplit.setResizeWeight(0.32);
        mainSplit.setOpaque(false);
        mainSplit.setBorder(BorderFactory.createEmptyBorder());
        add(mainSplit, BorderLayout.CENTER);

        refreshNetworkData();
    }

    private void executeSelectedRecommendation() {
        int row = recTable.getSelectedRow();
        if (row < 0) {
            if (currentRecommendations.isEmpty()) {
                JOptionPane.showMessageDialog(this, "All outlets currently hold balanced stock.",
                        "Smart Transfers", JOptionPane.INFORMATION_MESSAGE);
                return;
            }
            row = 0;
        }
        TransferRecommendation rec = currentRecommendations.get(row);
        int confirm = JOptionPane.showConfirmDialog(this,
                "Transfer " + rec.getRecommendedQuantity() + " " + rec.getSourceProduct().getUnit()
                        + " of [" + rec.getSourceProduct().getSku() + "] " + rec.getSourceProduct().getName() + "\n"
                        + "From: " + rec.getSourceOutlet().getName() + " (Stock: " + rec.getSourceProduct().getStock() + ")\n"
                        + "To:   " + rec.getDestOutlet().getName() + " (Stock: " + rec.getDestProduct().getStock() + ")",
                "Confirm Smart Stock Transfer", JOptionPane.YES_NO_OPTION);
        if (confirm == JOptionPane.YES_OPTION) {
            try {
                StockTransfer done = mediator.getInventoryManager().executeStockTransfer(
                        rec.getSourceProduct().getId(),
                        rec.getDestProduct().getId(),
                        rec.getRecommendedQuantity(),
                        rec.getReason());
                mediator.notifyInventoryUpdated();
                mediator.notifyStatus(done.toString());
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Transfer Rejected", JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    @Override
    public void onInventoryUpdated() {
        refreshNetworkData();
    }

    private void refreshNetworkData() {
        InventoryManager mgr = mediator.getInventoryManager();
        String bizFilter = mediator.getActiveBusinessId();
        String outFilter = mediator.getActiveOutletCode();

        // 1. Rebuild Business Cards
        businessCardsContainer.removeAll();
        for (final Business biz : mgr.getBusinesses().values()) {
            if (!"ALL".equalsIgnoreCase(bizFilter) && !biz.getBusinessId().equalsIgnoreCase(bizFilter)) {
                continue;
            }
            JPanel card = Theme.createCard();
            card.setLayout(new BorderLayout(0, 6));

            JPanel hdr = new JPanel(new BorderLayout());
            hdr.setOpaque(false);
            JLabel bizTitle = new JLabel(biz.getName() + " (" + biz.getBusinessType() + ")");
            bizTitle.setFont(Theme.FONT_HEADER);
            bizTitle.setForeground(Theme.titleAccent());

            UrgencyLevel bh = biz.getBusinessHealth();
            Color bhCol = bh == UrgencyLevel.CRITICAL ? Theme.RED_ALERT
                    : (bh == UrgencyLevel.WARNING ? Theme.YELLOW_WARN : Theme.GREEN_SAFE);
            JLabel bizBadge = new JLabel(bh.getLabel());
            bizBadge.setFont(Theme.FONT_SMALL);
            bizBadge.setForeground(bhCol);
            hdr.add(bizTitle, BorderLayout.WEST);
            hdr.add(bizBadge, BorderLayout.EAST);
            card.add(hdr, BorderLayout.NORTH);

            JPanel outletsList = new JPanel(new GridLayout(0, 1, 0, 4));
            outletsList.setOpaque(false);
            for (final Outlet outlet : biz.getOutlets()) {
                UrgencyLevel oh = mgr.getOutletStockHealth(outlet);
                Color ohCol = oh == UrgencyLevel.CRITICAL ? Theme.RED_ALERT
                        : (oh == UrgencyLevel.WARNING ? Theme.YELLOW_WARN : Theme.GREEN_SAFE);

                JButton outRow = new JButton(String.format("%s — %d SKUs | %d units [%s]",
                        outlet.getName(), outlet.getProductCount(), outlet.getTotalStockCount(), oh.getLabel()));
                outRow.setHorizontalAlignment(SwingConstants.LEFT);
                outRow.setFont(Theme.FONT_SMALL);
                outRow.setForeground(ohCol);
                outRow.setBackground(Theme.inputBg());
                outRow.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
                outRow.setToolTipText("Location: " + outlet.getLocation() + " — Click to view outlet catalog");
                outRow.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        mediator.setScope(biz.getBusinessId(), outlet.getOutletCode());
                        mediator.navigateTo("PRODUCTS", outlet.getOutletCode());
                    }
                });
                outletsList.add(outRow);
            }
            card.add(outletsList, BorderLayout.CENTER);
            businessCardsContainer.add(card);
        }
        businessCardsContainer.revalidate();
        businessCardsContainer.repaint();

        // 2. Refresh Recommendations Table
        recModel.setRowCount(0);
        currentRecommendations.clear();
        List<TransferRecommendation> recs = mgr.generateTransferRecommendations(bizFilter, outFilter);
        currentRecommendations.addAll(recs);
        for (TransferRecommendation r : recs) {
            recModel.addRow(new Object[]{
                r.getBusiness().getName(),
                r.getSourceOutlet().getName() + " (" + r.getSourceProduct().getStock() + ")",
                r.getDestOutlet().getName() + " (" + r.getDestProduct().getStock() + ")",
                "[" + r.getSourceProduct().getSku() + "] " + r.getSourceProduct().getName(),
                r.getRecommendedQuantity() + " " + r.getSourceProduct().getUnit(),
                r.getDestDaysBefore() + "d -> " + r.getDestDaysAfter() + "d",
                r.getReason()
            });
        }

        // 3. Refresh History Table
        histModel.setRowCount(0);
        for (StockTransfer st : mgr.getTransferHistory()) {
            histModel.addRow(new Object[]{
                "#" + st.getTransferId(),
                st.getSourceOutletCode() + " -> " + st.getDestOutletCode(),
                st.getSku(),
                st.getProductName(),
                st.getQuantity() + " " + st.getUnit(),
                st.getSourceStockBefore() + " -> " + st.getSourceStockAfter(),
                st.getDestStockBefore() + " -> " + st.getDestStockAfter(),
                st.getFormattedTimestamp()
            });
        }
    }
}
