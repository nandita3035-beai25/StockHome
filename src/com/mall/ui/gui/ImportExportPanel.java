package com.mall.ui.gui;

import com.mall.exceptions.ProductNotFoundException;
import com.mall.model.NonPerishableProduct;
import com.mall.model.PerishableProduct;
import com.mall.model.Product;
import com.mall.model.ShopZone;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Screen: CSV Catalog Import & Export with JFileChooser and Accepted/Rejected Row Summary.
 */
public class ImportExportPanel extends JPanel {

    private final GuiMediator mediator;
    private final JLabel lblTotalRows;
    private final JLabel lblAccepted;
    private final JLabel lblRejected;
    private final DefaultTableModel summaryModel;
    private final JTable summaryTable;
    private final JScrollPane scrollPane;

    public ImportExportPanel(final GuiMediator mediator) {
        this.mediator = mediator;

        setLayout(new BorderLayout(0, Theme.SPACE_MD));
        setOpaque(false);
        setBorder(new EmptyBorder(Theme.SPACE_MD, Theme.SPACE_LG, Theme.SPACE_MD, Theme.SPACE_LG));

        // Header Card
        JPanel topCard = Theme.createCard();
        topCard.setLayout(new BorderLayout(12, 8));

        JPanel titleBox = new JPanel(new BorderLayout(0, 4));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("CSV IMPORT / EXPORT MANAGER");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.titleAccent());
        JLabel sub = new JLabel("Format: ID,Name,Zone(FOOD/ELEC/FASH/GROC),Price,Stock,Type(Perishable/NonPerishable),Param(Days/Months)");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.textMuted());
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(sub, BorderLayout.SOUTH);
        topCard.add(titleBox, BorderLayout.NORTH);

        JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btnBar.setOpaque(false);

        JButton exportBtn = Theme.createButton("Export Catalog CSV", Theme.TEAL);
        exportBtn.setToolTipText("Export current catalog products to a .csv file");
        exportBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                handleExportCsv();
            }
        });

        JButton importBtn = Theme.createButton("Import Catalog CSV", Theme.GREEN_SAFE);
        importBtn.setToolTipText("Import SKUs from a .csv file and inspect accepted/rejected summary");
        importBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                handleImportCsv();
            }
        });

        JButton sampleBtn = Theme.createOutlineButton("Save Sample CSV Template");
        sampleBtn.setToolTipText("Create a small sample CSV with valid and invalid test rows");
        sampleBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                handleSaveSampleCsv();
            }
        });

        btnBar.add(exportBtn);
        btnBar.add(importBtn);
        btnBar.add(sampleBtn);
        topCard.add(btnBar, BorderLayout.SOUTH);
        add(topCard, BorderLayout.NORTH);

        // Center: Summary KPIs + Row Log Table
        JPanel centerPanel = new JPanel(new BorderLayout(0, Theme.SPACE_MD));
        centerPanel.setOpaque(false);

        JPanel statsRow = new JPanel(new GridLayout(1, 3, Theme.SPACE_MD, 0));
        statsRow.setOpaque(false);
        lblTotalRows = new JLabel("0", SwingConstants.CENTER);
        lblAccepted = new JLabel("0", SwingConstants.CENTER);
        lblRejected = new JLabel("0", SwingConstants.CENTER);
        statsRow.add(makeStatCard("ROWS PROCESSED", lblTotalRows, Theme.GOLD));
        statsRow.add(makeStatCard("ACCEPTED ROWS", lblAccepted, Theme.GREEN_SAFE));
        statsRow.add(makeStatCard("REJECTED ROWS", lblRejected, Theme.RED_ALERT));
        centerPanel.add(statsRow, BorderLayout.NORTH);

        summaryModel = new DefaultTableModel(new String[]{"Row #", "SKU ID", "Status", "Details / Validation Message"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };
        summaryTable = new JTable(summaryModel);
        Theme.styleTable(summaryTable);
        summaryTable.getColumnModel().getColumn(0).setPreferredWidth(70);
        summaryTable.getColumnModel().getColumn(1).setPreferredWidth(100);
        summaryTable.getColumnModel().getColumn(2).setPreferredWidth(110);
        summaryTable.getColumnModel().getColumn(3).setPreferredWidth(520);
        summaryTable.getColumnModel().getColumn(2).setCellRenderer(new StatusRenderer());

        scrollPane = new JScrollPane(summaryTable);
        Theme.styleScrollPane(scrollPane);
        centerPanel.add(scrollPane, BorderLayout.CENTER);
        add(centerPanel, BorderLayout.CENTER);

        Theme.addThemeChangeListener(new Runnable() {
            @Override
            public void run() {
                Theme.styleTable(summaryTable);
                Theme.styleScrollPane(scrollPane);
                repaint();
            }
        });
    }

    private JPanel makeStatCard(String label, JLabel val, Color col) {
        JPanel card = Theme.createCard();
        card.setLayout(new BorderLayout(0, 4));
        JLabel top = new JLabel(label);
        top.setFont(Theme.FONT_SMALL);
        top.setForeground(Theme.textMuted());
        val.setFont(new Font("Segoe UI", Font.BOLD, 28));
        val.setForeground(col);
        card.add(top, BorderLayout.NORTH);
        card.add(val, BorderLayout.CENTER);
        return card;
    }

    private void handleExportCsv() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export Catalog to CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV Files (*.csv)", "csv"));
        chooser.setSelectedFile(new File("stockhome_catalog.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        final File target = ensureCsvExt(chooser.getSelectedFile());
        final List<Product> snapshot = new ArrayList<Product>(mediator.getInventoryManager().getAlphabeticalCatalog().values());

        new Thread(new Runnable() {
            @Override
            public void run() {
                try (BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(target), "UTF-8"))) {
                    bw.write("ID,Name,Zone,Price,Stock,Type,Param");
                    bw.newLine();
                    int count = 0;
                    for (Product p : snapshot) {
                        String zone = InventoryDialogs.findZoneForProduct(mediator, p.getId());
                        String type = (p instanceof PerishableProduct) ? "Perishable" : "NonPerishable";
                        int param = (p instanceof PerishableProduct)
                                ? ((PerishableProduct) p).getShelfLifeDays()
                                : ((NonPerishableProduct) p).getWarrantyMonths();
                        bw.write(String.format("%s,%s,%s,%.2f,%d,%s,%d",
                                p.getId(), p.getName().replace(",", " "), zone, p.getPrice(), p.getStock(), type, param));
                        bw.newLine();
                        count++;
                    }
                    final int exported = count;
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            mediator.showToast(ToastManager.ToastType.SUCCESS, "CSV Exported",
                                    exported + " products saved to " + target.getName());
                        }
                    });
                } catch (final Exception ex) {
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            mediator.showToast(ToastManager.ToastType.ERROR, "Export Failed", ex.getMessage());
                        }
                    });
                }
            }
        }, "CsvExportWorker").start();
    }

    private void handleSaveSampleCsv() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Save Sample Import CSV");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV Files (*.csv)", "csv"));
        chooser.setSelectedFile(new File("sample_import.csv"));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        File target = ensureCsvExt(chooser.getSelectedFile());
        try (BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(target), "UTF-8"))) {
            bw.write("ID,Name,Zone,Price,Stock,Type,Param");
            bw.newLine();
            bw.write("F199,Matcha Almond Tart,FOOD,245.00,40,Perishable,3");
            bw.newLine();
            bw.write("E299,USB-C Travel Hub,ELEC,1899.00,25,NonPerishable,12");
            bw.newLine();
            bw.write("BAD1,Invalid Price Row,FOOD,-50,10,Perishable,3");
            bw.newLine();
            mediator.showToast(ToastManager.ToastType.INFO, "Sample Saved", "Saved sample CSV to " + target.getName());
        } catch (Exception ex) {
            mediator.showToast(ToastManager.ToastType.ERROR, "Save Failed", ex.getMessage());
        }
    }

    private void handleImportCsv() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Select CSV File to Import");
        chooser.setFileFilter(new FileNameExtensionFilter("CSV Files (*.csv)", "csv"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) {
            return;
        }
        final File source = chooser.getSelectedFile();

        new Thread(new Runnable() {
            @Override
            public void run() {
                final List<Object[]> rows = new ArrayList<Object[]>();
                int accepted = 0;
                int rejected = 0;
                int lineNo = 0;

                try (BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(source), "UTF-8"))) {
                    String line;
                    while ((line = br.readLine()) != null) {
                        lineNo++;
                        String trimmed = line.trim();
                        if (trimmed.isEmpty()) continue;
                        if (lineNo == 1 && trimmed.toUpperCase().startsWith("ID,")) {
                            continue;
                        }
                        String[] parts = trimmed.split(",");
                        if (parts.length < 7) {
                            rejected++;
                            rows.add(new Object[]{lineNo, "-", "REJECTED", "Expected 7 columns, found " + parts.length});
                            continue;
                        }
                        String pid = parts[0].trim().toUpperCase();
                        String name = parts[1].trim();
                        String zone = parts[2].trim().toUpperCase();
                        String priceStr = parts[3].trim();
                        String stockStr = parts[4].trim();
                        String type = parts[5].trim();
                        String paramStr = parts[6].trim();

                        if (pid.isEmpty() || name.isEmpty()) {
                            rejected++;
                            rows.add(new Object[]{lineNo, pid.isEmpty() ? "-" : pid, "REJECTED", "ID and Name cannot be blank"});
                            continue;
                        }

                        ShopZone zObj = mediator.getInventoryManager().getZone(zone);
                        if (zObj == null) {
                            rejected++;
                            rows.add(new Object[]{lineNo, pid, "REJECTED", "Unknown zone '" + zone + "' (use FOOD/ELEC/FASH/GROC)"});
                            continue;
                        }

                        double price;
                        int stock;
                        int param;
                        try {
                            price = Double.parseDouble(priceStr);
                            stock = Integer.parseInt(stockStr);
                            param = Integer.parseInt(paramStr);
                        } catch (NumberFormatException nfe) {
                            rejected++;
                            rows.add(new Object[]{lineNo, pid, "REJECTED", "Invalid numeric value in price/stock/param"});
                            continue;
                        }

                        if (price <= 0 || stock < 0 || param <= 0) {
                            rejected++;
                            rows.add(new Object[]{lineNo, pid, "REJECTED", "Price & param must be > 0 and stock >= 0"});
                            continue;
                        }

                        boolean exists = false;
                        try {
                            mediator.getInventoryManager().getProductById(pid);
                            exists = true;
                        } catch (ProductNotFoundException ignored) {
                        }
                        if (exists) {
                            rejected++;
                            rows.add(new Object[]{lineNo, pid, "REJECTED", "Duplicate SKU ID already in catalog"});
                            continue;
                        }

                        Product p = "Perishable".equalsIgnoreCase(type)
                                ? new PerishableProduct(pid, name, price, stock, zObj.getCategory(), param)
                                : new NonPerishableProduct(pid, name, price, stock, zObj.getCategory(), param);
                        mediator.getInventoryManager().addProduct(zone, p);
                        accepted++;
                        rows.add(new Object[]{lineNo, pid, "ACCEPTED", "Added '" + name + "' to " + zone + " (Stock: " + stock + ")"});
                    }
                } catch (final Exception ex) {
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            mediator.showToast(ToastManager.ToastType.ERROR, "Import Failed", ex.getMessage());
                        }
                    });
                    return;
                }

                final int accCount = accepted;
                final int rejCount = rejected;
                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        summaryModel.setRowCount(0);
                        for (Object[] r : rows) {
                            summaryModel.addRow(r);
                        }
                        lblTotalRows.setText(String.valueOf(accCount + rejCount));
                        lblAccepted.setText(String.valueOf(accCount));
                        lblRejected.setText(String.valueOf(rejCount));
                        mediator.notifyInventoryUpdated();
                        mediator.showToast(
                                rejCount > 0 ? ToastManager.ToastType.WARNING : ToastManager.ToastType.SUCCESS,
                                "CSV Import Complete",
                                accCount + " accepted, " + rejCount + " rejected.");
                    }
                });
            }
        }, "CsvImportWorker").start();
    }

    private File ensureCsvExt(File f) {
        return f.getName().toLowerCase().endsWith(".csv") ? f : new File(f.getAbsolutePath() + ".csv");
    }

    private static class StatusRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            String s = String.valueOf(value);
            boolean ok = "ACCEPTED".equals(s);
            setForeground(ok ? Theme.GREEN_SAFE : Theme.RED_ALERT);
            setFont(Theme.FONT_BODY_BOLD);
            setBackground(isSelected ? Theme.rowSelectionBg() : Theme.cardBg());
            return this;
        }
    }
}
