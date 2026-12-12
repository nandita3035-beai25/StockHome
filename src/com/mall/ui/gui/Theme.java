package com.mall.ui.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;

/**
 * Unified UI Theme and Styling Engine for "Mall of Tomorrow" Swing Frontend.
 *
 * Centralizes:
 * - Light & Dark mode palettes with session + Preferences persistence
 * - Standardized spacing, corner radii, typography scale, and readable contrast
 * - Rounded card containers with soft shadows and crisp vector icons
 */
public final class Theme {

    private static final String PREF_NODE = "com.mall.ui.gui.Theme";
    private static final String PREF_DARK_MODE = "darkMode";
    private static final String PREF_LARGE_FONT = "largeFont";

    private static boolean darkMode = loadBoolPref(PREF_DARK_MODE, true);
    private static boolean largeFont = loadBoolPref(PREF_LARGE_FONT, false);
    private static final List<Runnable> themeChangeListeners = new ArrayList<Runnable>();

    // Standardized Spacing Constants
    public static final int SPACE_XS = 6;
    public static final int SPACE_SM = 10;
    public static final int SPACE_MD = 14;
    public static final int SPACE_LG = 20;

    // Standardized Corner Radii
    public static final int RADIUS_CARD = 14;
    public static final int RADIUS_BTN = 10;
    public static final int RADIUS_PILL = 10;
    public static final int RADIUS_INPUT = 8;

