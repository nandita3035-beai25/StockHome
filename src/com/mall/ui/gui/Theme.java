package com.mall.ui.gui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.Border;
import javax.swing.border.EmptyBorder;

/**
 * Simple Theme and Swing Component Styling Utility for StockHome.
 *
 * Uses only basic Swing/AWT properties (Color, Font, BorderFactory, JPanel, JButton, JTable)
 * so every UI helper is clear and easy to explain during viva.
 */
public final class Theme {

    private static boolean darkMode = false;
    private static boolean largeFont = false;

    // Spacing Constants
    public static final int SPACE_XS = 6;
    public static final int SPACE_SM = 10;
    public static final int SPACE_MD = 14;
    public static final int SPACE_LG = 20;

    // Fonts
    public static Font FONT_LARGE_TITLE = new Font("Segoe UI", Font.BOLD, 22);
    public static Font FONT_TITLE = new Font("Segoe UI", Font.BOLD, 17);
    public static Font FONT_HEADER = new Font("Segoe UI", Font.BOLD, 14);
    public static Font FONT_BODY = new Font("Segoe UI", Font.PLAIN, 13);
    public static Font FONT_BODY_BOLD = new Font("Segoe UI", Font.BOLD, 13);
    public static Font FONT_SMALL = new Font("Segoe UI", Font.PLAIN, 11);
    public static Font FONT_MONO = new Font("Consolas", Font.PLAIN, 12);

    // StockHome Brand & Accent Palette
    public static final Color GOLD = new Color(201, 170, 117);        // #C9AA75 Muted Gold
    public static final Color TEAL = new Color(41, 72, 61);           // #29483D Deep Forest Green
    public static final Color INDIGO = new Color(111, 154, 184);      // #6F9AB8 Pastel Blue
    public static final Color TERRACOTTA = new Color(194, 107, 77);   // #C26B4D Warm Terracotta
    public static final Color LAVENDER = new Color(142, 127, 168);    // #8E7FA8 Soft Lavender
    public static final Color GREEN_SAFE = new Color(46, 138, 86);
    public static final Color YELLOW_WARN = new Color(208, 146, 30);
    public static final Color RED_ALERT = new Color(196, 62, 54);

    static {
        rebuildFonts();
    }

    private Theme() {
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

    public static void toggleTheme() {
        darkMode = !darkMode;
    }

    public static void toggleFontSize() {
        largeFont = !largeFont;
        rebuildFonts();
    }

    public static Color bg() {
        return darkMode ? new Color(22, 34, 29) : new Color(245, 243, 236); // Warm Ivory
    }

    public static Color sidebarBg() {
        return darkMode ? new Color(16, 26, 22) : new Color(221, 230, 219); // Soft Mist Green
    }

    public static Color headerBg() {
        return darkMode ? new Color(28, 44, 38) : Color.WHITE;
    }

    public static Color cardBg() {
        return darkMode ? new Color(32, 50, 43) : Color.WHITE;
    }

    public static Color cardBorder() {
        return darkMode ? new Color(65, 92, 81) : new Color(205, 217, 204);
    }

    public static Color text() {
        return darkMode ? new Color(244, 242, 236) : new Color(24, 34, 30);
    }

    public static Color textMuted() {
        return darkMode ? new Color(165, 184, 173) : new Color(92, 110, 101);
    }

    public static Color accentText() {
        return darkMode ? new Color(156, 189, 165) : new Color(41, 72, 61);
    }

    public static Color titleAccent() {
        return darkMode ? GOLD : new Color(41, 72, 61);
    }

    public static Color inputBg() {
        return darkMode ? new Color(24, 38, 33) : new Color(252, 251, 247);
    }

    public static Color rowHoverBg() {
        return darkMode ? new Color(40, 62, 54) : new Color(235, 241, 233);
    }

    public static Color rowSelectionBg() {
        return darkMode ? new Color(48, 76, 65) : new Color(221, 230, 219);
    }

    /**
     * Creates a basic bordered Swing JPanel card.
     */
    public static JPanel createCard() {
        JPanel card = new JPanel();
        card.setOpaque(true);
        card.setBackground(cardBg());
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(cardBorder(), 1),
                new EmptyBorder(SPACE_MD, SPACE_MD, SPACE_MD, SPACE_MD)));
        return card;
    }

    /**
     * Creates a standard filled Swing JButton with readable foreground contrast.
     */
    public static JButton createButton(String text, Color baseColor) {
        JButton btn = new JButton(text);
        btn.setFont(FONT_BODY_BOLD);
        btn.setBackground(baseColor);
        btn.setForeground(Color.WHITE);
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setBorderPainted(true);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(baseColor.darker(), 1),
                new EmptyBorder(7, 13, 7, 13)));
        return btn;
    }

    /**
     * Creates a standard secondary outline Swing JButton.
     */
    public static JButton createOutlineButton(String text) {
        JButton btn = new JButton(text);
        btn.setFont(FONT_BODY_BOLD);
        btn.setBackground(cardBg());
        btn.setForeground(text());
        btn.setOpaque(true);
        btn.setContentAreaFilled(true);
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(cardBorder(), 1),
                new EmptyBorder(6, 12, 6, 12)));
        return btn;
    }

    public static void styleTextField(JTextField field, boolean errorState) {
        field.setFont(FONT_BODY);
        field.setBackground(inputBg());
        field.setForeground(text());
        field.setCaretColor(text());
        Border line = BorderFactory.createLineBorder(errorState ? RED_ALERT : cardBorder(), errorState ? 2 : 1);
        field.setBorder(BorderFactory.createCompoundBorder(line, new EmptyBorder(6, 9, 6, 9)));
    }

    public static void styleTable(JTable table) {
        table.setFont(FONT_BODY);
        table.setRowHeight(32);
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
}
