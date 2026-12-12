package com.mall.ui.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.border.EmptyBorder;

/**
 * Screen: Interactive Race Condition Lab demonstrating why InventoryManager
 * uses synchronized methods to protect shared shelf stock counters.
 */
public class RaceConditionLabPanel extends JPanel {

    private final GuiMediator mediator;
    private final JLabel lblExpected;
    private final JLabel lblActual;
    private final JLabel lblLostUpdates;
    private final JTextArea logArea;
    private final JButton btnUnsafe;
    private final JButton btnSafe;

    private volatile boolean experimentRunning = false;

    public RaceConditionLabPanel(final GuiMediator mediator) {
        this.mediator = mediator;

        setLayout(new BorderLayout(0, Theme.SPACE_MD));
        setOpaque(false);
        setBorder(new EmptyBorder(Theme.SPACE_MD, Theme.SPACE_LG, Theme.SPACE_MD, Theme.SPACE_LG));

        // Top Card
        JPanel topCard = Theme.createCard();
        topCard.setLayout(new BorderLayout(10, 8));

        JPanel titleBox = new JPanel(new BorderLayout(0, 2));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("RACE CONDITION LAB (CONCURRENCY & SYNCHRONIZATION)");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.titleAccent());
        JLabel sub = new JLabel("Spawns 4 concurrent worker threads performing 25,000 decrements each from initial stock 100,000.");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.textMuted());
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(sub, BorderLayout.SOUTH);
        topCard.add(titleBox, BorderLayout.NORTH);

        JPanel btnRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        btnRow.setOpaque(false);

        btnUnsafe = Theme.createButton("Run Unsynchronized (Race Condition)", Theme.RED_ALERT);
        btnUnsafe.setToolTipText("Simulate concurrent stock deductions without synchronization lock");
        btnUnsafe.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                runExperiment(false);
            }
        });

        btnSafe = Theme.createButton("Run Synchronized (Thread-Safe)", Theme.GREEN_SAFE);
        btnSafe.setToolTipText("Simulate concurrent stock deductions with synchronized lock");
        btnSafe.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                runExperiment(true);
            }
        });

        btnRow.add(btnUnsafe);
        btnRow.add(btnSafe);
        topCard.add(btnRow, BorderLayout.SOUTH);
        add(topCard, BorderLayout.NORTH);

        // Center Metrics + Output Log
        JPanel center = new JPanel(new BorderLayout(0, Theme.SPACE_MD));
        center.setOpaque(false);

        JPanel stats = new JPanel(new GridLayout(1, 3, Theme.SPACE_MD, 0));
        stats.setOpaque(false);
        lblExpected = new JLabel("0", SwingConstants.CENTER);
        lblActual = new JLabel("0", SwingConstants.CENTER);
        lblLostUpdates = new JLabel("0", SwingConstants.CENTER);
        stats.add(makeCard("EXPECTED FINAL STOCK", lblExpected, Theme.TEAL));
        stats.add(makeCard("ACTUAL FINAL STOCK", lblActual, Theme.GOLD));
        stats.add(makeCard("CORRUPTED / LOST UPDATES", lblLostUpdates, Theme.RED_ALERT));
        center.add(stats, BorderLayout.NORTH);

        JPanel logCard = Theme.createCard();
        logCard.setLayout(new BorderLayout(0, 8));
        JLabel logHdr = new JLabel("CONCURRENCY TRACE LOG");
        logHdr.setFont(Theme.FONT_HEADER);
        logHdr.setForeground(Theme.accentText());
        logCard.add(logHdr, BorderLayout.NORTH);

        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(Theme.FONT_MONO);
        logArea.setBackground(Theme.inputBg());
        logArea.setForeground(Theme.text());
        logArea.setBorder(new EmptyBorder(10, 10, 10, 10));
        logArea.setText("Click either button above to run 4 parallel threads.\n"
                + "- Unsynchronized: read-modify-write collides across threads -> lost updates!\n"
                + "- Synchronized: mutual exclusion lock guarantees 0 lost updates (matching InventoryManager).");

        final JScrollPane scroll = new JScrollPane(logArea);
        Theme.styleScrollPane(scroll);
        logCard.add(scroll, BorderLayout.CENTER);
        center.add(logCard, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        Theme.addThemeChangeListener(new Runnable() {
            @Override
            public void run() {
                logArea.setBackground(Theme.inputBg());
                logArea.setForeground(Theme.text());
                logArea.setFont(Theme.FONT_MONO);
                Theme.styleScrollPane(scroll);
                repaint();
            }
        });
    }

    private JPanel makeCard(String title, JLabel val, Color col) {
        JPanel card = Theme.createCard();
        card.setLayout(new BorderLayout(0, 4));
        JLabel t = new JLabel(title);
        t.setFont(Theme.FONT_SMALL);
        t.setForeground(Theme.textMuted());
        val.setFont(new Font("Segoe UI", Font.BOLD, 28));
        val.setForeground(col);
        card.add(t, BorderLayout.NORTH);
        card.add(val, BorderLayout.CENTER);
        return card;
    }

    private void runExperiment(final boolean useSync) {
        if (experimentRunning) return;
        experimentRunning = true;
        btnUnsafe.setEnabled(false);
        btnSafe.setEnabled(false);

        final String modeName = useSync ? "SYNCHRONIZED (Monitor Lock)" : "UNSYNCHRONIZED (No Lock)";
        appendLog("\n=== Starting " + modeName + " Experiment ===");

        new Thread(new Runnable() {
            @Override
            public void run() {
                final int initialStock = 100000;
                final int threadsCount = 4;
                final int opsPerThread = 25000;
                final int[] sharedCounter = {initialStock};
                final Object lock = new Object();

                long startMs = System.currentTimeMillis();
                Thread[] workers = new Thread[threadsCount];

                for (int i = 0; i < threadsCount; i++) {
                    final int workerId = i + 1;
                    workers[i] = new Thread(new Runnable() {
                        @Override
                        public void run() {
                            for (int k = 0; k < opsPerThread; k++) {
                                if (useSync) {
                                    synchronized (lock) {
                                        sharedCounter[0] = sharedCounter[0] - 1;
                                    }
                                } else {
                                    int current = sharedCounter[0];
                                    if ((k & 63) == 0) {
                                        Thread.yield();
                                    }
                                    sharedCounter[0] = current - 1;
                                }
                            }
                            SwingUtilities.invokeLater(new Runnable() {
                                @Override
                                public void run() {
                                    appendLog("Worker-" + workerId + " finished " + opsPerThread + " deductions.");
                                }
                            });
                        }
                    }, "RaceLabWorker-" + workerId);
                    workers[i].start();
                }

                for (Thread w : workers) {
                    try {
                        w.join();
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                    }
                }

                final long elapsed = System.currentTimeMillis() - startMs;
                final int actual = sharedCounter[0];
                final int expected = 0;
                final int lost = Math.abs(actual - expected);

                SwingUtilities.invokeLater(new Runnable() {
                    @Override
                    public void run() {
                        lblExpected.setText(String.valueOf(expected));
                        lblActual.setText(String.valueOf(actual));
                        lblLostUpdates.setText(String.valueOf(lost));
                        lblLostUpdates.setForeground(lost == 0 ? Theme.GREEN_SAFE : Theme.RED_ALERT);

                        appendLog("Result [" + modeName + "] in " + elapsed + "ms -> Expected: "
                                + expected + ", Actual: " + actual + ", Lost Updates: " + lost);

                        if (lost == 0) {
                            mediator.showToast(ToastManager.ToastType.SUCCESS, "Thread-Safe Verified",
                                    "0 lost updates with synchronized lock (" + elapsed + "ms).");
                        } else {
                            mediator.showToast(ToastManager.ToastType.WARNING, "Race Condition Observed",
                                    lost + " stock updates lost without synchronization!");
                        }

                        btnUnsafe.setEnabled(true);
                        btnSafe.setEnabled(true);
                        experimentRunning = false;
                    }
                });
            }
        }, "RaceLabCoordinator").start();
    }

    private void appendLog(String msg) {
        logArea.append(msg + "\n");
        logArea.setCaretPosition(logArea.getDocument().getLength());
    }
}
