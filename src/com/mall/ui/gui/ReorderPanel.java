package com.mall.ui.gui;

import com.mall.model.ReorderSuggestion;
import com.mall.model.ShopZone;
import com.mall.model.UrgencyLevel;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagLayout;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.ArrayList;
import java.util.List;
import java.util.PriorityQueue;
import javax.swing.AbstractCellEditor;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellEditor;

/**
 * Screen: Intelligent Reorder Queue & Automated Replenishment.
 *
 * Uses java.util.PriorityQueue (Min-Heap) ordered by Urgency and Days Left,
 * with row hover, friendly empty state, batch critical order, and toast feedback.
 */
public class ReorderPanel extends JPanel implements InventoryListener {

    private final GuiMediator mediator;
    private final JTable table;
    private final DefaultTableModel tableModel;
    private final JScrollPane scrollPane;
    private final CardLayout centerCards;
    private final JPanel centerArea;
    private final JCheckBox onlyActionableChk;
    private final List<ReorderSuggestion> currentSuggestions = new ArrayList<ReorderSuggestion>();
    private int hoveredRow = -1;

    public ReorderPanel(final GuiMediator mediator) {
        this.mediator = mediator;
        mediator.addInventoryListener(this);

        setLayout(new BorderLayout(0, Theme.SPACE_MD));
        setOpaque(false);
        setBorder(new EmptyBorder(Theme.SPACE_MD, Theme.SPACE_LG, Theme.SPACE_MD, Theme.SPACE_LG));

        // Top Header Card
        JPanel topHeader = Theme.createCard();
        topHeader.setLayout(new BorderLayout(10, 0));

        JPanel headerLeft = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        headerLeft.setOpaque(false);

        JLabel title = new JLabel("SMART REORDER QUEUE (PRIORITY QUEUE)");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.titleAccent());
        headerLeft.add(title);

        JLabel subtitle = new JLabel("| Min-Heap ranked by fewest days remaining");
        subtitle.setFont(Theme.FONT_SMALL);
        subtitle.setForeground(Theme.textMuted());
        headerLeft.add(subtitle);
        topHeader.add(headerLeft, BorderLayout.WEST);

        JPanel headerRight = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        headerRight.setOpaque(false);