    // Fonts
    public static Font FONT_LARGE_TITLE = new Font("Segoe UI", Font.BOLD, 22);
    public static Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 17);
    public static Font FONT_HEADER = new Font("Segoe UI", Font.BOLD, 14);
    public static Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static Font FONT_BODY_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 11);
    public static Font FONT_MONO = new Font("Consolas", Font.PLAIN, 12);

    // Accent Colors (High-contrast tuned)
    public static final Color GOLD = new Color(229, 184, 66);
    public static final Color TEAL = new Color(0, 195, 225);
    public static final Color INDIGO = new Color(92, 124, 250);
    public static final Color GREEN_SAFE = new Color(46, 184, 92);
    public static final Color YELLOW_WARN = new Color(235, 160, 10);
    public static final Color RED_ALERT = new Color(235, 64, 52);

    static {
        rebuildFonts();
    }

    private Theme() {
    }

    private static boolean loadBoolPref(String key, boolean fallback) {
        try {
            Preferences prefs = Preferences.userRoot().node(PREF_NODE);
            return prefs.getBoolean(key, fallback);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static void saveBoolPref(String key, boolean val) {
        try {
            Preferences prefs = Preferences.userRoot().node(PREF_NODE);
            prefs.putBoolean(key, val);
        } catch (Exception ignored) {
        }
    }

    private static void rebuildFonts() {
        int delta = largeFont ? 2 : 0;
        FONT_LARGE_TITLE = new Font("Segoe UI", Font.BOLD, 22 + delta);
        FONT_TITLE = new Font("Segoe UI", Font.BOLD, 17 + delta);
        FONT_HEADER = new Font("Segoe UI", Font.BOLD, 14 + delta);
        FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13 + delta);
        FONT_BODY_BOLD = new Font("Segoe UI", Font.BOLD, 13 + delta);
        FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 11 + delta);
        FONT_MONO = new Font("Consolas", Font.PLAIN, 12 + delta);
    }

    public static boolean isDarkMode() {
        return darkMode;
    }

    public static boolean isLargeFont() {
        return largeFont;
    }

    public static void setDarkMode(boolean isDark) {
        if (darkMode != isDark) {
            darkMode = isDark;
            saveBoolPref(PREF_DARK_MODE, darkMode);
            notifyListeners();
        }
    }

    public static void toggleTheme() {
        setDarkMode(!darkMode);
    }

    public static void toggleFontSize() {
        largeFont = !largeFont;
        saveBoolPref(PREF_LARGE_FONT, largeFont);
        rebuildFonts();
        notifyListeners();
    }

    private static void notifyListeners() {
        for (Runnable listener : new ArrayList<Runnable>(themeChangeListeners)) {
            try {
                listener.run();
            } catch (Exception ignored) {
            }
        }
    }

    public static void addThemeChangeListener(Runnable listener) {
        if (listener != null && !themeChangeListeners.contains(listener)) {
            themeChangeListeners.add(listener);
        }
    }

    // Dynamic Color Getters (Readable contrast in both Light and Dark themes)
    public static Color bg() {
        return darkMode ? new Color(11, 17, 30) : new Color(242, 245, 250);
    }

    public static Color sidebarBg() {
        return darkMode ? new Color(8, 12, 22) : new Color(233, 238, 246);
    }

    public static Color headerBg() {
        return darkMode ? new Color(15, 23, 42) : new Color(255, 255, 255);
    }

    public static Color cardBg() {
        return darkMode ? new Color(21, 31, 49) : new Color(255, 255, 255);
    }

    public static Color cardBgHover() {
        return darkMode ? new Color(30, 44, 68) : new Color(244, 247, 252);
    }

    public static Color cardBorder() {
        return darkMode ? new Color(45, 62, 88) : new Color(214, 222, 234);
    }

    public static Color shadowColor() {
        return darkMode ? new Color(0, 0, 0, 75) : new Color(15, 23, 42, 22);
    }

    public static Color text() {
        return darkMode ? new Color(240, 244, 248) : new Color(24, 33, 48);
    }

    public static Color textMuted() {
        return darkMode ? new Color(148, 163, 184) : new Color(86, 102, 124);
    }

    public static Color accentText() {
        return darkMode ? TEAL : new Color(0, 125, 165);
    }

    public static Color titleAccent() {
        return darkMode ? GOLD : new Color(172, 120, 10);
    }

    public static Color inputBg() {
        return darkMode ? new Color(14, 21, 35) : new Color(250, 252, 255);
    }

    public static Color rowHoverBg() {
        return darkMode ? new Color(32, 47, 74) : new Color(236, 242, 252);
    }

    public static Color rowSelectionBg() {
        return darkMode ? new Color(38, 61, 96) : new Color(216, 230, 250);
    }

    /**
     * Creates a rounded card JPanel with subtle soft drop shadow and anti-aliased edges.
     */
    public static JPanel createCard() {
        JPanel card = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                int w = getWidth();
                int h = getHeight();
                // Soft drop shadow
                g2.setColor(shadowColor());
                g2.fillRoundRect(2, 3, Math.max(0, w - 4), Math.max(0, h - 4), RADIUS_CARD, RADIUS_CARD);
                // Card surface
                g2.setColor(cardBg());
                g2.fillRoundRect(0, 0, Math.max(0, w - 3), Math.max(0, h - 4), RADIUS_CARD, RADIUS_CARD);
                g2.setColor(cardBorder());
                g2.drawRoundRect(0, 0, Math.max(0, w - 3), Math.max(0, h - 4), RADIUS_CARD, RADIUS_CARD);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        card.setOpaque(false);
        card.setBorder(new EmptyBorder(SPACE_MD, SPACE_MD + 2, SPACE_MD + 2, SPACE_MD + 2));
        return card;
    }

    /**
     * Creates a styled modern push button with hover, press, and disabled states.
     */
    public static JButton createButton(String text, final Color baseColor) {
        final JButton btn = new JButton(text);
        btn.setFont(FONT_BODY_BOLD);
        btn.setForeground(Color.WHITE);
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(8, 14, 8, 14));
        btn.putClientProperty("baseColor", baseColor);

        btn.setUI(new javax.swing.plaf.basic.BasicButtonUI() {
            @Override
            public void paint(Graphics g, javax.swing.JComponent c) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Object prop = c.getClientProperty("baseColor");
                Color base = (prop instanceof Color) ? (Color) prop : baseColor;
                Color fill = base;
                if (!btn.isEnabled()) {
                    fill = darkMode ? new Color(48, 58, 76) : new Color(185, 195, 210);
                } else if (btn.getModel().isPressed()) {
                    fill = base.darker();
                } else if (btn.getModel().isRollover()) {
                    fill = base.brighter();
                }
                g2.setColor(fill);
                g2.fillRoundRect(0, 0, c.getWidth(), c.getHeight(), RADIUS_BTN, RADIUS_BTN);
                g2.dispose();
                super.paint(g, c);
            }
        });

        return btn;
    }

    /**
     * Creates a subtle secondary outline button that adapts cleanly to light and dark modes.
     */
    public static JButton createOutlineButton(String text) {
        final JButton btn = new JButton(text);
        btn.setFont(FONT_BODY_BOLD);
        btn.setForeground(text());
        btn.setFocusPainted(false);
        btn.setBorderPainted(false);
        btn.setContentAreaFilled(false);
        btn.setOpaque(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(new EmptyBorder(7, 13, 7, 13));

        btn.setUI(new javax.swing.plaf.basic.BasicButtonUI() {
            @Override
            public void paint(Graphics g, javax.swing.JComponent c) {
                btn.setForeground(btn.isEnabled() ? text() : textMuted());
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                if (btn.getModel().isPressed()) {
                    g2.setColor(rowSelectionBg());
                } else if (btn.getModel().isRollover()) {
                    g2.setColor(cardBgHover());
                } else {
                    g2.setColor(cardBg());
                }
                g2.fillRoundRect(0, 0, c.getWidth() - 1, c.getHeight() - 1, RADIUS_BTN, RADIUS_BTN);
                g2.setColor(cardBorder());
                g2.drawRoundRect(0, 0, c.getWidth() - 1, c.getHeight() - 1, RADIUS_BTN, RADIUS_BTN);
                g2.dispose();
                super.paint(g, c);
            }
        });
        return btn;
    }

    public static void styleTextField(JTextField field, boolean errorState) {
        field.setFont(FONT_BODY);
        field.setBackground(inputBg());
        field.setForeground(text());
        field.setCaretColor(text());
        Border line = BorderFactory.createLineBorder(errorState ? RED_ALERT : cardBorder(), errorState ? 2 : 1, true);
        field.setBorder(BorderFactory.createCompoundBorder(line, new EmptyBorder(6, 9, 6, 9)));
    }

    public static void styleTable(JTable table) {
        table.setFont(FONT_BODY);
        table.setRowHeight(34);
        table.setFillsViewportHeight(true);
        table.setShowGrid(true);
        table.setGridColor(cardBorder());
        table.setBackground(cardBg());
        table.setForeground(text());
        table.setSelectionBackground(rowSelectionBg());
        table.setSelectionForeground(text());
        table.getTableHeader().setFont(FONT_BODY_BOLD);
        table.getTableHeader().setBackground(headerBg());
        table.getTableHeader().setForeground(titleAccent());
        table.getTableHeader().setReorderingAllowed(false);
    }

    public static void styleScrollPane(JScrollPane scroll) {
        scroll.getViewport().setBackground(cardBg());
        scroll.setBorder(BorderFactory.createLineBorder(cardBorder(), 1));
        scroll.getVerticalScrollBar().setUnitIncrement(16);
    }

    /**
     * Generates crisp Graphics2D vector icons so every screen shares one icon style.
     */
    public static Icon createNavIcon(final String kind, final Color colorOverride) {
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g, int x, int y) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.translate(x, y);
                Color col = colorOverride != null ? colorOverride : text();
                g2.setColor(col);
                g2.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

                if ("DASHBOARD".equals(kind)) {
                    g2.drawRoundRect(1, 1, 6, 6, 2, 2);
                    g2.drawRoundRect(9, 1, 6, 6, 2, 2);
                    g2.drawRoundRect(1, 9, 6, 6, 2, 2);
                    g2.fillRoundRect(9, 9, 6, 6, 2, 2);
                } else if ("MALL_MAP".equals(kind)) {
                    g2.drawRect(1, 2, 14, 12);
                    g2.drawLine(8, 2, 8, 14);
                    g2.drawLine(1, 8, 15, 8);
                } else if ("PRODUCTS".equals(kind)) {
                    g2.drawRoundRect(2, 2, 12, 12, 3, 3);
                    g2.drawLine(2, 6, 14, 6);
                    g2.drawLine(6, 10, 10, 10);
                } else if ("REORDERS".equals(kind)) {
                    g2.drawLine(3, 2, 13, 2);
                    g2.drawLine(3, 14, 13, 14);
                    g2.drawLine(4, 2, 12, 14);
                    g2.drawLine(12, 2, 4, 14);
                } else if ("REPORTS".equals(kind)) {
                    g2.drawLine(2, 14, 14, 14);
                    g2.fillRect(3, 8, 3, 6);
                    g2.fillRect(7, 4, 3, 10);
                    g2.fillRect(11, 6, 3, 8);
                } else if ("SIMULATION".equals(kind)) {
                    g2.drawOval(1, 1, 14, 14);
                    int[] px = {6, 12, 6};
                    int[] py = {5, 8, 11};
                    g2.fillPolygon(px, py, 3);
                } else if ("IMPORT_EXPORT".equals(kind)) {
                    g2.drawLine(5, 2, 5, 11);
                    g2.drawLine(2, 8, 5, 11);
                    g2.drawLine(8, 8, 5, 11);
                    g2.drawLine(11, 14, 11, 5);
                    g2.drawLine(8, 8, 11, 5);
                    g2.drawLine(14, 8, 11, 5);
                } else if ("THREADS".equals(kind)) {
                    g2.drawLine(2, 4, 14, 4);
                    g2.drawLine(2, 8, 14, 8);
                    g2.drawLine(2, 12, 14, 12);
                    g2.fillOval(10, 2, 4, 4);
                    g2.fillOval(4, 6, 4, 4);
                } else if ("RACE_LAB".equals(kind)) {
                    g2.drawOval(2, 2, 12, 12);
                    g2.drawLine(8, 5, 8, 9);
                    g2.fillOval(7, 11, 2, 2);
                } else if ("DATABASE".equals(kind)) {
                    g2.drawOval(2, 2, 12, 4);
                    g2.drawLine(2, 4, 2, 12);
                    g2.drawLine(14, 4, 14, 12);
                    g2.drawArc(2, 6, 12, 4, 180, 180);
                    g2.drawArc(2, 10, 12, 4, 180, 180);
                } else if ("HELP".equals(kind)) {
                    g2.drawOval(1, 1, 14, 14);
                    g2.drawArc(5, 4, 6, 4, 0, 180);
                    g2.drawLine(8, 8, 8, 10);
                    g2.fillOval(7, 11, 2, 2);
                } else if ("BELL".equals(kind)) {
                    g2.drawArc(4, 2, 8, 9, 0, 180);
                    g2.drawLine(4, 6, 3, 12);
                    g2.drawLine(12, 6, 13, 12);
                    g2.drawLine(2, 12, 14, 12);
                    g2.fillOval(7, 13, 2, 2);
                } else {
                    g2.drawOval(3, 3, 10, 10);
                }
                g2.dispose();
            }

            @Override
            public int getIconWidth() {
                return 16;
            }

            @Override
            public int getIconHeight() {
                return 16;
            }
        };
    }
}
