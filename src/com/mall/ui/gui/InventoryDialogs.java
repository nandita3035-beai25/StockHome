package com.mall.ui.gui;

import com.mall.exceptions.InvalidQuantityException;
import com.mall.exceptions.OutOfStockException;
import com.mall.exceptions.ProductNotFoundException;
import com.mall.model.Business;
import com.mall.model.NonPerishableProduct;
import com.mall.model.Outlet;
import com.mall.model.PerishableProduct;
import com.mall.model.Product;
import com.mall.model.SaleTransaction;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import javax.swing.AbstractAction;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Unified Form Dialogs with inline validation, disabled Save until valid,
 * Enter-to-submit, Esc-to-cancel, and non-blocking toast notifications.
 */
public final class InventoryDialogs {

    private InventoryDialogs() {
    }

    private static JDialog createThemedDialog(Component parent, String title) {
        Frame owner = (parent instanceof Frame) ? (Frame) parent
                : (Frame) SwingUtilities.getWindowAncestor(parent);
        final JDialog dialog = new JDialog(owner, title, true);
        dialog.getContentPane().setBackground(Theme.bg());
        dialog.setResizable(false);

        // Esc closes dialog
        dialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "CANCEL_DIALOG");
        dialog.getRootPane().getActionMap().put("CANCEL_DIALOG", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });
        return dialog;
    }

    private static JLabel createErrorLabel() {
        JLabel lbl = new JLabel(" ");
        lbl.setFont(Theme.FONT_SMALL);
        lbl.setForeground(Theme.RED_ALERT);
        return lbl;
    }

    private static void attachDocListener(JTextField field, final Runnable validator) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) { validator.run(); }
            @Override
            public void removeUpdate(DocumentEvent e) { validator.run(); }
            @Override
            public void changedUpdate(DocumentEvent e) { validator.run(); }
        });
    }

    public static void showRecordSaleDialog(Component parent, final MainFrame mainFrame, String preselectedId) {
        final JDialog dialog = createThemedDialog(parent, "Record Sale Transaction");

        JPanel root = new JPanel(new BorderLayout(0, Theme.SPACE_MD));
        root.setBackground(Theme.cardBg());
        root.setBorder(new EmptyBorder(18, 22, 16, 22));

        JLabel hdr = new JLabel("RECORD POINT-OF-SALE PURCHASE");
        hdr.setFont(Theme.FONT_HEADER);
        hdr.setForeground(Theme.titleAccent());
        root.add(hdr, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;
        gbc.insets = new Insets(2, 0, 2, 0);

        final JTextField idField = new JTextField(preselectedId != null ? preselectedId : "", 18);
        final JLabel idErr = createErrorLabel();
        final JLabel productInfoLbl = new JLabel("Enter a valid Product ID (e.g. FMN-MILK1L)");
        productInfoLbl.setFont(Theme.FONT_SMALL);
        productInfoLbl.setForeground(Theme.textMuted());

        final JTextField qtyField = new JTextField("1", 18);
        final JLabel qtyErr = createErrorLabel();

        JLabel lblId = new JLabel("Product ID:");
        lblId.setFont(Theme.FONT_BODY_BOLD);
        lblId.setForeground(Theme.text());

        JLabel lblQty = new JLabel("Quantity to Sell:");
        lblQty.setFont(Theme.FONT_BODY_BOLD);
        lblQty.setForeground(Theme.text());

        int r = 0;
        gbc.gridy = r++; form.add(lblId, gbc);
        gbc.gridy = r++; form.add(idField, gbc);
        gbc.gridy = r++; form.add(idErr, gbc);
        gbc.gridy = r++; form.add(productInfoLbl, gbc);
        gbc.insets = new Insets(10, 0, 2, 0);
        gbc.gridy = r++; form.add(lblQty, gbc);
        gbc.insets = new Insets(2, 0, 2, 0);
        gbc.gridy = r++; form.add(qtyField, gbc);
        gbc.gridy = r++; form.add(qtyErr, gbc);

        root.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        JButton cancelBtn = Theme.createOutlineButton("Cancel (Esc)");
        final JButton saveBtn = Theme.createButton("Record Sale (Enter)", Theme.GREEN_SAFE);
        footer.add(cancelBtn);
        footer.add(saveBtn);
        root.add(footer, BorderLayout.SOUTH);

        final Runnable validate = new Runnable() {
            @Override
            public void run() {
                String pid = idField.getText().trim().toUpperCase();
                Product found = null;
                boolean idValid = false;
                if (pid.isEmpty()) {
                    idErr.setText("Product ID is required.");
                    productInfoLbl.setText(" ");
                } else {
                    try {
                        found = mainFrame.getInventoryManager().getProductById(pid);
                        idValid = true;
                        idErr.setText(" ");
                        productInfoLbl.setText(String.format("%s | Stock: %d | Price: \u20B9%.2f",
                                found.getName(), found.getStock(), found.getPrice()));
                        productInfoLbl.setForeground(Theme.accentText());
                    } catch (ProductNotFoundException e) {
                        idErr.setText("No product found with ID '" + pid + "'.");
                        productInfoLbl.setText("Tip: Select a row or check IDs like F101, E201.");
                        productInfoLbl.setForeground(Theme.textMuted());
                    }
                }
                Theme.styleTextField(idField, !idValid);

                boolean qtyValid = false;
                String qStr = qtyField.getText().trim();
                if (qStr.isEmpty()) {
                    qtyErr.setText("Quantity is required.");
                } else {
                    try {
                        int q = Integer.parseInt(qStr);
                        if (q <= 0) {
                            qtyErr.setText("Quantity must be greater than 0.");
                        } else if (found != null && q > found.getStock()) {
                            qtyErr.setText("Exceeds available stock (" + found.getStock() + " units).");
                        } else {
                            qtyValid = true;
                            qtyErr.setText(" ");
                        }
                    } catch (NumberFormatException nfe) {
                        qtyErr.setText("Enter a valid whole number.");
                    }
                }
                Theme.styleTextField(qtyField, !qtyValid);
                saveBtn.setEnabled(idValid && qtyValid);
            }
        };

        attachDocListener(idField, validate);
        attachDocListener(qtyField, validate);

        cancelBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });

        saveBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String pid = idField.getText().trim().toUpperCase();
                int qty = Integer.parseInt(qtyField.getText().trim());
                try {
                    SaleTransaction tx = mainFrame.getInventoryManager().recordSale(pid, qty);
                    mainFrame.refreshAllPanels();
                    mainFrame.setStatusMessage("Sale recorded: " + qty + "x " + tx.getProductName()
                            + " (INR " + String.format("%.2f", tx.getTotalAmount()) + ")");
                    dialog.dispose();
                } catch (OutOfStockException oos) {
                    JOptionPane.showMessageDialog(dialog, oos.getMessage(), "Stockout Alert", JOptionPane.WARNING_MESSAGE);
                    validate.run();
                } catch (ProductNotFoundException pnfe) {
                    JOptionPane.showMessageDialog(dialog, pnfe.getMessage(), "Not Found", JOptionPane.ERROR_MESSAGE);
                    validate.run();
                } catch (InvalidQuantityException iqe) {
                    JOptionPane.showMessageDialog(dialog, iqe.getMessage(), "Invalid Quantity", JOptionPane.ERROR_MESSAGE);
                    validate.run();
                }
            }
        });

        dialog.getRootPane().setDefaultButton(saveBtn);
        validate.run();
        dialog.setContentPane(root);
        dialog.setMinimumSize(new Dimension(400, 290));
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    public static void showRestockDialog(Component parent, final MainFrame mainFrame, String preselectedId) {
        final JDialog dialog = createThemedDialog(parent, "Restock Product Inventory");

        JPanel root = new JPanel(new BorderLayout(0, Theme.SPACE_MD));
        root.setBackground(Theme.cardBg());
        root.setBorder(new EmptyBorder(18, 22, 16, 22));

        JLabel hdr = new JLabel("REPLENISH OUTLET STOCK");
        hdr.setFont(Theme.FONT_HEADER);
        hdr.setForeground(Theme.accentText());
        root.add(hdr, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;
        gbc.insets = new Insets(2, 0, 2, 0);

        final JTextField idField = new JTextField(preselectedId != null ? preselectedId : "", 18);
        final JLabel idErr = createErrorLabel();
        final JLabel productInfoLbl = new JLabel("Enter Product ID to restock");
        productInfoLbl.setFont(Theme.FONT_SMALL);
        productInfoLbl.setForeground(Theme.textMuted());

        final JTextField qtyField = new JTextField("25", 18);
        final JLabel qtyErr = createErrorLabel();

        JLabel lblId = new JLabel("Product ID:");
        lblId.setFont(Theme.FONT_BODY_BOLD);
        lblId.setForeground(Theme.text());

        JLabel lblQty = new JLabel("Units to Add:");
        lblQty.setFont(Theme.FONT_BODY_BOLD);
        lblQty.setForeground(Theme.text());

        int r = 0;
        gbc.gridy = r++; form.add(lblId, gbc);
        gbc.gridy = r++; form.add(idField, gbc);
        gbc.gridy = r++; form.add(idErr, gbc);
        gbc.gridy = r++; form.add(productInfoLbl, gbc);
        gbc.insets = new Insets(10, 0, 2, 0);
        gbc.gridy = r++; form.add(lblQty, gbc);
        gbc.insets = new Insets(2, 0, 2, 0);
        gbc.gridy = r++; form.add(qtyField, gbc);
        gbc.gridy = r++; form.add(qtyErr, gbc);

        root.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        JButton cancelBtn = Theme.createOutlineButton("Cancel (Esc)");
        final JButton saveBtn = Theme.createButton("Dispatch Restock (Enter)", Theme.TEAL);
        footer.add(cancelBtn);
        footer.add(saveBtn);
        root.add(footer, BorderLayout.SOUTH);

        final Runnable validate = new Runnable() {
            @Override
            public void run() {
                String pid = idField.getText().trim().toUpperCase();
                boolean idValid = false;
                if (pid.isEmpty()) {
                    idErr.setText("Product ID is required.");
                    productInfoLbl.setText(" ");
                } else {
                    try {
                        Product found = mainFrame.getInventoryManager().getProductById(pid);
                        idValid = true;
                        idErr.setText(" ");
                        productInfoLbl.setText(String.format("%s | Current Stock: %d", found.getName(), found.getStock()));
                        productInfoLbl.setForeground(Theme.accentText());
                    } catch (ProductNotFoundException e) {
                        idErr.setText("No product found with ID '" + pid + "'.");
                        productInfoLbl.setText(" ");
                    }
                }
                Theme.styleTextField(idField, !idValid);

                boolean qtyValid = false;
                String qStr = qtyField.getText().trim();
                if (qStr.isEmpty()) {
                    qtyErr.setText("Restock quantity is required.");
                } else {
                    try {
                        int q = Integer.parseInt(qStr);
                        if (q <= 0) {
                            qtyErr.setText("Must be greater than 0.");
                        } else if (q > 10000) {
                            qtyErr.setText("Max 10,000 units per shipment.");
                        } else {
                            qtyValid = true;
                            qtyErr.setText(" ");
                        }
                    } catch (NumberFormatException nfe) {
                        qtyErr.setText("Enter a valid whole number.");
                    }
                }
                Theme.styleTextField(qtyField, !qtyValid);
                saveBtn.setEnabled(idValid && qtyValid);
            }
        };

        attachDocListener(idField, validate);
        attachDocListener(qtyField, validate);

        cancelBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });

        saveBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                String pid = idField.getText().trim().toUpperCase();
                int qty = Integer.parseInt(qtyField.getText().trim());
                try {
                    mainFrame.getInventoryManager().restockProduct(pid, qty);
                    Product p = mainFrame.getInventoryManager().getProductById(pid);
                    mainFrame.refreshAllPanels();
                    mainFrame.setStatusMessage("Restock dispatched: +" + qty + " units to " + p.getOutletCode() + " - " + p.getName() + " (Now: " + p.getStock() + ")");
                    dialog.dispose();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Restock Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        dialog.getRootPane().setDefaultButton(saveBtn);
        validate.run();
        dialog.setContentPane(root);
        dialog.setMinimumSize(new Dimension(400, 290));
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    public static void showAddProductDialog(Component parent, final MainFrame mainFrame) {
        final JDialog dialog = createThemedDialog(parent, "Add New Product");

        JPanel root = new JPanel(new BorderLayout(0, Theme.SPACE_MD));
        root.setBackground(Theme.cardBg());
        root.setBorder(new EmptyBorder(18, 22, 16, 22));

        JLabel hdr = new JLabel("ADD NEW PRODUCT");
        hdr.setFont(Theme.FONT_HEADER);
        hdr.setForeground(Theme.titleAccent());
        root.add(hdr, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;
        gbc.insets = new Insets(2, 0, 2, 0);

        java.util.List<String> outletOpts = new java.util.ArrayList<String>();
        for (Outlet o : mainFrame.getInventoryManager().getOutlets().values()) {
            outletOpts.add(o.getOutletCode() + " (" + o.getName() + ")");
        }
        final JComboBox<String> outletCombo = new JComboBox<String>(outletOpts.toArray(new String[0]));
        final JTextField idField = new JTextField(16);
        final JLabel idErr = createErrorLabel();

        final JTextField nameField = new JTextField(16);
        final JLabel nameErr = createErrorLabel();

        final JTextField priceField = new JTextField("199.00", 10);
        final JLabel priceErr = createErrorLabel();

        final JTextField stockField = new JTextField("50", 10);
        final JLabel stockErr = createErrorLabel();

        final JRadioButton radioPerish = new JRadioButton("Perishable", true);
        final JRadioButton radioNonPerish = new JRadioButton("Non-Perishable");
        radioPerish.setOpaque(false);
        radioNonPerish.setOpaque(false);
        radioPerish.setForeground(Theme.text());
        radioNonPerish.setForeground(Theme.text());
        ButtonGroup bg = new ButtonGroup();
        bg.add(radioPerish);
        bg.add(radioNonPerish);

        JPanel radioRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        radioRow.setOpaque(false);
        radioRow.add(radioPerish);
        radioRow.add(radioNonPerish);

        final JLabel extraLabel = new JLabel("Shelf Life (Days):");
        extraLabel.setFont(Theme.FONT_BODY_BOLD);
        extraLabel.setForeground(Theme.text());
        final JTextField extraField = new JTextField("7", 10);
        final JLabel extraErr = createErrorLabel();

        radioPerish.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                extraLabel.setText("Shelf Life (Days):");
                extraField.setText("7");
            }
        });
        radioNonPerish.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                extraLabel.setText("Warranty (Months):");
                extraField.setText("12");
            }
        });

        int r = 0;
        gbc.gridy = r++; form.add(styledLabel("Target Outlet:"), gbc);
        gbc.gridy = r++; form.add(outletCombo, gbc);
        gbc.gridy = r++; form.add(styledLabel("Unique Product ID (e.g. P109):"), gbc);
        gbc.gridy = r++; form.add(idField, gbc);
        gbc.gridy = r++; form.add(idErr, gbc);
        gbc.gridy = r++; form.add(styledLabel("Product Name:"), gbc);
        gbc.gridy = r++; form.add(nameField, gbc);
        gbc.gridy = r++; form.add(nameErr, gbc);
        gbc.gridy = r++; form.add(styledLabel("Retail Price (\u20B9):"), gbc);
        gbc.gridy = r++; form.add(priceField, gbc);
        gbc.gridy = r++; form.add(priceErr, gbc);
        gbc.gridy = r++; form.add(styledLabel("Initial Stock:"), gbc);
        gbc.gridy = r++; form.add(stockField, gbc);
        gbc.gridy = r++; form.add(stockErr, gbc);
        gbc.gridy = r++; form.add(radioRow, gbc);
        gbc.gridy = r++; form.add(extraLabel, gbc);
        gbc.gridy = r++; form.add(extraField, gbc);
        gbc.gridy = r++; form.add(extraErr, gbc);

        root.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        JButton cancelBtn = Theme.createOutlineButton("Cancel (Esc)");
        final JButton saveBtn = Theme.createButton("Save Product (Enter)", Theme.GOLD);
        footer.add(cancelBtn);
        footer.add(saveBtn);
        root.add(footer, BorderLayout.SOUTH);

        final Runnable validate = new Runnable() {
            @Override
            public void run() {
                String pid = idField.getText().trim().toUpperCase();
                boolean idOk = false;
                if (pid.isEmpty()) {
                    idErr.setText("Product ID is required.");
                } else if (!pid.matches("[A-Z0-9_-]{2,12}")) {
                    idErr.setText("Use 2-12 letters/digits (e.g. P109).");
                } else {
                    boolean exists = false;
                    try {
                        mainFrame.getInventoryManager().getProductById(pid);
                        exists = true;
                    } catch (ProductNotFoundException ignored) {
                    }
                    if (exists) {
                        idErr.setText("Product ID '" + pid + "' already exists.");
                    } else {
                        idOk = true;
                        idErr.setText(" ");
                    }
                }
                Theme.styleTextField(idField, !idOk);

                String name = nameField.getText().trim();
                boolean nameOk = !name.isEmpty() && name.length() >= 2;
                nameErr.setText(nameOk ? " " : "Name must be at least 2 characters.");
                Theme.styleTextField(nameField, !nameOk);

                boolean priceOk = false;
                try {
                    double pr = Double.parseDouble(priceField.getText().trim());
                    if (pr > 0) {
                        priceOk = true;
                        priceErr.setText(" ");
                    } else {
                        priceErr.setText("Price must be > 0.");
                    }
                } catch (NumberFormatException nfe) {
                    priceErr.setText("Enter a valid decimal price.");
                }
                Theme.styleTextField(priceField, !priceOk);

                boolean stockOk = false;
                try {
                    int st = Integer.parseInt(stockField.getText().trim());
                    if (st >= 0) {
                        stockOk = true;
                        stockErr.setText(" ");
                    } else {
                        stockErr.setText("Stock cannot be negative.");
                    }
                } catch (NumberFormatException nfe) {
                    stockErr.setText("Enter a valid whole number.");
                }
                Theme.styleTextField(stockField, !stockOk);

                boolean extraOk = false;
                try {
                    int ex = Integer.parseInt(extraField.getText().trim());
                    if (ex > 0) {
                        extraOk = true;
                        extraErr.setText(" ");
                    } else {
                        extraErr.setText("Must be > 0.");
                    }
                } catch (NumberFormatException nfe) {
                    extraErr.setText("Enter a valid whole number.");
                }
                Theme.styleTextField(extraField, !extraOk);

                saveBtn.setEnabled(idOk && nameOk && priceOk && stockOk && extraOk);
            }
        };

        attachDocListener(idField, validate);
        attachDocListener(nameField, validate);
        attachDocListener(priceField, validate);
        attachDocListener(stockField, validate);
        attachDocListener(extraField, validate);

        cancelBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                dialog.dispose();
            }
        });

        saveBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                try {
                    String pid = idField.getText().trim().toUpperCase();
                    String name = nameField.getText().trim();
                    double price = Double.parseDouble(priceField.getText().trim());
                    int stock = Integer.parseInt(stockField.getText().trim());
                    int extra = Integer.parseInt(extraField.getText().trim());

                    String selOut = String.valueOf(outletCombo.getSelectedItem());
                    String outletCode = selOut.split(" ")[0].trim().toUpperCase();
                    Business biz = mainFrame.getInventoryManager().getBusinessForOutlet(outletCode);
                    String category = biz != null ? biz.getBusinessType() : "General";

                    Product p = radioPerish.isSelected()
                            ? new PerishableProduct(pid, pid, name, price, stock, category, "pcs", "", extra, null)
                            : new NonPerishableProduct(pid, pid, name, price, stock, category, "pcs", "", extra, null);

                    mainFrame.getInventoryManager().addProduct(outletCode, p);
                    mainFrame.refreshAllPanels();
                    mainFrame.setStatusMessage("Added new product [" + pid + "] " + name + " at " + outletCode);
                    dialog.dispose();
                } catch (Exception ex) {
                    JOptionPane.showMessageDialog(dialog, ex.getMessage(), "Error Adding Product", JOptionPane.ERROR_MESSAGE);
                }
            }
        });

        dialog.getRootPane().setDefaultButton(saveBtn);
        validate.run();
        dialog.setContentPane(root);
        dialog.setMinimumSize(new Dimension(420, 520));
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    private static JLabel styledLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(Theme.FONT_BODY_BOLD);
        l.setForeground(Theme.text());
        return l;
    }

    public static void showAddBusinessDialog(Component parent, final MainFrame mainFrame) {
        final JDialog dialog = createThemedDialog(parent, "Register New Business");
        JPanel root = new JPanel(new BorderLayout(0, Theme.SPACE_MD));
        root.setBackground(Theme.cardBg());
        root.setBorder(new EmptyBorder(18, 22, 16, 22));

        JLabel hdr = new JLabel("ADD NEW BUSINESS");
        hdr.setFont(Theme.FONT_HEADER);
        hdr.setForeground(Theme.titleAccent());
        root.add(hdr, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;
        gbc.insets = new Insets(3, 0, 3, 0);

        final JTextField idField = new JTextField("BIZ-CUSTOM", 16);
        final JTextField nameField = new JTextField(16);
        final JComboBox<String> typeCombo = new JComboBox<String>(new String[]{
            "Grocery", "Clothing", "Electronics", "Pharmacy", "Bakery", "Cosmetics", "Stationery", "Furniture", "Custom"
        });
        typeCombo.setEditable(true);
        final JTextField ownerField = new JTextField("Aarav Sharma", 16);

        int r = 0;
        gbc.gridy = r++; form.add(styledLabel("Business ID:"), gbc);
        gbc.gridy = r++; form.add(idField, gbc);
        gbc.gridy = r++; form.add(styledLabel("Business Name:"), gbc);
        gbc.gridy = r++; form.add(nameField, gbc);
        gbc.gridy = r++; form.add(styledLabel("Business Type:"), gbc);
        gbc.gridy = r++; form.add(typeCombo, gbc);
        gbc.gridy = r++; form.add(styledLabel("Owner Name:"), gbc);
        gbc.gridy = r++; form.add(ownerField, gbc);
        root.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        JButton cancelBtn = Theme.createOutlineButton("Cancel");
        JButton saveBtn = Theme.createButton("Create Business", Theme.TEAL);
        cancelBtn.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { dialog.dispose(); }
        });
        saveBtn.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) {
                String bid = idField.getText().trim().toUpperCase();
                String bname = nameField.getText().trim();
                String btype = String.valueOf(typeCombo.getSelectedItem()).trim();
                String bowner = ownerField.getText().trim();
                if (bid.isEmpty() || bname.isEmpty()) {
                    JOptionPane.showMessageDialog(dialog, "Business ID and Name are required.", "Validation", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                mainFrame.getInventoryManager().registerBusiness(new Business(bid, bname, btype, bowner));
                mainFrame.refreshAllPanels();
                mainFrame.setStatusMessage("Registered Business: " + bname + " (" + btype + ")");
                dialog.dispose();
            }
        });
        footer.add(cancelBtn);
        footer.add(saveBtn);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setMinimumSize(new Dimension(390, 340));
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    public static void showAddOutletDialog(Component parent, final MainFrame mainFrame) {
        final JDialog dialog = createThemedDialog(parent, "Add Retail Outlet");
        JPanel root = new JPanel(new BorderLayout(0, Theme.SPACE_MD));
        root.setBackground(Theme.cardBg());
        root.setBorder(new EmptyBorder(18, 22, 16, 22));

        JLabel hdr = new JLabel("ADD OUTLET TO BUSINESS");
        hdr.setFont(Theme.FONT_HEADER);
        hdr.setForeground(Theme.titleAccent());
        root.add(hdr, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.gridx = 0;
        gbc.insets = new Insets(3, 0, 3, 0);

        java.util.List<String> bizList = new java.util.ArrayList<String>();
        for (Business b : mainFrame.getInventoryManager().getBusinesses().values()) {
            bizList.add(b.getBusinessId() + " (" + b.getName() + ")");
        }
        final JComboBox<String> bizCombo = new JComboBox<String>(bizList.toArray(new String[0]));
        final JTextField codeField = new JTextField(14);
        final JTextField nameField = new JTextField(16);
        final JTextField locField = new JTextField("Sector 17", 16);

        int r = 0;
        gbc.gridy = r++; form.add(styledLabel("Parent Business:"), gbc);
        gbc.gridy = r++; form.add(bizCombo, gbc);
        gbc.gridy = r++; form.add(styledLabel("Outlet Code (e.g. FM-WEST):"), gbc);
        gbc.gridy = r++; form.add(codeField, gbc);
        gbc.gridy = r++; form.add(styledLabel("Outlet Name:"), gbc);
        gbc.gridy = r++; form.add(nameField, gbc);
        gbc.gridy = r++; form.add(styledLabel("Location:"), gbc);
        gbc.gridy = r++; form.add(locField, gbc);
        root.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        footer.setOpaque(false);
        JButton cancelBtn = Theme.createOutlineButton("Cancel");
        JButton saveBtn = Theme.createButton("Add Outlet", Theme.TEAL);
        cancelBtn.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) { dialog.dispose(); }
        });
        saveBtn.addActionListener(new ActionListener() {
            @Override public void actionPerformed(ActionEvent e) {
                String bizSel = String.valueOf(bizCombo.getSelectedItem());
                String bizId = bizSel.split(" ")[0].trim().toUpperCase();
                String code = codeField.getText().trim().toUpperCase();
                String oname = nameField.getText().trim();
                String oloc = locField.getText().trim();
                if (code.isEmpty() || oname.isEmpty()) {
                    JOptionPane.showMessageDialog(dialog, "Outlet Code and Name are required.", "Validation", JOptionPane.WARNING_MESSAGE);
                    return;
                }
                mainFrame.getInventoryManager().registerOutlet(new Outlet(code, bizId, oname, oloc));
                mainFrame.refreshAllPanels();
                mainFrame.setStatusMessage("Registered Outlet [" + code + "] " + oname + " under " + bizId);
                dialog.dispose();
            }
        });
        footer.add(cancelBtn);
        footer.add(saveBtn);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setMinimumSize(new Dimension(390, 350));
        dialog.pack();
        dialog.setLocationRelativeTo(parent);
        dialog.setVisible(true);
    }

    public static String findOutletForProduct(MainFrame mainFrame, String productId) {
        for (Outlet o : mainFrame.getInventoryManager().getOutlets().values()) {
            if (o.hasProduct(productId)) {
                return o.getOutletCode();
            }
        }
        return "FM-NORTH";
    }
}
