package com.mall.ui.gui;

import com.mall.model.Product;
import com.mall.service.SimulationService;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import javax.swing.border.EmptyBorder;

/**
 * Live Multi-Threaded Customer Demand Simulation Screen.
 *
 * Uses basic Swing components (JButton, JLabel, JProgressBar) and
 * SimulationService (Runnable + synchronized wait() / notifyAll()).
 */
public class SimulationPanel extends JPanel {

    private final MainFrame mainFrame;
    private final JButton toggleSimBtn;
    private final JButton pauseResumeBtn;
    private final JLabel statusPill;
    private final JLabel lblTicks;
    private final JLabel lblPurchases;
    private final JLabel lblStockouts;
    private final JLabel lblLastEvent;

    private final StockProgressRow barMilk;
    private final StockProgressRow barEarbuds;
    private final StockProgressRow barShirt;
    private final StockProgressRow barBread;

    public SimulationPanel(final MainFrame mainFrame) {
        this.mainFrame = mainFrame;

        setLayout(new BorderLayout(0, 16));
        setOpaque(false);
        setBorder(new EmptyBorder(16, 20, 16, 20));

        // 1. Top Control Bar
        JPanel topCard = Theme.createCard();
        topCard.setLayout(new BorderLayout());

        JPanel leftControl = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        leftControl.setOpaque(false);

        toggleSimBtn = Theme.createButton("Start Simulation", Theme.GREEN_SAFE);
        toggleSimBtn.setPreferredSize(new Dimension(175, 38));
        toggleSimBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (mainFrame.isSimulationActive()) {
                    mainFrame.stopSimulation();
                } else {
                    mainFrame.startSimulation();
                }
            }
        });
        leftControl.add(toggleSimBtn);

        pauseResumeBtn = Theme.createButton("Pause (wait)", Theme.YELLOW_WARN);
        pauseResumeBtn.setPreferredSize(new Dimension(140, 38));
        pauseResumeBtn.setEnabled(false);
        pauseResumeBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (!mainFrame.isSimulationActive()) {
                    return;
                }
                if (mainFrame.isSimulationPaused()) {
                    mainFrame.resumeSimulation();
                } else {
                    mainFrame.pauseSimulation();
                }
            }
        });
        leftControl.add(pauseResumeBtn);

        JButton nextDayBtn = Theme.createButton("Next Day", Theme.TEAL);
        nextDayBtn.setPreferredSize(new Dimension(120, 38));
        nextDayBtn.setToolTipText("Close today's sales and roll 14-day history for all products");
        nextDayBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                mainFrame.getInventoryManager().nextDay();
                mainFrame.refreshAllPanels();
                mainFrame.setStatusMessage("Day closed: today's sales archived into 14-day history and reset.");
            }
        });
        leftControl.add(nextDayBtn);

        statusPill = new JLabel("THREAD: STOPPED");
        statusPill.setFont(Theme.FONT_BODY_BOLD);
        statusPill.setForeground(Theme.textMuted());
        leftControl.add(statusPill);

        topCard.add(leftControl, BorderLayout.WEST);

        JLabel infoLbl = new JLabel("Runnable + wait()/notifyAll()");
        infoLbl.setFont(Theme.FONT_SMALL);
        infoLbl.setForeground(Theme.TEAL);
        topCard.add(infoLbl, BorderLayout.EAST);

        add(topCard, BorderLayout.NORTH);

        // 2. Counters + Stock Progress Bars
        JPanel centerContent = new JPanel(new BorderLayout(0, 16));
        centerContent.setOpaque(false);

        JPanel countersRow = new JPanel(new GridLayout(1, 3, 14, 0));
        countersRow.setOpaque(false);

        lblTicks = new JLabel("0", SwingConstants.CENTER);
        lblPurchases = new JLabel("0", SwingConstants.CENTER);
        lblStockouts = new JLabel("0", SwingConstants.CENTER);

        countersRow.add(createCounterCard("SIMULATION TICKS", lblTicks, Theme.TEAL, "1-second traffic intervals"));
        countersRow.add(createCounterCard("PURCHASES COMPLETED", lblPurchases, Theme.GREEN_SAFE, "Successful checkouts"));
        countersRow.add(createCounterCard("OUT OF STOCK HITS", lblStockouts, Theme.RED_ALERT, "Customers blocked by zero stock"));

        centerContent.add(countersRow, BorderLayout.NORTH);

        JPanel bodyCard = Theme.createCard();
        bodyCard.setLayout(new BorderLayout(0, 14));

        lblLastEvent = new JLabel("Simulation ready. Press 'Start Simulation' above.");
        lblLastEvent.setFont(Theme.FONT_HEADER);
        lblLastEvent.setForeground(Theme.titleAccent());
        lblLastEvent.setBorder(new EmptyBorder(4, 6, 8, 6));
        bodyCard.add(lblLastEvent, BorderLayout.NORTH);

        JPanel barsList = new JPanel(new GridLayout(4, 1, 0, 12));
        barsList.setOpaque(false);

        barMilk = new StockProgressRow("FMN-MILK1L", "Farm Fresh A2 Milk 1L (FM-NORTH)", 120);
        barEarbuds = new StockProgressRow("TH-EARBD", "Nordic Studio ANC Headphones (TH-HUB)", 50);
        barShirt = new StockProgressRow("UWM-LINEN", "Washed Linen Overshirt (UW-MAIN)", 60);
        barBread = new StockProgressRow("FMC-BREAD", "Ancient Grain Sourdough (FM-CENT)", 60);

        barsList.add(barMilk);
        barsList.add(barEarbuds);
        barsList.add(barShirt);
        barsList.add(barBread);

        bodyCard.add(barsList, BorderLayout.CENTER);
        centerContent.add(bodyCard, BorderLayout.CENTER);

        add(centerContent, BorderLayout.CENTER);
        refreshData();
    }

    private JPanel createCounterCard(String title, JLabel valLabel, Color col, String desc) {
        JPanel card = Theme.createCard();
        card.setLayout(new BorderLayout(0, 6));

        JLabel titleLbl = new JLabel(title, SwingConstants.CENTER);
        titleLbl.setFont(Theme.FONT_HEADER);
        titleLbl.setForeground(Theme.textMuted());
        card.add(titleLbl, BorderLayout.NORTH);

        valLabel.setFont(new Font("Segoe UI", Font.BOLD, 34));
        valLabel.setForeground(col);
        card.add(valLabel, BorderLayout.CENTER);

        JLabel descLbl = new JLabel(desc, SwingConstants.CENTER);
        descLbl.setFont(Theme.FONT_SMALL);
        descLbl.setForeground(Theme.textMuted());
        card.add(descLbl, BorderLayout.SOUTH);

        return card;
    }

    public void refreshData() {
        boolean running = mainFrame.isSimulationActive();
        boolean paused = mainFrame.isSimulationPaused();
        if (running) {
            toggleSimBtn.setText("Stop Simulation");
            toggleSimBtn.setBackground(Theme.RED_ALERT);
            pauseResumeBtn.setEnabled(true);
            if (paused) {
                pauseResumeBtn.setText("Resume (notify)");
                pauseResumeBtn.setBackground(Theme.TEAL);
                statusPill.setText("THREAD: PAUSED (wait)");
                statusPill.setForeground(Theme.YELLOW_WARN);
            } else {
                pauseResumeBtn.setText("Pause (wait)");
                pauseResumeBtn.setBackground(Theme.YELLOW_WARN);
                statusPill.setText("THREAD: " + mainFrame.getSimulationStatusLabel());
                statusPill.setForeground(Theme.GREEN_SAFE);
            }
        } else {
            toggleSimBtn.setText("Start Simulation");
            toggleSimBtn.setBackground(Theme.GREEN_SAFE);
            pauseResumeBtn.setEnabled(false);
            pauseResumeBtn.setText("Pause (wait)");
            pauseResumeBtn.setBackground(Theme.YELLOW_WARN);
            statusPill.setText("THREAD: STOPPED");
            statusPill.setForeground(Theme.textMuted());
        }

        SimulationService sim = mainFrame.getSimulationService();
        if (sim != null) {
            lblTicks.setText(String.valueOf(sim.getSimulationTicks()));
            lblPurchases.setText(String.valueOf(sim.getSuccessfulPurchases()));
            lblStockouts.setText(String.valueOf(sim.getOutOfStockIncidents()));
            lblLastEvent.setText("LATEST EVENT: " + sim.getLastEvent());
        }

        barMilk.updateStock();
        barEarbuds.updateStock();
        barShirt.updateStock();
        barBread.updateStock();
    }

    /**
     * Standard Swing JProgressBar row replacing custom Graphics2D drawing.
     */
    private class StockProgressRow extends JPanel {
        private final String productId;
        private final JProgressBar progressBar;

        StockProgressRow(String productId, String displayName, int maxCap) {
            this.productId = productId;
            setLayout(new BorderLayout(14, 0));
            setOpaque(false);

            JLabel nameLbl = new JLabel(displayName);
            nameLbl.setFont(Theme.FONT_BODY_BOLD);
            nameLbl.setForeground(Theme.text());
            nameLbl.setPreferredSize(new Dimension(310, 28));
            add(nameLbl, BorderLayout.WEST);

            progressBar = new JProgressBar(0, maxCap);
            progressBar.setStringPainted(true);
            progressBar.setFont(Theme.FONT_BODY_BOLD);
            add(progressBar, BorderLayout.CENTER);

            updateStock();
        }

        void updateStock() {
            try {
                Product p = mainFrame.getInventoryManager().getProductById(productId);
                if (p != null) {
                    int stock = p.getStock();
                    int capped = Math.min(stock, progressBar.getMaximum());
                    progressBar.setValue(capped);
                    progressBar.setString(stock + " " + p.getUnit());

                    int days = mainFrame.getInventoryManager().getDemandPredictor().estimateDaysUntilStockout(p);
                    if (days <= 2) {
                        progressBar.setForeground(Theme.RED_ALERT);
                    } else if (days <= 5) {
                        progressBar.setForeground(Theme.YELLOW_WARN);
                    } else {
                        progressBar.setForeground(Theme.GREEN_SAFE);
                    }
                }
            } catch (Exception ignored) {
            }
        }
    }
}
