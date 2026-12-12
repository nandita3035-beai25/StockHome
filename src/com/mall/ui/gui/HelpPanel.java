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
                "2. Calculate Average Daily Sales (14-Day Linear Weighted Moving Average)",
                "Instead of treating every past day equally, recent days matter more. "
                        + "Day 1 (oldest) gets weight 1, Day 2 gets weight 2, ..., and Day 14 (most recent) gets weight 14.\n"
                        + "For 14 days, the sum of weights is 1 + 2 + ... + 14 = 105. "
                        + "We then multiply by the Event Demand Multiplier (e.g. 1.5x on weekend rush).",
                "Formula: ADS = [ Sum(weight_i * Sales_i) / Sum(weight_i) ] * DemandMultiplier"
            },
            {
                "3. Estimate Days Until Stock Runs Out",
                "Divides current shelf units by the predicted Average Daily Sales rate (rounded down to full days). "
                        + "If a product has 0 sales velocity, it returns 999 ('No Sales' / Dead Stock) instead of dividing by zero.",
                "Formula: Days Left = floor( Current Stock / ADS )   [or 999 if ADS == 0]"
            },
            {
                "4. Generate Reorder Suggestions (ROP & Safety Stock)",
                "A reorder is triggered whenever Current Stock drops to or below the Reorder Point (ROP).\n"
                        + "Perishable goods keep a tighter safety buffer (2-day buffer) and shorter lead time (1-2 days), "
                        + "while durable goods hold a 3-day safety buffer.\n"
                        + "Suggested Order Quantity covers Lead Time + 7 days of forecasted demand minus current stock.",
                "Formula: ROP = ceil(ADS * LeadTime) + SafetyStock   |   Order Qty = ceil((LeadTime + 7) * ADS) - Stock"
            },
            {
                "5. Rank Products by Urgency (Min-Heap PriorityQueue)",
                "All products are placed into a Java PriorityQueue (Min-Heap) sorted by urgency tier and fewest days remaining:\n"
                        + "  - CRITICAL: <= 2 days remaining (red pulsing alert on Mall Map)\n"
                        + "  - WARNING: 3 to 5 days remaining (amber buffer)\n"
                        + "  - SAFE: > 5 days remaining (green healthy stock)",
                "Data Structure: PriorityQueue<ReorderSuggestion> (O(log N) poll in urgency order)"
            },
            {
                "6. Keyboard Shortcuts & Quick Tips",
                "  - Ctrl + S : Open Record Sale form (from any screen)\n"
                        + "  - Ctrl + R : Open Restock form (from any screen)\n"
                        + "  - F5       : Refresh all live panels & charts\n"
                        + "  - Ctrl + D : Jump to Home Dashboard\n"
                        + "  - Ctrl + M : Jump to Interactive 2D Mall Map\n"
                        + "  - Enter / Esc inside forms : Submit valid form / Cancel dialog\n"
                        + "  - Guided Demo button (top bar) : Walks automatically through Sale -> Critical Alert -> Reorder -> Restock",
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

        Theme.addThemeChangeListener(new Runnable() {
            @Override
            public void run() {
                scrollPane.getViewport().setBackground(Theme.bg());
                repaint();
            }
        });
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
