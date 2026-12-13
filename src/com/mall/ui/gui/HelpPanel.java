package com.mall.ui.gui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.border.EmptyBorder;

/**
 * Screen: Plain-language "How It Works" Help & Formula Reference Guide.
 */
public class HelpPanel extends JPanel {

    private final JScrollPane scrollPane;

    public HelpPanel() {
        setLayout(new BorderLayout(0, Theme.SPACE_MD));
        setOpaque(false);
        setBorder(new EmptyBorder(Theme.SPACE_MD, Theme.SPACE_LG, Theme.SPACE_MD, Theme.SPACE_LG));

        JPanel content = new JPanel(new GridBagLayout());
        content.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.weightx = 1.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.insets = new Insets(0, 0, Theme.SPACE_MD, 0);

        String[][] cards = {
            {
                "1. Maintain Stock & Daily Sales Records (Bounded 14-Day History)",
                "Every sale subtracts from shelf stock and adds to today's counter (todaysSales). "
                        + "When you click 'Next Day', closeDay() appends todaysSales to the 14-day sales history, "
                        + "resets today's counter to 0, and removes the oldest entry if size exceeds 14.\n"
                        + "Undo Last Sale uses a LIFO ArrayDeque (max 20 entries) to atomically restore both stock and todaysSales.",
                "Formula / Rule: Stock -= qty;  todaysSales += qty;  closeDay() keeps max 14 entries"
            },
            {
                "2. Calculate Average Daily Sales",
                "Average Daily Sales is the average units sold per day across recorded days "
                        + "(up to 14 days), multiplied by the Demand Multiplier (for weekend or festival rush).\n"
                        + "If no sales history is recorded yet, Average Daily Sales safely returns 0.",
                "Formula: Average Daily Sales = (Total Sales / Recorded Days) * Demand Multiplier"
            },
            {
                "3. Estimate Days Until Stock Runs Out",
                "Divides current stock by the predicted Average Daily Sales rate (rounded down to full days). "
                        + "Zero stock always reports 0 days; zero sales reports 999 ('No Sales') instead of dividing by zero.",
                "Formula: Stockout Days = floor( Current Stock / Average Daily Sales )   [0 if stock <= 0; 999 if avg == 0]"
            },
            {
                "4. Generate Restock Suggestions (Reorder Level & Safety Stock)",
                "Reorder Level combines expected sales during supplier delivery time plus a safety stock buffer:\n"
                        + "  - Perishable goods: 2-day delivery time and 1.5-day safety buffer.\n"
                        + "  - Non-perishable goods: 5-day delivery time and 3-day safety buffer.\n"
                        + "Suggested Restock fills the gap between Reorder Level and current stock.",
                "Formula: Reorder Level = (Avg Daily Sales * Delivery Time) + Safety Stock | Restock = max(0, ceil(Reorder Level - Stock))"
            },
            {
                "5. Rank Products by Urgency (Min-Heap PriorityQueue)",
                "All products are placed into a Java PriorityQueue (Min-Heap) sorted by urgency tier and fewest days remaining:\n"
                        + "  - CRITICAL: <= 2 days remaining (red alert on Business & Outlet Network)\n"
                        + "  - WARNING: 3 to 5 days remaining (amber buffer)\n"
                        + "  - SAFE: > 5 days remaining (green healthy stock)",
                "Data Structure: PriorityQueue<ReorderSuggestion> (O(log N) poll in urgency order)"
            },
            {
                "6. Multithreading, MySQL Persistence & Shortcuts",
                "  - Simulation uses Runnable + synchronized stock updates + wait()/notifyAll() pause/resume.\n"
                        + "  - Import/Export uses FileReader/FileWriter + BufferedReader/BufferedWriter CSV plus optional MySQL JDBC sync.\n"
                        + "  - Shortcuts: Ctrl+S (Sale), Ctrl+R (Restock), F5 (Refresh), Ctrl+D (Dashboard), Ctrl+M (Businesses & Transfers).",
                "Tip: Click the Bell icon in the header anytime to view active critical alerts."
            }
        };

        for (int i = 0; i < cards.length; i++) {
            gbc.gridy = i;
            content.add(makeHelpCard(cards[i][0], cards[i][1], cards[i][2]), gbc);
        }

        scrollPane = new JScrollPane(content);
        scrollPane.getViewport().setBackground(Theme.bg());
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getVerticalScrollBar().setUnitIncrement(16);
        add(scrollPane, BorderLayout.CENTER);
    }

    public void refreshData() {
        scrollPane.getViewport().setBackground(Theme.bg());
        repaint();
    }

    private JPanel makeHelpCard(String title, String bodyText, String formulaText) {
        JPanel card = Theme.createCard();
        card.setLayout(new BorderLayout(0, 8));

        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(Theme.FONT_HEADER);
        titleLbl.setForeground(Theme.titleAccent());
        card.add(titleLbl, BorderLayout.NORTH);

        JTextArea area = new JTextArea(bodyText);
        area.setEditable(false);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setFont(Theme.FONT_BODY);
        area.setForeground(Theme.text());
        card.add(area, BorderLayout.CENTER);

        JLabel formulaLbl = new JLabel(formulaText);
        formulaLbl.setFont(Theme.FONT_MONO);
        formulaLbl.setForeground(Theme.accentText());
        formulaLbl.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Theme.cardBorder(), 1, true),
                new EmptyBorder(6, 10, 6, 10)));
        card.add(formulaLbl, BorderLayout.SOUTH);

        return card;
    }
}
