package com.mall.ui.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

/**
 * Screen: Live JVM Thread Monitor displaying Thread.getState(), priorities,
 * EDT safety status, and background Simulation thread lifecycle.
 */
public class ThreadMonitorPanel extends JPanel {

    private final GuiMediator mediator;
    private final DefaultTableModel model;
    private final JTable table;
    private final JScrollPane scrollPane;
    private final JLabel lblActiveCount;
    private final JLabel lblSimState;
    private final JLabel lblEdtState;
    private final Timer pollTimer;

    public ThreadMonitorPanel(final GuiMediator mediator) {
        this.mediator = mediator;

        setLayout(new BorderLayout(0, Theme.SPACE_MD));
        setOpaque(false);
        setBorder(new EmptyBorder(Theme.SPACE_MD, Theme.SPACE_LG, Theme.SPACE_MD, Theme.SPACE_LG));

        // Top Summary + Controls
        JPanel topCard = Theme.createCard();
        topCard.setLayout(new BorderLayout(10, 0));

        JPanel titleBox = new JPanel(new BorderLayout(0, 2));
        titleBox.setOpaque(false);
        JLabel title = new JLabel("LIVE THREAD MONITOR (JVM Thread.getState())");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.titleAccent());
        JLabel sub = new JLabel("Polled on EDT every 500ms via javax.swing.Timer — worker threads never mutate Swing directly");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.textMuted());
        titleBox.add(title, BorderLayout.NORTH);
        titleBox.add(sub, BorderLayout.SOUTH);
        topCard.add(titleBox, BorderLayout.WEST);

        JButton refreshBtn = Theme.createButton("Refresh Now", Theme.TEAL);
        refreshBtn.addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                refreshThreads();
            }
        });
        JPanel rightWrap = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        rightWrap.setOpaque(false);
        rightWrap.add(refreshBtn);
        topCard.add(rightWrap, BorderLayout.EAST);
        add(topCard, BorderLayout.NORTH);

        // Center: KPI row + Threads table
        JPanel center = new JPanel(new BorderLayout(0, Theme.SPACE_MD));
        center.setOpaque(false);

        JPanel stats = new JPanel(new GridLayout(1, 3, Theme.SPACE_MD, 0));
        stats.setOpaque(false);
        lblActiveCount = new JLabel("0", SwingConstants.CENTER);
        lblSimState = new JLabel("IDLE", SwingConstants.CENTER);
        lblEdtState = new JLabel("RUNNABLE", SwingConstants.CENTER);
        stats.add(makeCard("LIVE JVM THREADS", lblActiveCount, Theme.GOLD));
        stats.add(makeCard("SIMULATION WORKER", lblSimState, Theme.TEAL));
        stats.add(makeCard("SWING EDT STATE", lblEdtState, Theme.GREEN_SAFE));
        center.add(stats, BorderLayout.NORTH);

        model = new DefaultTableModel(new String[]{"Thread ID", "Thread Name", "State (Thread.State)", "Priority", "Daemon", "Alive"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        table = new JTable(model);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(80);
        table.getColumnModel().getColumn(1).setPreferredWidth(260);
        table.getColumnModel().getColumn(2).setPreferredWidth(160);
        table.getColumnModel().getColumn(3).setPreferredWidth(80);
        table.getColumnModel().getColumn(4).setPreferredWidth(80);
        table.getColumnModel().getColumn(5).setPreferredWidth(80);
        table.getColumnModel().getColumn(2).setCellRenderer(new StateRenderer());

        scrollPane = new JScrollPane(table);
        Theme.styleScrollPane(scrollPane);
        center.add(scrollPane, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);

        pollTimer = new Timer(500, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                if (isShowing()) {
                    refreshThreads();
                }
            }
        });
        pollTimer.start();

        Theme.addThemeChangeListener(new Runnable() {
            @Override
            public void run() {
                Theme.styleTable(table);
                Theme.styleScrollPane(scrollPane);
                repaint();
            }
        });

        refreshThreads();
    }

    private JPanel makeCard(String title, JLabel val, Color col) {
        JPanel card = Theme.createCard();
        card.setLayout(new BorderLayout(0, 4));
        JLabel t = new JLabel(title);
        t.setFont(Theme.FONT_SMALL);
        t.setForeground(Theme.textMuted());
        val.setFont(new Font("Segoe UI", Font.BOLD, 24));
        val.setForeground(col);
        card.add(t, BorderLayout.NORTH);
        card.add(val, BorderLayout.CENTER);
        return card;
    }

    private void refreshThreads() {
        List<Thread> list = new ArrayList<Thread>(Thread.getAllStackTraces().keySet());
        Collections.sort(list, new Comparator<Thread>() {
            @Override
            public int compare(Thread a, Thread b) {
                return a.getName().compareToIgnoreCase(b.getName());
            }
        });

        model.setRowCount(0);
        String edtState = "UNKNOWN";
        for (Thread t : list) {
            Thread.State st = t.getState();
            if (t.getName().contains("AWT-EventQueue")) {
                edtState = st.name();
            }
            model.addRow(new Object[]{
                t.getId(),
                t.getName(),
                st,
                t.getPriority(),
                t.isDaemon() ? "Yes" : "No",
                t.isAlive() ? "Yes" : "No"
            });
        }

        lblActiveCount.setText(String.valueOf(list.size()));
        lblEdtState.setText(edtState);

        Thread simThread = mediator.getSimulationThread();
        if (simThread != null && simThread.isAlive()) {
            lblSimState.setText(simThread.getState().name());
            lblSimState.setForeground(Theme.GREEN_SAFE);
        } else {
            lblSimState.setText("STOPPED / IDLE");
            lblSimState.setForeground(Theme.textMuted());
        }
    }

    private static class StateRenderer extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value,
                boolean isSelected, boolean hasFocus, int row, int column) {
            super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            Thread.State st = (value instanceof Thread.State) ? (Thread.State) value : Thread.State.RUNNABLE;
            Color col;
            if (st == Thread.State.RUNNABLE) col = Theme.GREEN_SAFE;
            else if (st == Thread.State.TIMED_WAITING || st == Thread.State.WAITING) col = Theme.TEAL;
            else if (st == Thread.State.BLOCKED) col = Theme.RED_ALERT;
            else col = Theme.YELLOW_WARN;
            setForeground(col);
            setFont(Theme.FONT_BODY_BOLD);
            setBackground(isSelected ? Theme.rowSelectionBg() : Theme.cardBg());
            return this;
        }
    }
}
