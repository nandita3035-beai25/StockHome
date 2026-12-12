package com.mall.ui.gui;

import com.mall.model.NonPerishableProduct;
import com.mall.model.PerishableProduct;
import com.mall.model.Product;
import com.mall.service.InventoryManager;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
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
import javax.swing.table.DefaultTableModel;

/**
 * Screen: Data Store Status, Collection Health, and Snapshot Backup.
 */
public class DatabaseBackupPanel extends JPanel implements InventoryListener {

    private final GuiMediator mediator;
    private final JLabel lblEngineStatus;
    private final JLabel lblCollectionsCount;
    private final JLabel lblLastBackup;
    private final DefaultTableModel auditModel;
    private final JTable auditTable;
    private final JScrollPane scrollPane;
    private String lastBackupInfo = "None yet";

    public DatabaseBackupPanel(final GuiMediator mediator) {
        this.mediator = mediator;
        mediator.addInventoryListener(this);

        setLayout(new BorderLayout(0, Theme.SPACE_MD));
        setOpaque(false);
        setBorder(new EmptyBorder(Theme.SPACE_MD, Theme.SPACE_LG, Theme.SPACE_MD, Theme.SPACE_LG));

        // Top Header Card
        JPanel topCard = Theme.createCard();
        topCard.setLayout(new BorderLayout(10, 6));

        JPanel titleBox = new JPanel(new BorderLayout(0, 2));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("DATA STORE STATUS & BACKUP");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.titleAccent());
        JLabel sub = new JLabel("In-Memory Thread-Safe Collections Store (HashMap + LinkedHashMap + PriorityQueue + ArrayDeque) & Local Backup");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.textMuted());
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(sub, BorderLayout.SOUTH);
        topCard.add(titleBox, BorderLayout.NORTH);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btnRow.setOpaque(false);

        JButton quickBackupBtn = Theme.createButton("Quick Backup (stockhome_backup.csv)", Theme.GREEN_SAFE);
        quickBackupBtn.setToolTipText("Write full inventory + 14-day sales history snapshot to disk");
        quickBackupBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                writeBackupFile(new File("stockhome_backup.csv"));
            }
        });

        JButton chooseBackupBtn = Theme.createButton("Save Backup As...", Theme.TEAL);
        chooseBackupBtn.setToolTipText("Choose custom location for full snapshot backup");
        chooseBackupBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                JFileChooser chooser = new JFileChooser();
                chooser.setDialogTitle("Save Inventory Snapshot Backup");
                chooser.setFileFilter(new FileNameExtensionFilter("CSV Snapshot (*.csv)", "csv"));
                chooser.setSelectedFile(new File("stockhome_backup.csv"));
                if (chooser.showSaveDialog(DatabaseBackupPanel.this) == JFileChooser.APPROVE_OPTION) {
                    File f = chooser.getSelectedFile();
                    if (!f.getName().toLowerCase().endsWith(".csv")) {
                        f = new File(f.getAbsolutePath() + ".csv");
                    }
                    writeBackupFile(f);
                }
            }
        });

        btnRow.add(quickBackupBtn);
        btnRow.add(chooseBackupBtn);
        topCard.add(btnRow, BorderLayout.SOUTH);
        add(topCard, BorderLayout.NORTH);

        // Center Metrics + Audit Table
        JPanel center = new JPanel(new BorderLayout(0, Theme.SPACE_MD));
        center.setOpaque(false);

        JPanel stats = new JPanel(new GridLayout(1, 3, Theme.SPACE_MD, 0));
        stats.setOpaque(false);
        lblEngineStatus = new JLabel("ONLINE (SYNC)", SwingConstants.CENTER);
        lblCollectionsCount = new JLabel("0 SKUs", SwingConstants.CENTER);
        lblLastBackup = new JLabel("None yet", SwingConstants.CENTER);
        stats.add(makeCard("STORE ENGINE", lblEngineStatus, Theme.GREEN_SAFE));
        stats.add(makeCard("INDEXED RECORDS", lblCollectionsCount, Theme.GOLD));
        stats.add(makeCard("LAST SNAPSHOT BACKUP", lblLastBackup, Theme.TEAL));
        center.add(stats, BorderLayout.NORTH);

        JPanel tableCard = Theme.createCard();
        tableCard.setLayout(new BorderLayout(0, 8));
        JLabel tblTitle = new JLabel("RECENT STORE AUDIT LOG (LINKEDLIST BUFFER)");
        tblTitle.setFont(Theme.FONT_HEADER);
        tblTitle.setForeground(Theme.accentText());
        tableCard.add(tblTitle, BorderLayout.NORTH);

        auditModel = new DefaultTableModel(new String[]{"#", "Audit Event Description"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        auditTable = new JTable(auditModel);
        Theme.styleTable(auditTable);
        auditTable.getColumnModel().getColumn(0).setPreferredWidth(60);
        auditTable.getColumnModel().getColumn(1).setPreferredWidth(720);

        scrollPane = new JScrollPane(auditTable);
        Theme.styleScrollPane(scrollPane);
        tableCard.add(scrollPane, BorderLayout.CENTER);
        center.add(tableCard, BorderLayout.CENTER);

        add(center, BorderLayout.CENTER);

        Theme.addThemeChangeListener(new Runnable() {
            @Override
            public void run() {
                Theme.styleTable(auditTable);
                Theme.styleScrollPane(scrollPane);
                repaint();
            }
        });

        refreshStatus();
    }

    private JPanel makeCard(String title, JLabel val, Color col) {
        JPanel card = Theme.createCard();
        card.setLayout(new BorderLayout(0, 4));
        JLabel t = new JLabel(title);
        t.setFont(Theme.FONT_SMALL);
        t.setForeground(Theme.textMuted());
        val.setFont(new Font("Segoe UI", Font.BOLD, 18));
        val.setForeground(col);
        card.add(t, BorderLayout.NORTH);
        card.add(val, BorderLayout.CENTER);
        return card;
    }

    private void writeBackupFile(final File target) {
        final List<Product> products = new ArrayList<Product>(mediator.getInventoryManager().getAlphabeticalCatalog().values());
        new Thread(new Runnable() {
            @Override
            public void run() {
                try (BufferedWriter bw = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(target), "UTF-8"))) {
                    bw.write("ID,Name,Zone,Price,Stock,TodaysSales,Type,Param,History14Day");
                    bw.newLine();
                    for (Product p : products) {
                        String zone = InventoryDialogs.findZoneForProduct(mediator, p.getId());
                        String type = (p instanceof PerishableProduct) ? "Perishable" : "NonPerishable";
                        int param = (p instanceof PerishableProduct)
                                ? ((PerishableProduct) p).getShelfLifeDays()
                                : ((NonPerishableProduct) p).getWarrantyMonths();
                        StringBuilder histSb = new StringBuilder();
                        List<Integer> hist = p.getSalesHistory();
                        for (int i = 0; i < hist.size(); i++) {
                            if (i > 0) histSb.append("|");
                            histSb.append(hist.get(i));
                        }
                        bw.write(String.format("%s,%s,%s,%.2f,%d,%d,%s,%d,%s",
                                p.getId(), p.getName().replace(",", " "), zone,
                                p.getPrice(), p.getStock(), p.getTodaysSales(),
                                type, param, histSb.toString()));
                        bw.newLine();
                    }
                    final String stamp = new SimpleDateFormat("HH:mm:ss").format(new Date()) + " (" + target.getName() + ")";
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            lastBackupInfo = stamp;
                            lblLastBackup.setText(stamp);
                            mediator.showToast(ToastManager.ToastType.SUCCESS, "Backup Created",
                                    "Saved " + products.size() + " SKUs + 14-day history to " + target.getName());
                        }
                    });
                } catch (final Exception ex) {
                    SwingUtilities.invokeLater(new Runnable() {
                        @Override
                        public void run() {
                            mediator.showToast(ToastManager.ToastType.ERROR, "Backup Error", ex.getMessage());
                        }
                    });
                }
            }
        }, "SnapshotBackupWorker").start();
    }

    @Override
    public void onInventoryUpdated() {
        refreshStatus();
    }

    private void refreshStatus() {
        InventoryManager mgr = mediator.getInventoryManager();
        lblCollectionsCount.setText(mgr.getTotalProductCount() + " SKUs | " + mgr.getUndoStack().size() + " Undo");
        lblLastBackup.setText(lastBackupInfo);

        auditModel.setRowCount(0);
        List<String> logs = mgr.getRecentActivityLog();
        for (int i = 0; i < logs.size(); i++) {
            auditModel.addRow(new Object[]{i + 1, logs.get(i)});
        }
    }
}
