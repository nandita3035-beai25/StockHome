package com.mall.ui.gui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Non-blocking Toast Notification overlay for Swing.
 * Supports SUCCESS, WARNING, ERROR, and INFO styles with smooth fade-out.
 */
public class ToastManager {

    public enum ToastType {
        SUCCESS, WARNING, ERROR, INFO
    }

    private static class ToastEntry {
        final String title;
        final String message;
        final ToastType type;
        float alpha = 1.0f;
        int ticksRemaining;

        ToastEntry(String title, String message, ToastType type, int durationTicks) {
            this.title = title;
            this.message = message;
            this.type = type;
            this.ticksRemaining = durationTicks;
        }
    }

    private final JFrame hostFrame;
    private final OverlayCanvas overlay;
    private final List<ToastEntry> entries = new ArrayList<ToastEntry>();
    private final Timer animTimer;

    public ToastManager(final JFrame hostFrame) {
        this.hostFrame = hostFrame;
        this.overlay = new OverlayCanvas();
        overlay.setOpaque(false);

        final JLayeredPane layeredPane = hostFrame.getLayeredPane();
        layeredPane.add(overlay, JLayeredPane.POPUP_LAYER);
        syncBounds();

        hostFrame.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                syncBounds();
            }
        });

        this.animTimer = new Timer(45, new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                boolean changed = false;
                Iterator<ToastEntry> it = entries.iterator();
                while (it.hasNext()) {
                    ToastEntry entry = it.next();
                    if (entry.ticksRemaining > 0) {
                        entry.ticksRemaining--;
                    } else {
                        entry.alpha -= 0.08f;
                        changed = true;
                        if (entry.alpha <= 0.02f) {
                            it.remove();
                        }
                    }
                }
                if (changed || !entries.isEmpty()) {
                    overlay.repaint();
                }
                if (entries.isEmpty()) {
                    animTimer.stop();
                }
            }
        });
    }

    private void syncBounds() {
        Dimension sz = hostFrame.getLayeredPane().getSize();
        overlay.setBounds(0, 0, Math.max(100, sz.width), Math.max(100, sz.height));
    }

    public void showToast(final ToastType type, final String title, final String message) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(new Runnable() {
                @Override
                public void run() {
                    showToast(type, title, message);
                }
            });
            return;
        }

        syncBounds();
        while (entries.size() >= 4) {
            entries.remove(0);
        }
        // ~3.2s hold before fade
        entries.add(new ToastEntry(title, message, type != null ? type : ToastType.INFO, 70));
        if (!animTimer.isRunning()) {
            animTimer.start();
        }
        overlay.repaint();
    }

    private class OverlayCanvas extends JComponent {
        @Override
        public boolean contains(int x, int y) {
            return false; // Let mouse events pass cleanly to underlying controls
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (entries.isEmpty()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int toastW = 350;
            int toastH = 64;
            int gap = 10;
            int x = getWidth() - toastW - 22;
            int y = getHeight() - 56 - toastH; // Above bottom ticker bar

            for (int i = entries.size() - 1; i >= 0; i--) {
                ToastEntry t = entries.get(i);
                if (y < 70) break;

                Color accent;
                if (t.type == ToastType.SUCCESS) {
                    accent = Theme.GREEN_SAFE;
                } else if (t.type == ToastType.WARNING) {
                    accent = Theme.YELLOW_WARN;
                } else if (t.type == ToastType.ERROR) {
                    accent = Theme.RED_ALERT;
                } else {
                    accent = Theme.TEAL;
                }

                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, t.alpha))));

                // Drop shadow
                g2.setColor(new Color(0, 0, 0, 80));
                g2.fillRoundRect(x + 2, y + 3, toastW, toastH, 12, 12);

                // Card background
                g2.setColor(Theme.isDarkMode() ? new Color(22, 33, 54) : new Color(255, 255, 255));
                g2.fillRoundRect(x, y, toastW, toastH, 12, 12);

                // Border + Left Accent Strip
                g2.setColor(Theme.cardBorder());
                g2.drawRoundRect(x, y, toastW, toastH, 12, 12);

                g2.setColor(accent);
                g2.fillRoundRect(x, y, 6, toastH, 6, 6);

                // Title
                g2.setFont(Theme.FONT_BODY_BOLD);
                g2.setColor(accent);
                g2.drawString(t.title, x + 16, y + 23);

                // Message (truncated neatly if too long)
                g2.setFont(Theme.FONT_SMALL);
                g2.setColor(Theme.text());
                FontMetrics fm = g2.getFontMetrics();
                String msg = t.message != null ? t.message : "";
                while (fm.stringWidth(msg) > toastW - 28 && msg.length() > 6) {
                    msg = msg.substring(0, msg.length() - 4) + "...";
                }
                g2.drawString(msg, x + 16, y + 44);

                y -= (toastH + gap);
            }

            g2.dispose();
        }
    }
}
