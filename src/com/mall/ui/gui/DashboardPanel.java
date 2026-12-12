package com.mall.ui.gui;

import com.mall.model.Product;
import com.mall.model.ReorderSuggestion;
import com.mall.model.ShopZone;
import com.mall.model.UrgencyLevel;
import com.mall.service.InventoryManager;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

/**
 * Home Screen: Executive Inventory Dashboard & Custom Graphics2D Charts.
 *
 * Features:
 * - 4 KPI cards with smooth count-up animation (Total Products, Critical, Warning, Today's Sales)
 * - Top 5 Urgent Items panel with instant Sell / Restock quick actions
 * - 3 custom Graphics2D charts with titles, axis labels, legends, and hover tooltips:
 *   1. Sales Trend per Product (14-day curve + WMA line)
 *   2. Days-Left Bars with shaded Critical / Warning / Safe zones
 *   3. Zone Comparison grouped chart (Stock vs 14-Day Sales)
 */
public class DashboardPanel extends JPanel implements InventoryListener {

    private final GuiMediator mediator;

    private int targetTotalProducts = 0;
    private int targetCriticalCount = 0;
    private int targetWarningCount = 0;
    private int targetTodaysSales = 0;

    private int animTotalProducts = 0;
    private int animCriticalCount = 0;
    private int animWarningCount = 0;
    private int animTodaysSales = 0;

    private final JLabel lblValProducts;
    private final JLabel lblValCritical;
    private final JLabel lblValWarning;
    private final JLabel lblValTodaysSales;

    private final JPanel urgentRowsContainer;
    private final JScrollPane scrollPane;
    private final JComboBox<String> productSelector;
    private final List<String> selectorIds = new ArrayList<String>();
    private boolean updatingSelector = false;

    private final ProductSalesTrendChartPanel productTrendChart;
    private final StockoutGaugePanel stockoutGaugeChart;
    private final ZoneComparisonChartPanel zoneComparisonChart;

    private final Timer countUpTimer;

