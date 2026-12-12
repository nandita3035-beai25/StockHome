package com.mall.ui.gui;

import com.mall.exceptions.ProductNotFoundException;
import com.mall.model.Outlet;
import com.mall.model.PerishableProduct;
import com.mall.model.Product;
import com.mall.model.SaleTransaction;
import com.mall.model.UrgencyLevel;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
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
import java.util.Comparator;
import java.util.List;
import javax.swing.AbstractCellEditor;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellEditor;
import javax.swing.table.TableRowSorter;

/**
 * Screen: Interactive Products Catalog, Inventory Transactions, and Management.
 *
 * Features:
 * - Sortable columns, live search, Zone filter, and Urgency filter chips (All / Critical / Warning / Safe)
 * - Row hover highlight, inline Sell / Restock row buttons, right-click menu, and friendly empty state
 * - Inline-validated modal dialogs and non-blocking toast notifications
 */
public class ProductsPanel extends JPanel implements InventoryListener {

    private final GuiMediator mediator;
    private final JTable table;
    private final DefaultTableModel tableModel;
    private final JScrollPane tableScrollPane;
    private final CardLayout centerCards;
    private final JPanel centerArea;

    private final JTextField searchField;
    private final JComboBox<String> outletFilterCombo;
    private String activeOutletFilter = "ALL";
    private String activeUrgencyFilter = "ALL";
    private boolean updatingCombo = false;
    private int hoveredRow = -1;

    private final JButton chipAll;
    private final JButton chipCrit;
    private final JButton chipWarn;
    private final JButton chipSafe;