        onlyActionableChk = new JCheckBox("Actionable Only", false);
        onlyActionableChk.setOpaque(false);
        onlyActionableChk.setFont(Theme.FONT_SMALL);
        onlyActionableChk.setForeground(Theme.text());
        onlyActionableChk.setToolTipText("Hide healthy items that do not currently need reordering");
        onlyActionableChk.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                refreshQueueData();
            }
        });
        headerRight.add(onlyActionableChk);

        JButton batchBtn = Theme.createButton("Order All Critical", Theme.GREEN_SAFE);
        batchBtn.setToolTipText("Order suggested quantities for all CRITICAL items at once");
        batchBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                handleBatchOrderCritical();
            }
        });
        headerRight.add(batchBtn);

        JButton refreshBtn = Theme.createButton("Refresh", Theme.TEAL);
        refreshBtn.setToolTipText("Rebuild Min-Heap queue from live stock");
        refreshBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                refreshQueueData();
                mediator.showToast(ToastManager.ToastType.INFO, "Queue Refreshed", "Reorder Min-Heap recalculated.");
            }
        });
        headerRight.add(refreshBtn);

        topHeader.add(headerRight, BorderLayout.EAST);
        add(topHeader, BorderLayout.NORTH);

        // Center Table
        String[] columnNames = {
            "Rank", "Urgency", "ID", "Product Name", "Stock",
            "Days Left", "Suggested Qty", "Replenishment Rationale", "Action"
        };

        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 8;
            }
        };

        table = new JTable(tableModel);
        Theme.styleTable(table);
        table.setRowHeight(36);

        table.getColumnModel().getColumn(0).setPreferredWidth(50);
        table.getColumnModel().getColumn(1).setPreferredWidth(100);
        table.getColumnModel().getColumn(2).setPreferredWidth(65);
        table.getColumnModel().getColumn(3).setPreferredWidth(175);
        table.getColumnModel().getColumn(4).setPreferredWidth(65);
        table.getColumnModel().getColumn(5).setPreferredWidth(75);
        table.getColumnModel().getColumn(6).setPreferredWidth(105);
        table.getColumnModel().getColumn(7).setPreferredWidth(300);
        table.getColumnModel().getColumn(8).setPreferredWidth(130);

        HoverTextRenderer hoverRenderer = new HoverTextRenderer();
        for (int c = 0; c < 9; c++) {
            if (c == 1) {
                table.getColumnModel().getColumn(c).setCellRenderer(new UrgencyBadgeRenderer());
            } else if (c == 8) {
                table.getColumnModel().getColumn(c).setCellRenderer(new ButtonRenderer());
                table.getColumnModel().getColumn(c).setCellEditor(new ButtonEditor());
            } else {
                table.getColumnModel().getColumn(c).setCellRenderer(hoverRenderer);
            }
        }

        table.addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int r = table.rowAtPoint(e.getPoint());
                if (r != hoveredRow) {
                    hoveredRow = r;
                    table.repaint();
                }
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                hoveredRow = -1;
                table.repaint();
            }
        });

        scrollPane = new JScrollPane(table);
        Theme.styleScrollPane(scrollPane);

        // Friendly Empty State
        JPanel emptyPanel = Theme.createCard();
        emptyPanel.setLayout(new GridBagLayout());
        JPanel emptyBox = new JPanel(new BorderLayout(0, 8));
        emptyBox.setOpaque(false);
        JLabel emptyTitle = new JLabel("No critical items — all shops are healthy!", SwingConstants.CENTER);
        emptyTitle.setFont(Theme.FONT_TITLE);
        emptyTitle.setForeground(Theme.GREEN_SAFE);
        JLabel emptySub = new JLabel("Every SKU currently exceeds its Reorder Point (ROP = ADS * LeadTime + SafetyBuffer).", SwingConstants.CENTER);
        emptySub.setFont(Theme.FONT_BODY);
        emptySub.setForeground(Theme.textMuted());
        emptyBox.add(emptyTitle, BorderLayout.NORTH);
        emptyBox.add(emptySub, BorderLayout.CENTER);
        emptyPanel.add(emptyBox);

        centerCards = new CardLayout();
        centerArea = new JPanel(centerCards);
        centerArea.setOpaque(false);
        centerArea.add(scrollPane, "TABLE");
        centerArea.add(emptyPanel, "EMPTY");
        add(centerArea, BorderLayout.CENTER);

        Theme.addThemeChangeListener(new Runnable() {
            @Override
            public void run() {
                Theme.styleTable(table);
                Theme.styleScrollPane(scrollPane);
                onlyActionableChk.setForeground(Theme.text());
                repaint();
            }
        });

        refreshQueueData();
    }

    @Override
    public void onInventoryUpdated() {
        refreshQueueData();
    }

    private void refreshQueueData() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        tableModel.setRowCount(0);
        currentSuggestions.clear();

        PriorityQueue<ReorderSuggestion> pq = mediator.getInventoryManager().generateUrgencyQueue();
        int rank = 1;
        boolean filterActionable = onlyActionableChk != null && onlyActionableChk.isSelected();

        while (!pq.isEmpty()) {
            ReorderSuggestion sug = pq.poll();
            if (filterActionable && sug.getSuggestedQuantity() <= 0) {
                continue;
            }
            currentSuggestions.add(sug);

            String daysStr = sug.getDaysUntilStockout() >= 999 ? "No Sales" : (sug.getDaysUntilStockout() + " d");

            tableModel.addRow(new Object[]{
                "#" + rank++,
                sug.getUrgency(),
                sug.getProduct().getId(),
                sug.getProduct().getName(),
                sug.getCurrentStock(),
                daysStr,
                sug.getSuggestedQuantity() > 0 ? (sug.getSuggestedQuantity() + " units") : "None",
                sug.getRationale(),
                sug.getSuggestedQuantity() > 0 ? "Order Now" : "Healthy"
            });
        }

        centerCards.show(centerArea, tableModel.getRowCount() == 0 ? "EMPTY" : "TABLE");
    }

    private void handleBatchOrderCritical() {
        List<ReorderSuggestion> criticals = new ArrayList<ReorderSuggestion>();
        for (ReorderSuggestion sug : currentSuggestions) {
            if (sug.getUrgency() == UrgencyLevel.CRITICAL && sug.getSuggestedQuantity() > 0) {
                criticals.add(sug);
            }
        }
        if (criticals.isEmpty()) {
            mediator.showToast(ToastManager.ToastType.INFO, "Shops Healthy", "No critical items currently require restocking.");
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
                "Dispatch purchase orders for all " + criticals.size() + " CRITICAL items?",
                "Confirm Batch Reorder", JOptionPane.YES_NO_OPTION);
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        int ordered = 0;
        String lastZone = "FOOD";
        for (ReorderSuggestion sug : criticals) {
            try {
                mediator.getInventoryManager().restockProduct(sug.getProduct().getId(), sug.getSuggestedQuantity());
                lastZone = InventoryDialogs.findZoneForProduct(mediator, sug.getProduct().getId());
                ordered++;
            } catch (Exception ex) {
                mediator.showToast(ToastManager.ToastType.ERROR, "Batch Error", ex.getMessage());
            }
        }

        if (ordered > 0) {
            mediator.dispatchDeliveryTruck(lastZone);
            mediator.notifyInventoryUpdated();
            mediator.showToast(ToastManager.ToastType.SUCCESS, "Batch Restock Complete",
                    "Dispatched replenishment for " + ordered + " critical SKUs.");
        }
    }

    private void handleOrderAction(int row) {
        if (row < 0 || row >= currentSuggestions.size()) return;
        ReorderSuggestion sug = currentSuggestions.get(row);

        if (sug.getSuggestedQuantity() <= 0) {
            mediator.showToast(ToastManager.ToastType.INFO, "Stock Healthy",
                    sug.getProduct().getName() + " is already above its Reorder Point.");
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(this,
                "Approve purchase order for:\n" + sug.getProduct().getName() + " [" + sug.getProduct().getId() + "]\n"
                        + "Suggested Quantity: " + sug.getSuggestedQuantity() + " units\n"
                        + "Supplier Lead Time: " + sug.getProduct().calculateLeadTimeDays() + " days",
                "Confirm Purchase Order", JOptionPane.YES_NO_OPTION);

        if (confirm == JOptionPane.YES_OPTION) {
            try {
                mediator.getInventoryManager().restockProduct(sug.getProduct().getId(), sug.getSuggestedQuantity());
                String zoneCode = InventoryDialogs.findZoneForProduct(mediator, sug.getProduct().getId());
                mediator.dispatchDeliveryTruck(zoneCode);
                mediator.notifyInventoryUpdated();
                mediator.showToast(ToastManager.ToastType.SUCCESS, "Restock Ordered",
                        "+" + sug.getSuggestedQuantity() + " units dispatched to " + zoneCode + " (" + sug.getProduct().getName() + ").");
            } catch (Exception e) {
                mediator.showToast(ToastManager.ToastType.ERROR, "Order Error", e.getMessage());
            }
        }
    }

    private Color rowBg(JTable tbl, boolean isSelected, int row) {
        if (isSelected) return Theme.rowSelectionBg();
        if (row == hoveredRow) return Theme.rowHoverBg();
        return Theme.cardBg();
    }

    private class HoverTextRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable tbl, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
            setBackground(rowBg(tbl, isSelected, row));
            setForeground(Theme.text());
            setFont(Theme.FONT_BODY);
            setBorder(new EmptyBorder(0, 6, 0, 6));
            return this;
        }
    }

    private class UrgencyBadgeRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable tbl, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {

            final UrgencyLevel level = (value instanceof UrgencyLevel) ? (UrgencyLevel) value : UrgencyLevel.SAFE;
            final Color bg = rowBg(tbl, isSelected, row);

            JPanel pillPanel = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                    Color bgCol = level == UrgencyLevel.CRITICAL ? new Color(235, 64, 52, 36)
                            : (level == UrgencyLevel.WARNING ? new Color(235, 160, 10, 36) : new Color(46, 184, 92, 36));
                    Color fgCol = level == UrgencyLevel.CRITICAL ? Theme.RED_ALERT
                            : (level == UrgencyLevel.WARNING ? Theme.YELLOW_WARN : Theme.GREEN_SAFE);

                    g2.setColor(bgCol);
                    g2.fillRoundRect(6, 5, getWidth() - 12, getHeight() - 10, 10, 10);
                    g2.setColor(fgCol);
                    g2.drawRoundRect(6, 5, getWidth() - 12, getHeight() - 10, 10, 10);

                    g2.setFont(Theme.FONT_SMALL);
                    String txt = level.getLabel();
                    int tw = g2.getFontMetrics().stringWidth(txt);
                    g2.drawString(txt, (getWidth() - tw) / 2, (getHeight() + g2.getFontMetrics().getAscent()) / 2 - 2);
                    g2.dispose();
                }
            };
            pillPanel.setOpaque(true);
            pillPanel.setBackground(bg);
            return pillPanel;
        }
    }

    private class ButtonRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable tbl, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            String txt = (value != null) ? value.toString() : "Order";
            boolean isOrder = "Order Now".equals(txt);
            JButton btn = Theme.createButton(txt, isOrder ? Theme.GREEN_SAFE : new Color(85, 100, 120));
            btn.setFont(Theme.FONT_SMALL);
            return btn;
        }
    }

    private class ButtonEditor extends AbstractCellEditor implements TableCellEditor, ActionListener {
        private final JButton btn;
        private int currentRow;

        ButtonEditor() {
            btn = Theme.createButton("Order Now", Theme.GREEN_SAFE);
            btn.setFont(Theme.FONT_SMALL);
            btn.addActionListener(this);
        }

        @Override
        public Component getTableCellEditorComponent(JTable tbl, Object value,
                boolean isSelected, int row, int column) {
            this.currentRow = row;
            String txt = (value != null) ? value.toString() : "Order";
            btn.setText(txt);
            btn.setEnabled("Order Now".equals(txt));
            return btn;
        }

        @Override
        public Object getCellEditorValue() {
            return btn.getText();
        }

        @Override
        public void actionPerformed(ActionEvent e) {
            fireEditingStopped();
            handleOrderAction(currentRow);
        }
    }
}