    public DashboardPanel(final GuiMediator mediator) {
        this.mediator = mediator;
        mediator.addInventoryListener(this);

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

        kpiRow.add(createKpiCard("TOTAL PRODUCTS", lblValProducts, Theme.GOLD, "Active catalog SKUs"));
        kpiRow.add(createKpiCard("CRITICAL ALERTS", lblValCritical, Theme.RED_ALERT, "Stockout in <= 2 days"));
        kpiRow.add(createKpiCard("WARNING BUFFER", lblValWarning, Theme.YELLOW_WARN, "Stockout in 3-5 days"));
        kpiRow.add(createKpiCard("TODAY'S SALES", lblValTodaysSales, Theme.TEAL, "Units sold in current day"));

        add(kpiRow, BorderLayout.NORTH);

        // 2. Main Scrollable Body (Top 5 Urgent + 3 Charts)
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
        viewAllBtn.setToolTipText("Jump to full Min-Heap Reorder Queue");
        viewAllBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                mediator.navigateTo("REORDERS", null);
            }
        });
        urgentHeader.add(viewAllBtn, BorderLayout.EAST);
        urgentCard.add(urgentHeader, BorderLayout.NORTH);

        urgentRowsContainer = new JPanel(new GridLayout(0, 1, 0, 6));
        urgentRowsContainer.setOpaque(false);
        urgentCard.add(urgentRowsContainer, BorderLayout.CENTER);

        gbc.gridy = 0;
        body.add(urgentCard, gbc);

        // 2B. Charts Row 1: Days-Left with Colored Zones + Zone Comparison
        JPanel chartsRow1 = new JPanel(new GridLayout(1, 2, Theme.SPACE_MD, 0));
        chartsRow1.setOpaque(false);
        stockoutGaugeChart = new StockoutGaugePanel();
        zoneComparisonChart = new ZoneComparisonChartPanel();
        chartsRow1.add(stockoutGaugeChart);
        chartsRow1.add(zoneComparisonChart);

        gbc.gridy = 1;
        body.add(chartsRow1, gbc);

        // 2C. Charts Row 2: Sales Trend per Product (with selector)
        JPanel trendWrapper = Theme.createCard();
        trendWrapper.setLayout(new BorderLayout(0, 8));
        trendWrapper.setPreferredSize(new Dimension(900, 310));

        JPanel trendHeader = new JPanel(new BorderLayout());
        trendHeader.setOpaque(false);
        JLabel trendTitle = new JLabel("SALES TREND PER PRODUCT (14-DAY HISTORY & WMA)");
        trendTitle.setFont(Theme.FONT_HEADER);
        trendTitle.setForeground(Theme.accentText());
        trendHeader.add(trendTitle, BorderLayout.WEST);

        JPanel selPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        selPanel.setOpaque(false);
        JLabel selLbl = new JLabel("Select Product:");
        selLbl.setFont(Theme.FONT_SMALL);
        selLbl.setForeground(Theme.textMuted());
        productSelector = new JComboBox<String>();
        productSelector.setFont(Theme.FONT_SMALL);
        productSelector.setToolTipText("Choose a product to inspect its 14-day sales trend");
        productSelector.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!updatingSelector) {
                    productTrendChart.repaint();
                }
            }
        });
        selPanel.add(selLbl);
        selPanel.add(productSelector);
        trendHeader.add(selPanel, BorderLayout.EAST);

        trendWrapper.add(trendHeader, BorderLayout.NORTH);
        productTrendChart = new ProductSalesTrendChartPanel();
        trendWrapper.add(productTrendChart, BorderLayout.CENTER);

        gbc.gridy = 2;
        gbc.insets = new Insets(0, 0, 4, 0);
        body.add(trendWrapper, gbc);

        scrollPane = new JScrollPane(body);
        scrollPane.getViewport().setBackground(Theme.bg());
        scrollPane.setOpaque(false);
        scrollPane.getViewport().setOpaque(true);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        add(scrollPane, BorderLayout.CENTER);

        // Timer for count-up animation
        countUpTimer = new Timer(25, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                boolean done = true;
                if (animTotalProducts != targetTotalProducts) {
                    animTotalProducts = stepTowards(animTotalProducts, targetTotalProducts);
                    done = false;
                }
                if (animCriticalCount != targetCriticalCount) {
                    animCriticalCount = stepTowards(animCriticalCount, targetCriticalCount);
                    done = false;
                }
                if (animWarningCount != targetWarningCount) {
                    animWarningCount = stepTowards(animWarningCount, targetWarningCount);
                    done = false;
                }
                if (animTodaysSales != targetTodaysSales) {
                    animTodaysSales = stepTowards(animTodaysSales, targetTodaysSales);
                    done = false;
                }

                lblValProducts.setText(String.valueOf(animTotalProducts));
                lblValCritical.setText(String.valueOf(animCriticalCount));
                lblValWarning.setText(String.valueOf(animWarningCount));
                lblValTodaysSales.setText(String.valueOf(animTodaysSales));

                if (done) {
                    countUpTimer.stop();
                }
            }
        });

        Theme.addThemeChangeListener(new Runnable() {
            @Override
            public void run() {
                scrollPane.getViewport().setBackground(Theme.bg());
                refreshUrgentItems();
                repaint();
            }
        });

        refreshProductSelector();
        calculateMetrics();
        refreshUrgentItems();
        startCountUp();
    }

    private int stepTowards(int current, int target) {
        if (current < target) {
            return current + Math.max(1, (target - current + 3) / 4);
        }
        return current - Math.max(1, (current - target + 3) / 4);
    }

    private JPanel createKpiCard(String title, JLabel valLabel, Color accentColor, String sub) {
        JPanel card = Theme.createCard();
        card.setLayout(new BorderLayout(0, 4));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(Theme.FONT_BODY_BOLD);
        titleLbl.setForeground(Theme.textMuted());
        card.add(titleLbl, BorderLayout.NORTH);

        valLabel.setFont(new Font("Segoe UI", Font.BOLD, 34));
        valLabel.setForeground(accentColor);
        card.add(valLabel, BorderLayout.CENTER);

        JLabel subLbl = new JLabel(sub);
        subLbl.setFont(Theme.FONT_SMALL);
        subLbl.setForeground(Theme.textMuted());
        card.add(subLbl, BorderLayout.SOUTH);

        return card;
    }

    private void calculateMetrics() {
        InventoryManager mgr = mediator.getInventoryManager();
        targetTotalProducts = mgr.getTotalProductCount();

        int crit = 0;
        int warn = 0;
        int todaySold = 0;

        for (Product p : mgr.getAlphabeticalCatalog().values()) {
            todaySold += p.getTodaysSales();
            int days = mgr.getDemandPredictor().estimateDaysUntilStockout(p);
            if (days <= 2) {
                crit++;
            } else if (days <= 5) {
                warn++;
            }
        }

        targetCriticalCount = crit;
        targetWarningCount = warn;
        targetTodaysSales = todaySold;
    }

    private void startCountUp() {
        animTotalProducts = 0;
        animCriticalCount = 0;
        animWarningCount = 0;
        animTodaysSales = 0;
        countUpTimer.start();
    }

    private void refreshProductSelector() {
        updatingSelector = true;
        String prevSelected = getSelectedProductId();
        productSelector.removeAllItems();
        selectorIds.clear();

        List<Product> top = mediator.getInventoryManager().getTopSellersReport();
        int matchIdx = 0;
        for (int i = 0; i < top.size(); i++) {
            Product p = top.get(i);
            selectorIds.add(p.getId());
            productSelector.addItem("[" + p.getId() + "] " + p.getName());
            if (p.getId().equals(prevSelected)) {
                matchIdx = i;
            }
        }
        if (productSelector.getItemCount() > 0) {
            productSelector.setSelectedIndex(matchIdx);
        }
        updatingSelector = false;
    }

    private String getSelectedProductId() {
        int idx = productSelector != null ? productSelector.getSelectedIndex() : -1;
        if (idx >= 0 && idx < selectorIds.size()) {
            return selectorIds.get(idx);
        }
        return null;
    }

    private void refreshUrgentItems() {
        urgentRowsContainer.removeAll();
        PriorityQueue<ReorderSuggestion> pq = mediator.getInventoryManager().generateUrgencyQueue();
        int shown = 0;

        while (!pq.isEmpty() && shown < 5) {
            final ReorderSuggestion sug = pq.poll();
            final Product p = sug.getProduct();
            shown++;

            JPanel row = new JPanel(new BorderLayout(12, 0));
            row.setOpaque(true);
            row.setBackground(Theme.inputBg());
            row.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(Theme.cardBorder(), 1, true),
                    new EmptyBorder(6, 12, 6, 10)));

            // Left info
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
                    BorderFactory.createLineBorder(badgeCol, 1, true),
                    new EmptyBorder(2, 6, 2, 6)));

            String daysTxt = sug.getDaysUntilStockout() >= 999 ? "No Sales" : (sug.getDaysUntilStockout() + "d left");
            JLabel nameLbl = new JLabel("[" + p.getId() + "] " + p.getName() + "  |  Stock: " + p.getStock() + "  (" + daysTxt + ")");
            nameLbl.setFont(Theme.FONT_BODY);
            nameLbl.setForeground(Theme.text());

            left.add(rankLbl);
            left.add(badgeLbl);
            left.add(nameLbl);
            row.add(left, BorderLayout.CENTER);

            // Right quick action buttons
            JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
            actions.setOpaque(false);
            JButton sellBtn = Theme.createButton("Sell", Theme.GREEN_SAFE);
            sellBtn.setFont(Theme.FONT_SMALL);
            sellBtn.setBorder(new EmptyBorder(4, 10, 4, 10));
            sellBtn.setToolTipText("Record sale for " + p.getName());
            sellBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    InventoryDialogs.showRecordSaleDialog(DashboardPanel.this, mediator, p.getId());
                }
            });

            JButton restockBtn = Theme.createButton("Restock", Theme.TEAL);
            restockBtn.setFont(Theme.FONT_SMALL);
            restockBtn.setBorder(new EmptyBorder(4, 10, 4, 10));
            restockBtn.setToolTipText("Replenish stock for " + p.getName());
            restockBtn.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    InventoryDialogs.showRestockDialog(DashboardPanel.this, mediator, p.getId());
                }
            });

            actions.add(sellBtn);
            actions.add(restockBtn);
            row.add(actions, BorderLayout.EAST);

            urgentRowsContainer.add(row);
        }

        if (shown == 0) {
            JLabel emptyLbl = new JLabel("All boutiques are healthy — no urgent stockout items in queue.", SwingConstants.CENTER);
            emptyLbl.setFont(Theme.FONT_BODY);
            emptyLbl.setForeground(Theme.GREEN_SAFE);
            emptyLbl.setBorder(new EmptyBorder(14, 0, 14, 0));
            urgentRowsContainer.add(emptyLbl);
        }

        urgentRowsContainer.revalidate();
        urgentRowsContainer.repaint();
    }

    @Override
    public void onInventoryUpdated() {
        refreshProductSelector();
        calculateMetrics();
        refreshUrgentItems();
        if (!countUpTimer.isRunning()) {
            countUpTimer.start();
        }
        stockoutGaugeChart.repaint();
        zoneComparisonChart.repaint();
        productTrendChart.repaint();
    }

    // =========================================================================
    // CHART 1: DAYS-LEFT BARS WITH COLORED ZONES + LEGEND + HOVER TOOLTIP
    // =========================================================================
    private class StockoutGaugePanel extends JPanel {
        private final List<Rectangle> hitBoxes = new ArrayList<Rectangle>();
        private final List<Product> hitProducts = new ArrayList<Product>();
        private int hoveredIndex = -1;
        private Point mousePt = null;

        StockoutGaugePanel() {
            setOpaque(false);
            setPreferredSize(new Dimension(480, 270));
            addMouseMotionListener(new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    mousePt = e.getPoint();
                    int prev = hoveredIndex;
                    hoveredIndex = -1;
                    for (int i = 0; i < hitBoxes.size(); i++) {
                        if (hitBoxes.get(i).contains(mousePt)) {
                            hoveredIndex = i;
                            break;
                        }
                    }
                    if (prev != hoveredIndex || hoveredIndex >= 0) {
                        repaint();
                    }
                }
            });
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseExited(MouseEvent e) {
                    hoveredIndex = -1;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            // Card container
            g2.setColor(Theme.shadowColor());
            g2.fillRoundRect(2, 3, w - 4, h - 4, Theme.RADIUS_CARD, Theme.RADIUS_CARD);
            g2.setColor(Theme.cardBg());
            g2.fillRoundRect(0, 0, w - 3, h - 4, Theme.RADIUS_CARD, Theme.RADIUS_CARD);
            g2.setColor(Theme.cardBorder());
            g2.drawRoundRect(0, 0, w - 3, h - 4, Theme.RADIUS_CARD, Theme.RADIUS_CARD);

            // Title & Legend
            g2.setColor(Theme.RED_ALERT);
            g2.setFont(Theme.FONT_HEADER);
            g2.drawString("DAYS LEFT UNTIL STOCKOUT (COLORED ZONES)", 16, 26);

            g2.setFont(Theme.FONT_SMALL);
            drawLegendItem(g2, w - 260, 18, Theme.RED_ALERT, "<=2d Crit");
            drawLegendItem(g2, w - 180, 18, Theme.YELLOW_WARN, "3-5d Warn");
            drawLegendItem(g2, w - 95, 18, Theme.GREEN_SAFE, ">5d Safe");

            int leftX = 135;
            int rightX = w - 24;
            int plotW = Math.max(80, rightX - leftX);
            int topY = 44;
            int bottomY = h - 38;
            int plotH = Math.max(80, bottomY - topY);

            // Shaded Threshold Zones (scale 0 to 15 days)
            int x2 = leftX + (int) ((2.0 / 15.0) * plotW);
            int x5 = leftX + (int) ((5.0 / 15.0) * plotW);

            g2.setColor(new Color(235, 64, 52, Theme.isDarkMode() ? 24 : 20));
            g2.fillRect(leftX, topY, x2 - leftX, plotH);
            g2.setColor(new Color(235, 160, 10, Theme.isDarkMode() ? 24 : 20));
            g2.fillRect(x2, topY, x5 - x2, plotH);
            g2.setColor(new Color(46, 184, 92, Theme.isDarkMode() ? 20 : 16));
            g2.fillRect(x5, topY, rightX - x5, plotH);

            // Axes
            g2.setColor(Theme.cardBorder());
            g2.drawLine(leftX, topY, leftX, bottomY);
            g2.drawLine(leftX, bottomY, rightX, bottomY);

            // X-Axis ticks & label
            g2.setColor(Theme.textMuted());
            g2.setFont(Theme.FONT_SMALL);
            int[] ticks = {0, 2, 5, 10, 15};
            for (int t : ticks) {
                int tx = leftX + (int) ((t / 15.0) * plotW);
                g2.setColor(Theme.cardBorder());
                g2.drawLine(tx, topY, tx, bottomY + 3);
                g2.setColor(Theme.textMuted());
                g2.drawString(t + "d", tx - 6, bottomY + 15);
            }
            g2.drawString("Days Remaining (Scale: 0-15d)", leftX + plotW / 2 - 75, h - 10);

            // Bars (Top 5 lowest days left from PriorityQueue)
            hitBoxes.clear();
            hitProducts.clear();
            PriorityQueue<ReorderSuggestion> pq = mediator.getInventoryManager().generateUrgencyQueue();
            List<Product> items = new ArrayList<Product>();
            while (!pq.isEmpty() && items.size() < 5) {
                items.add(pq.poll().getProduct());
            }

            int barH = 22;
            int stepY = Math.max(28, plotH / Math.max(1, items.size()));
            for (int i = 0; i < items.size(); i++) {
                Product p = items.get(i);
                int days = mediator.getInventoryManager().getDemandPredictor().estimateDaysUntilStockout(p);
                int cappedDays = Math.min(15, days);
                int y = topY + 8 + i * stepY;

                g2.setColor(Theme.text());
                g2.setFont(Theme.FONT_SMALL);
                String name = p.getName();
                if (name.length() > 16) name = name.substring(0, 14) + "..";
                g2.drawString(name, 16, y + 15);

                int barW = Math.max(10, (int) ((cappedDays / 15.0) * plotW));
                Color barCol = days <= 2 ? Theme.RED_ALERT : (days <= 5 ? Theme.YELLOW_WARN : Theme.GREEN_SAFE);
                if (i == hoveredIndex) {
                    barCol = barCol.brighter();
                }

                g2.setColor(barCol);
                g2.fillRoundRect(leftX + 1, y, barW, barH, 6, 6);

                Rectangle hit = new Rectangle(14, y - 2, w - 28, barH + 4);
                hitBoxes.add(hit);
                hitProducts.add(p);

                g2.setColor(Theme.text());
                String dTxt = days >= 999 ? "Safe" : (days + "d");
                g2.drawString(dTxt, Math.min(rightX - 28, leftX + barW + 6), y + 15);
            }

            if (hoveredIndex >= 0 && hoveredIndex < hitProducts.size() && mousePt != null) {
                Product hp = hitProducts.get(hoveredIndex);
                int days = mediator.getInventoryManager().getDemandPredictor().estimateDaysUntilStockout(hp);
                drawChartTooltip(g2, w, h, mousePt,
                        hp.getName() + " [" + hp.getId() + "]",
                        "Stock: " + hp.getStock() + " | ADS: " + String.format("%.1f/d", hp.averageDailySales())
                                + " | Left: " + (days >= 999 ? "No sales" : days + " days"));
            }

            g2.dispose();
        }
    }

    // =========================================================================
    // CHART 2: ZONE COMPARISON GROUPED BAR CHART + LEGEND + HOVER TOOLTIP
    // =========================================================================
    private class ZoneComparisonChartPanel extends JPanel {
        private final List<Rectangle> hitBoxes = new ArrayList<Rectangle>();
        private final List<String> hitInfos = new ArrayList<String>();
        private final List<String> hitTitles = new ArrayList<String>();
        private int hoveredIdx = -1;
        private Point mousePt = null;

        ZoneComparisonChartPanel() {
            setOpaque(false);
            setPreferredSize(new Dimension(480, 270));
            addMouseMotionListener(new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    mousePt = e.getPoint();
                    hoveredIdx = -1;
                    for (int i = 0; i < hitBoxes.size(); i++) {
                        if (hitBoxes.get(i).contains(mousePt)) {
                            hoveredIdx = i;
                            break;
                        }
                    }
                    repaint();
                }
            });
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseExited(MouseEvent e) {
                    hoveredIdx = -1;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            g2.setColor(Theme.shadowColor());
            g2.fillRoundRect(2, 3, w - 4, h - 4, Theme.RADIUS_CARD, Theme.RADIUS_CARD);
            g2.setColor(Theme.cardBg());
            g2.fillRoundRect(0, 0, w - 3, h - 4, Theme.RADIUS_CARD, Theme.RADIUS_CARD);
            g2.setColor(Theme.cardBorder());
            g2.drawRoundRect(0, 0, w - 3, h - 4, Theme.RADIUS_CARD, Theme.RADIUS_CARD);

            g2.setColor(Theme.titleAccent());
            g2.setFont(Theme.FONT_HEADER);
            g2.drawString("ZONE COMPARISON (STOCK VS 14-DAY SALES)", 16, 26);

            g2.setFont(Theme.FONT_SMALL);
            drawLegendItem(g2, w - 185, 18, Theme.TEAL, "Stock");
            drawLegendItem(g2, w - 105, 18, Theme.GOLD, "14d Sales");

            Map<String, ShopZone> zones = mediator.getInventoryManager().getZones();
            String[] codes = {"FOOD", "ELEC", "FASH", "GROC"};
            String[] labels = {"Food", "Elec", "Fashion", "Grocery"};
            int[] stocks = new int[4];
            int[] sales = new int[4];
            int maxVal = 10;

            for (int i = 0; i < 4; i++) {
                ShopZone z = zones.get(codes[i]);
                if (z != null) {
                    stocks[i] = z.getTotalStockCount();
                    for (Product p : z.getAllProducts()) {
                        sales[i] += p.getTotalUnitsSold();
                    }
                    maxVal = Math.max(maxVal, Math.max(stocks[i], sales[i]));
                }
            }

            int leftX = 52;
            int rightX = w - 20;
            int topY = 48;
            int bottomY = h - 44;
            int plotW = Math.max(80, rightX - leftX);
            int plotH = Math.max(80, bottomY - topY);

            // Grid + Y-axis labels
            for (int i = 0; i <= 4; i++) {
                int y = topY + (int) (plotH * (i / 4.0));
                g2.setColor(Theme.cardBorder());
                g2.drawLine(leftX, y, rightX, y);
                int val = (int) (maxVal * (1.0 - (i / 4.0)));
                g2.setColor(Theme.textMuted());
                g2.setFont(Theme.FONT_SMALL);
                g2.drawString(String.valueOf(val), 12, y + 4);
            }
            g2.drawString("Mall Zones (Hover for Zone Health)", leftX + plotW / 2 - 85, h - 10);

            hitBoxes.clear();
            hitTitles.clear();
            hitInfos.clear();

            int groupW = plotW / 4;
            int barW = Math.max(14, Math.min(28, groupW / 3 - 4));

            for (int i = 0; i < 4; i++) {
                int centerX = leftX + i * groupW + groupW / 2;
                int stockH = (int) (((double) stocks[i] / maxVal) * plotH);
                int salesH = (int) (((double) sales[i] / maxVal) * plotH);

                g2.setColor(i == hoveredIdx ? Theme.TEAL.brighter() : Theme.TEAL);
                g2.fillRoundRect(centerX - barW - 2, bottomY - stockH, barW, Math.max(3, stockH), 5, 5);

                g2.setColor(i == hoveredIdx ? Theme.GOLD.brighter() : Theme.GOLD);
                g2.fillRoundRect(centerX + 2, bottomY - salesH, barW, Math.max(3, salesH), 5, 5);

                // Zone Label + Health Dot
                ShopZone z = zones.get(codes[i]);
                UrgencyLevel health = mediator.getInventoryManager().getZoneStockHealth(z);
                Color dotCol = health == UrgencyLevel.CRITICAL ? Theme.RED_ALERT
                        : (health == UrgencyLevel.WARNING ? Theme.YELLOW_WARN : Theme.GREEN_SAFE);
                g2.setColor(dotCol);
                g2.fillOval(centerX - 24, bottomY + 9, 8, 8);
                g2.setColor(Theme.text());
                g2.setFont(Theme.FONT_SMALL);
                g2.drawString(labels[i], centerX - 13, bottomY + 17);

                hitBoxes.add(new Rectangle(leftX + i * groupW, topY, groupW, plotH + 22));
                hitTitles.add(z != null ? z.getName() : labels[i]);
                hitInfos.add("Stock: " + stocks[i] + " | 14d Sales: " + sales[i] + " | Status: " + health.getLabel());
            }

            if (hoveredIdx >= 0 && hoveredIdx < hitInfos.size() && mousePt != null) {
                drawChartTooltip(g2, w, h, mousePt, hitTitles.get(hoveredIdx), hitInfos.get(hoveredIdx));
            }

            g2.dispose();
        }
    }

    // =========================================================================
    // CHART 3: SALES TREND PER PRODUCT + LEGEND + HOVER TOOLTIP
    // =========================================================================
    private class ProductSalesTrendChartPanel extends JPanel {
        private final List<Point> dotCenters = new ArrayList<Point>();
        private final List<Integer> dotValues = new ArrayList<Integer>();
        private int hoveredDot = -1;
        private Point mousePt = null;

        ProductSalesTrendChartPanel() {
            setOpaque(false);
            setPreferredSize(new Dimension(900, 230));
            addMouseMotionListener(new MouseAdapter() {
                @Override
                public void mouseMoved(MouseEvent e) {
                    mousePt = e.getPoint();
                    hoveredDot = -1;
                    for (int i = 0; i < dotCenters.size(); i++) {
                        if (dotCenters.get(i).distance(mousePt) <= 12.0) {
                            hoveredDot = i;
                            break;
                        }
                    }
                    repaint();
                }
            });
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseExited(MouseEvent e) {
                    hoveredDot = -1;
                    repaint();
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();

            Product p = null;
            String pid = getSelectedProductId();
            if (pid != null) {
                try {
                    p = mediator.getInventoryManager().getProductById(pid);
                } catch (Exception ignored) {
                }
            }
            if (p == null) {
                g2.setColor(Theme.textMuted());
                g2.drawString("No products available for trend visualization.", 20, 40);
                g2.dispose();
                return;
            }

            List<Integer> hist = p.getSalesHistory();
            if (hist.isEmpty()) {
                g2.setColor(Theme.textMuted());
                g2.drawString("No historical daily sales recorded for " + p.getName(), 20, 40);
                g2.dispose();
                return;
            }

            // Legend top-left
            g2.setFont(Theme.FONT_SMALL);
            drawLegendItem(g2, 14, 14, Theme.TEAL, "Daily Units Sold (" + p.getName() + ")");
            drawLegendItem(g2, 260, 14, Theme.GOLD, String.format("WMA Avg: %.1f u/day", p.averageDailySales()));

            int leftX = 52;
            int rightX = w - 24;
            int topY = 30;
            int bottomY = h - 34;
            int plotW = Math.max(100, rightX - leftX);
            int plotH = Math.max(80, bottomY - topY);

            int maxSale = 4;
            for (int v : hist) {
                if (v > maxSale) maxSale = v;
            }
            maxSale = Math.max(maxSale, (int) Math.ceil(p.averageDailySales()));

            // Horizontal Grid + Y Axis
            g2.setStroke(new BasicStroke(1f));
            for (int i = 0; i <= 4; i++) {
                int y = topY + (int) (plotH * (i / 4.0));
                g2.setColor(Theme.cardBorder());
                g2.drawLine(leftX, y, rightX, y);
                int val = (int) Math.round(maxSale * (1.0 - (i / 4.0)));
                g2.setColor(Theme.textMuted());
                g2.drawString(String.valueOf(val), 16, y + 4);
            }
            g2.drawString("Units", 8, topY - 4);
            g2.drawString("Rolling 14-Day History (Oldest D1 -> Recent D" + hist.size() + ")", leftX + plotW / 2 - 110, h - 8);

            // WMA dashed line
            double wma = p.averageDailySales();
            int wmaY = topY + plotH - (int) ((wma / maxSale) * plotH);
            g2.setColor(Theme.GOLD);
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL, 0, new float[]{6f, 4f}, 0));
            g2.drawLine(leftX, wmaY, rightX, wmaY);

            // Line curve
            int n = hist.size();
            int[] xp = new int[n];
            int[] yp = new int[n];
            dotCenters.clear();
            dotValues.clear();
            for (int i = 0; i < n; i++) {
                xp[i] = n == 1 ? leftX + plotW / 2 : leftX + (int) ((i / (double) (n - 1)) * plotW);
                yp[i] = topY + plotH - (int) (((double) hist.get(i) / maxSale) * plotH);
                dotCenters.add(new Point(xp[i], yp[i]));
                dotValues.add(hist.get(i));
            }

            if (n > 1) {
                int[] polyX = new int[n + 2];
                int[] polyY = new int[n + 2];
                System.arraycopy(xp, 0, polyX, 0, n);
                System.arraycopy(yp, 0, polyY, 0, n);
                polyX[n] = xp[n - 1];
                polyY[n] = bottomY;
                polyX[n + 1] = xp[0];
                polyY[n + 1] = bottomY;
                g2.setColor(new Color(0, 195, 225, 36));
                g2.fillPolygon(polyX, polyY, n + 2);

                g2.setColor(Theme.TEAL);
                g2.setStroke(new BasicStroke(2.6f));
                for (int i = 0; i < n - 1; i++) {
                    g2.drawLine(xp[i], yp[i], xp[i + 1], yp[i + 1]);
                }
            }

            for (int i = 0; i < n; i++) {
                int r = (i == hoveredDot) ? 6 : 4;
                g2.setColor(i == hoveredDot ? Theme.GOLD : Theme.TEAL);
                g2.fillOval(xp[i] - r, yp[i] - r, r * 2, r * 2);
                g2.setColor(Color.WHITE);
                g2.setStroke(new BasicStroke(1.2f));
                g2.drawOval(xp[i] - r, yp[i] - r, r * 2, r * 2);

                g2.setColor(Theme.textMuted());
                g2.setFont(Theme.FONT_SMALL);
                g2.drawString("D" + (i + 1), xp[i] - 7, bottomY + 14);
            }

            if (hoveredDot >= 0 && hoveredDot < dotValues.size() && mousePt != null) {
                drawChartTooltip(g2, w, h, mousePt,
                        p.getName() + " - Day " + (hoveredDot + 1),
                        "Units Sold: " + dotValues.get(hoveredDot) + " | Weight: " + (hoveredDot + 1) + "x");
            }

            g2.dispose();
        }
    }

    private static void drawLegendItem(Graphics2D g2, int x, int y, Color col, String text) {
        g2.setColor(col);
        g2.fillRoundRect(x, y - 8, 10, 10, 3, 3);
        g2.setColor(Theme.textMuted());
        g2.drawString(text, x + 14, y + 1);
    }

    private static void drawChartTooltip(Graphics2D g2, int w, int h, Point pt, String line1, String line2) {
        g2.setFont(Theme.FONT_SMALL);
        FontMetrics fm = g2.getFontMetrics();
        int boxW = Math.max(fm.stringWidth(line1), fm.stringWidth(line2)) + 20;
        int boxH = 44;
        int bx = Math.max(8, Math.min(pt.x + 12, w - boxW - 8));
        int by = Math.max(8, Math.min(pt.y - boxH - 8, h - boxH - 8));

        g2.setColor(new Color(15, 23, 42, 238));
        g2.fillRoundRect(bx, by, boxW, boxH, 10, 10);
        g2.setColor(Theme.GOLD);
        g2.setStroke(new BasicStroke(1.3f));
        g2.drawRoundRect(bx, by, boxW, boxH, 10, 10);

        g2.setColor(Theme.GOLD);
        g2.drawString(line1, bx + 10, by + 17);
        g2.setColor(Color.WHITE);
        g2.drawString(line2, bx + 10, by + 34);
    }
}