    public ProductsPanel(final GuiMediator mediator) {
        this.mediator = mediator;
        mediator.addInventoryListener(this);

        setLayout(new BorderLayout(0, Theme.SPACE_SM));
        setOpaque(false);
        setBorder(new EmptyBorder(Theme.SPACE_MD, Theme.SPACE_LG, Theme.SPACE_MD, Theme.SPACE_LG));

        // 1. Top Filter & Action Card
        JPanel topCard = Theme.createCard();
        topCard.setLayout(new BorderLayout(0, 8));

        // Top row: Search + Zone + Clear + CRUD buttons
        JPanel row1 = new JPanel(new BorderLayout(10, 0));
        row1.setOpaque(false);

        JPanel leftFilter = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        leftFilter.setOpaque(false);

        JLabel searchLbl = new JLabel("Search:");
        searchLbl.setFont(Theme.FONT_BODY_BOLD);
        searchLbl.setForeground(Theme.text());
        leftFilter.add(searchLbl);

        searchField = new JTextField(15);
        Theme.styleTextField(searchField, false);
        searchField.setToolTipText("Filter products live by ID, Name, or Category");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refreshTableData(); }
            @Override public void removeUpdate(DocumentEvent e) { refreshTableData(); }
            @Override public void changedUpdate(DocumentEvent e) { refreshTableData(); }
        });
        leftFilter.add(searchField);

        JLabel outletLbl = new JLabel("Outlet:");
        outletLbl.setFont(Theme.FONT_BODY_BOLD);
        outletLbl.setForeground(Theme.text());
        leftFilter.add(outletLbl);

        outletFilterCombo = new JComboBox<String>(new String[]{"ALL OUTLETS"});
        outletFilterCombo.setFont(Theme.FONT_BODY);
        outletFilterCombo.setToolTipText("Filter inventory by Business Outlet");
        outletFilterCombo.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (updatingCombo) return;
                Object sel = outletFilterCombo.getSelectedItem();
                if (sel == null || "ALL OUTLETS".equals(sel.toString())) {
                    activeOutletFilter = "ALL";
                } else {
                    activeOutletFilter = sel.toString().split(" ")[0].trim();
                }
                refreshTableData();
            }
        });
        leftFilter.add(outletFilterCombo);
        row1.add(leftFilter, BorderLayout.WEST);

        // Action Buttons on Right
        JPanel actionButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actionButtons.setOpaque(false);

        JButton recordSaleBtn = Theme.createButton("+ Sale", Theme.GREEN_SAFE);
        recordSaleBtn.setToolTipText("Record Customer Sale (Ctrl+S)");
        recordSaleBtn.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { openRecordSaleDialog(); }
        });

        JButton restockBtn = Theme.createButton("^ Restock", Theme.TEAL);
        restockBtn.setToolTipText("Replenish Product Stock (Ctrl+R)");
        restockBtn.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { openRestockDialog(); }
        });

        JButton undoBtn = Theme.createButton("Undo Sale", Theme.INDIGO);
        undoBtn.setToolTipText("Revert most recent sale transaction");
        undoBtn.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { handleUndoSale(); }
        });

        JButton addProductBtn = Theme.createButton("+ Add SKU", Theme.GOLD);
        addProductBtn.setToolTipText("Register a new catalog SKU");
        addProductBtn.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) {
                InventoryDialogs.showAddProductDialog(ProductsPanel.this, mediator);
            }
        });

        JButton removeProductBtn = Theme.createButton("- Remove", Theme.RED_ALERT);
        removeProductBtn.setToolTipText("Remove selected SKU (confirmation required)");
        removeProductBtn.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { handleRemoveProduct(); }
        });

        actionButtons.add(recordSaleBtn);
        actionButtons.add(restockBtn);
        actionButtons.add(undoBtn);
        actionButtons.add(addProductBtn);
        actionButtons.add(removeProductBtn);
        row1.add(actionButtons, BorderLayout.EAST);

        // Second row: Filter Chips (All / Critical / Warning / Safe)
        JPanel row2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        row2.setOpaque(false);
        JLabel chipLbl = new JLabel("Health Filter:");
        chipLbl.setFont(Theme.FONT_SMALL);
        chipLbl.setForeground(Theme.textMuted());
        row2.add(chipLbl);

        chipAll = createFilterChip("All", "ALL", Theme.INDIGO);
        chipCrit = createFilterChip("Critical", "CRITICAL", Theme.RED_ALERT);
        chipWarn = createFilterChip("Warning", "WARNING", Theme.YELLOW_WARN);
        chipSafe = createFilterChip("Safe", "SAFE", Theme.GREEN_SAFE);
        row2.add(chipAll);
        row2.add(chipCrit);
        row2.add(chipWarn);
        row2.add(chipSafe);

        JButton resetBtn = Theme.createOutlineButton("Reset Filters");
        resetBtn.setFont(Theme.FONT_SMALL);
        resetBtn.setBorder(new EmptyBorder(4, 10, 4, 10));
        resetBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                resetFilters();
            }
        });
        row2.add(resetBtn);

        topCard.add(row1, BorderLayout.NORTH);
        topCard.add(row2, BorderLayout.SOUTH);
        add(topCard, BorderLayout.NORTH);

        // 2. Center Area (CardLayout: Table vs Friendly Empty State)
        String[] columnNames = {
            "ID", "Product Name", "Outlet / Category", "Price (INR)", "Stock",
            "Stock Bar", "ADS", "Days Left", "Urgency", "Actions"
        };

        tableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return column == 9; // Only Actions column editable
            }
        };

        table = new JTable(tableModel);
        Theme.styleTable(table);
        table.setRowHeight(36);

        // Sortable columns with numeric comparators
        TableRowSorter<DefaultTableModel> sorter = new TableRowSorter<DefaultTableModel>(tableModel);
        sorter.setSortable(9, false);
        sorter.setComparator(3, new Comparator<Object>() {
            @Override
            public int compare(Object o1, Object o2) {
                return Double.compare(parseNum(o1), parseNum(o2));
            }
        });
        sorter.setComparator(4, new Comparator<Object>() {
            @Override
            public int compare(Object o1, Object o2) {
                return Integer.compare((int) parseNum(o1), (int) parseNum(o2));
            }
        });
        sorter.setComparator(5, new Comparator<Object>() {
            @Override
            public int compare(Object o1, Object o2) {
                return Integer.compare((int) parseNum(o1), (int) parseNum(o2));
            }
        });
        sorter.setComparator(6, new Comparator<Object>() {
            @Override
            public int compare(Object o1, Object o2) {
                return Double.compare(parseNum(o1), parseNum(o2));
            }
        });
        sorter.setComparator(7, new Comparator<Object>() {
            @Override
            public int compare(Object o1, Object o2) {
                return Integer.compare(parseDays(o1), parseDays(o2));
            }
        });
        table.setRowSorter(sorter);

        table.getColumnModel().getColumn(0).setPreferredWidth(58);
        table.getColumnModel().getColumn(1).setPreferredWidth(175);
        table.getColumnModel().getColumn(2).setPreferredWidth(105);
        table.getColumnModel().getColumn(3).setPreferredWidth(72);
        table.getColumnModel().getColumn(4).setPreferredWidth(58);
        table.getColumnModel().getColumn(5).setPreferredWidth(125);
        table.getColumnModel().getColumn(6).setPreferredWidth(60);
        table.getColumnModel().getColumn(7).setPreferredWidth(75);
        table.getColumnModel().getColumn(8).setPreferredWidth(100);
        table.getColumnModel().getColumn(9).setPreferredWidth(135);

        HoverAwareRenderer textRenderer = new HoverAwareRenderer();
        for (int c = 0; c < 10; c++) {
            if (c == 5) {
                table.getColumnModel().getColumn(c).setCellRenderer(new StockBarRenderer());
            } else if (c == 8) {
                table.getColumnModel().getColumn(c).setCellRenderer(new UrgencyBadgeRenderer());
            } else if (c == 9) {
                table.getColumnModel().getColumn(c).setCellRenderer(new RowActionRenderer());
                table.getColumnModel().getColumn(c).setCellEditor(new RowActionEditor());
            } else {
                table.getColumnModel().getColumn(c).setCellRenderer(textRenderer);
            }
        }

        // Row hover tracking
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

        // Right-click context menu & mouse exit reset
        final JPopupMenu popupMenu = new JPopupMenu();
        JMenuItem popSell = new JMenuItem("Record Sale for Item");
        JMenuItem popRestock = new JMenuItem("Restock Item");
        JMenuItem popRemove = new JMenuItem("Remove Item");
        popSell.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { openRecordSaleDialog(); }
        });
        popRestock.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { openRestockDialog(); }
        });
        popRemove.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { handleRemoveProduct(); }
        });
        popupMenu.add(popSell);
        popupMenu.add(popRestock);
        popupMenu.addSeparator();
        popupMenu.add(popRemove);

        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseExited(MouseEvent e) {
                hoveredRow = -1;
                table.repaint();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                handlePopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                handlePopup(e);
            }

            private void handlePopup(MouseEvent e) {
                if (e.isPopupTrigger()) {
                    int row = table.rowAtPoint(e.getPoint());
                    if (row >= 0) {
                        table.setRowSelectionInterval(row, row);
                        popupMenu.show(e.getComponent(), e.getX(), e.getY());
                    }
                }
            }
        });

        tableScrollPane = new JScrollPane(table);
        Theme.styleScrollPane(tableScrollPane);

        // Friendly Empty State Card
        JPanel emptyStatePanel = Theme.createCard();
        emptyStatePanel.setLayout(new GridBagLayout());
        JPanel emptyBox = new JPanel(new BorderLayout(0, 10));
        emptyBox.setOpaque(false);
        JLabel emptyTitle = new JLabel("No matching products found", SwingConstants.CENTER);
        emptyTitle.setFont(Theme.FONT_TITLE);
        emptyTitle.setForeground(Theme.titleAccent());
        JLabel emptySub = new JLabel("Try clearing your search text or filter chips (or all items are currently healthy).", SwingConstants.CENTER);
        emptySub.setFont(Theme.FONT_BODY);
        emptySub.setForeground(Theme.textMuted());
        JButton clearEmptyBtn = Theme.createButton("Show All Products", Theme.TEAL);
        clearEmptyBtn.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { resetFilters(); }
        });
        JPanel btnCenter = new JPanel(new FlowLayout(FlowLayout.CENTER));
        btnCenter.setOpaque(false);
        btnCenter.add(clearEmptyBtn);
        emptyBox.add(emptyTitle, BorderLayout.NORTH);
        emptyBox.add(emptySub, BorderLayout.CENTER);
        emptyBox.add(btnCenter, BorderLayout.SOUTH);
        emptyStatePanel.add(emptyBox);

        centerCards = new CardLayout();
        centerArea = new JPanel(centerCards);
        centerArea.setOpaque(false);
        centerArea.add(tableScrollPane, "TABLE");
        centerArea.add(emptyStatePanel, "EMPTY");
        add(centerArea, BorderLayout.CENTER);

        Theme.addThemeChangeListener(new Runnable() {
            @Override
            public void run() {
                Theme.styleTextField(searchField, false);
                Theme.styleTable(table);
                Theme.styleScrollPane(tableScrollPane);
                updateChipAppearance();
                repaint();
            }
        });

        updateChipAppearance();
        refreshTableData();
    }

    private JButton createFilterChip(String label, final String filterCode, final Color accent) {
        final JButton chip = new JButton(label) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                boolean active = filterCode.equals(activeUrgencyFilter);
                if (active) {
                    g2.setColor(accent);
                    g2.fillRoundRect(0, 0, getWidth(), getHeight(), Theme.RADIUS_PILL, Theme.RADIUS_PILL);
                    setForeground(Color.WHITE);
                } else {
                    g2.setColor(Theme.inputBg());
                    g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Theme.RADIUS_PILL, Theme.RADIUS_PILL);
                    g2.setColor(Theme.cardBorder());
                    g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, Theme.RADIUS_PILL, Theme.RADIUS_PILL);
                    setForeground(Theme.text());
                }
                g2.dispose();
                super.paintComponent(g);
            }
        };
        chip.setFont(Theme.FONT_SMALL);
        chip.setFocusPainted(false);
        chip.setBorderPainted(false);
        chip.setContentAreaFilled(false);
        chip.setOpaque(false);
        chip.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        chip.setBorder(new EmptyBorder(4, 12, 4, 12));
        chip.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                activeUrgencyFilter = filterCode;
                updateChipAppearance();
                refreshTableData();
            }
        });
        return chip;
    }

    private void updateChipAppearance() {
        chipAll.repaint();
        chipCrit.repaint();
        chipWarn.repaint();
        chipSafe.repaint();
    }

    private void resetFilters() {
        searchField.setText("");
        if (outletFilterCombo.getItemCount() > 0) outletFilterCombo.setSelectedIndex(0);
        activeOutletFilter = "ALL";
        activeUrgencyFilter = "ALL";
        updateChipAppearance();
        refreshTableData();
    }

    public void filterByOutlet(String outletCode) {
        this.activeOutletFilter = outletCode != null ? outletCode.toUpperCase() : "ALL";
        reloadOutletCombo();
        refreshTableData();
    }

    private void reloadOutletCombo() {
        updatingCombo = true;
        outletFilterCombo.removeAllItems();
        outletFilterCombo.addItem("ALL OUTLETS");
        int selectIdx = 0;
        int idx = 1;
        for (Outlet o : mediator.getInventoryManager().getOutlets().values()) {
            outletFilterCombo.addItem(o.getOutletCode() + " - " + o.getName());
            if (o.getOutletCode().equalsIgnoreCase(activeOutletFilter)) {
                selectIdx = idx;
            }
            idx++;
        }
        outletFilterCombo.setSelectedIndex(selectIdx);
        updatingCombo = false;
    }

    public void openRecordSaleDialog() {
        int viewRow = table.getSelectedRow();
        String defaultId = "";
        if (viewRow >= 0) {
            int modelRow = table.convertRowIndexToModel(viewRow);
            defaultId = String.valueOf(tableModel.getValueAt(modelRow, 0));
        }
        InventoryDialogs.showRecordSaleDialog(this, mediator, defaultId);
    }

    public void openRestockDialog() {
        int viewRow = table.getSelectedRow();
        String defaultId = "";
        if (viewRow >= 0) {
            int modelRow = table.convertRowIndexToModel(viewRow);
            defaultId = String.valueOf(tableModel.getValueAt(modelRow, 0));
        }
        InventoryDialogs.showRestockDialog(this, mediator, defaultId);
    }

    @Override
    public void onInventoryUpdated() {
        reloadOutletCombo();
        refreshTableData();
    }

    private void refreshTableData() {
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        tableModel.setRowCount(0);
        String search = searchField.getText().trim();

        List<Product> products = !search.isEmpty()
                ? mediator.getInventoryManager().searchProducts(search)
                : new ArrayList<Product>(mediator.getInventoryManager().getAlphabeticalCatalog().values());

        for (Product p : products) {
            if (!"ALL".equals(activeOutletFilter) && !activeOutletFilter.equalsIgnoreCase(p.getOutletCode())) {
                continue;
            }

            int daysLeft = mediator.getInventoryManager().getDemandPredictor().estimateDaysUntilStockout(p);
            UrgencyLevel urgency = mediator.getInventoryManager().getDemandPredictor().determineUrgency(daysLeft);
            if (!"ALL".equals(activeUrgencyFilter) && !urgency.name().equals(activeUrgencyFilter)) {
                continue;
            }

            String daysStr = daysLeft >= 999 ? "No Sales" : (daysLeft + " d");
            String typeBadge = (p instanceof PerishableProduct) ? " (Perish)" : "";

            tableModel.addRow(new Object[]{
                p.getId(),
                p.getName() + typeBadge,
                p.getOutletCode() + " · " + p.getCategory(),
                String.format("\u20B9%.2f", p.getPrice()),
                p.getStock(),
                p.getStock(),
                String.format("%.1f", p.averageDailySales()),
                daysStr,
                urgency,
                p.getId()
            });
        }

        centerCards.show(centerArea, tableModel.getRowCount() == 0 ? "EMPTY" : "TABLE");
    }

    private void handleUndoSale() {
        try {
            SaleTransaction reverted = mediator.getInventoryManager().undoLastSale();
            mediator.notifyInventoryUpdated();
            mediator.notifyStatus("Sale reverted: restored " + reverted.getQuantity() + "x " + reverted.getProductName());
        } catch (IllegalStateException ise) {
            JOptionPane.showMessageDialog(this, ise.getMessage(), "Nothing to Undo", JOptionPane.WARNING_MESSAGE);
        } catch (ProductNotFoundException pnfe) {
            JOptionPane.showMessageDialog(this, pnfe.getMessage(), "Undo Failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void handleRemoveProduct() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            JOptionPane.showMessageDialog(this, "Select a product row to remove.", "No Selection", JOptionPane.WARNING_MESSAGE);
            return;
        }
        int modelRow = table.convertRowIndexToModel(viewRow);
        String pid = String.valueOf(tableModel.getValueAt(modelRow, 0));
        String name = String.valueOf(tableModel.getValueAt(modelRow, 1));

        // Confirmation dialog reserved for destructive action
        int confirm = JOptionPane.showConfirmDialog(this,
                "Permanently remove [" + pid + "] " + name + "?",
                "Confirm SKU Deletion", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);

        if (confirm == JOptionPane.YES_OPTION) {
            try {
                mediator.getInventoryManager().removeProduct(pid);
                mediator.notifyInventoryUpdated();
                mediator.notifyStatus("Removed SKU [" + pid + "] from catalog.");
            } catch (ProductNotFoundException e) {
                JOptionPane.showMessageDialog(this, e.getMessage(), "Remove Error", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private static double parseNum(Object obj) {
        if (obj == null) return 0;
        if (obj instanceof Number) return ((Number) obj).doubleValue();
        String s = obj.toString().replaceAll("[^0-9.-]", "");
        if (s.isEmpty()) return 0;
        try {
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static int parseDays(Object obj) {
        if (obj == null) return 999;
        String s = obj.toString();
        if (s.contains("No Sales")) return 999;
        return (int) parseNum(s);
    }

    // =========================================================================
    // CUSTOM RENDERERS & ROW ACTION BUTTONS
    // =========================================================================

    private Color rowBg(JTable tbl, boolean isSelected, int row) {
        if (isSelected) return Theme.rowSelectionBg();
        if (row == hoveredRow) return Theme.rowHoverBg();
        return Theme.cardBg();
    }

    private class HoverAwareRenderer extends DefaultTableCellRenderer {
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

    private class StockBarRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable tbl, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {

            final int stock = (value instanceof Integer) ? (Integer) value : 0;
            final int pct = Math.min(100, (int) Math.round((stock / 100.0) * 100));
            final Color bg = rowBg(tbl, isSelected, row);

            JPanel panel = new JPanel() {
                @Override
                protected void paintComponent(Graphics g) {
                    super.paintComponent(g);
                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                    int h = getHeight() - 12;
                    int y = 6;
                    int w = getWidth() - 14;
                    int x = 7;

                    g2.setColor(Theme.isDarkMode() ? new Color(25, 36, 56) : new Color(216, 224, 236));
                    g2.fillRoundRect(x, y, w, h, 8, 8);

                    Color fillColor = pct <= 25 ? Theme.RED_ALERT : (pct <= 50 ? Theme.YELLOW_WARN : Theme.GREEN_SAFE);
                    g2.setColor(fillColor);
                    int fillW = (int) (w * (pct / 100.0));
                    g2.fillRoundRect(x, y, Math.max(4, fillW), h, 8, 8);

                    g2.setColor(pct <= 15 && !Theme.isDarkMode() ? Theme.text() : Color.WHITE);
                    g2.setFont(Theme.FONT_SMALL);
                    String txt = stock + " (" + pct + "%)";
                    int tw = g2.getFontMetrics().stringWidth(txt);
                    g2.drawString(txt, x + (w - tw) / 2, y + (h + g2.getFontMetrics().getAscent()) / 2 - 2);
                    g2.dispose();
                }
            };
            panel.setOpaque(true);
            panel.setBackground(bg);
            return panel;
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

    private JPanel buildActionCell(final String productId, Color bg, final boolean interactive, final Runnable onDone) {
        JPanel cell = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 4));
        cell.setOpaque(true);
        cell.setBackground(bg);

        JButton sellBtn = Theme.createButton("Sell", Theme.GREEN_SAFE);
        sellBtn.setFont(Theme.FONT_SMALL);
        sellBtn.setBorder(new EmptyBorder(3, 8, 3, 8));
        sellBtn.setPreferredSize(new Dimension(54, 26));

        JButton restockBtn = Theme.createButton("Restock", Theme.TEAL);
        restockBtn.setFont(Theme.FONT_SMALL);
        restockBtn.setBorder(new EmptyBorder(3, 8, 3, 8));
        restockBtn.setPreferredSize(new Dimension(64, 26));

        if (interactive) {
            sellBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (onDone != null) onDone.run();
                    InventoryDialogs.showRecordSaleDialog(ProductsPanel.this, mediator, productId);
                }
            });
            restockBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    if (onDone != null) onDone.run();
                    InventoryDialogs.showRestockDialog(ProductsPanel.this, mediator, productId);
                }
            });
        }

        cell.add(sellBtn);
        cell.add(restockBtn);
        return cell;
    }

    private class RowActionRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable tbl, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            return buildActionCell(String.valueOf(value), rowBg(tbl, isSelected, row), false, null);
        }
    }

    private class RowActionEditor extends AbstractCellEditor implements TableCellEditor {
        private String currentPid = "";

        @Override
        public Component getTableCellEditorComponent(JTable tbl, Object value,
                boolean isSelected, int row, int column) {
            this.currentPid = String.valueOf(value);
            return buildActionCell(currentPid, Theme.rowSelectionBg(), true, new Runnable() {
                @Override
                public void run() {
                    fireEditingStopped();
                }
            });
        }

        @Override
        public Object getCellEditorValue() {
            return currentPid;
        }
    }
}
