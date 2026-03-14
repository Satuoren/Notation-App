package com.notation.ui;

import com.notation.model.Duration;
import com.notation.rendering.RenderContext;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

public class DurationButton extends JToggleButton {

    private final Duration duration;
    private boolean hovered = false;

    public DurationButton(Duration duration) {
        this.duration = duration;
        setText(duration.getDisplayName());
        setFont(new Font("SF Pro Text", Font.PLAIN, 11));
        setFocusPainted(false);
        setBorderPainted(false);
        setContentAreaFilled(false);
        setPreferredSize(new Dimension(52, 42));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovered = true;
                repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovered = false;
                repaint();
            }
        });
    }

    public Duration getDuration() {
        return duration;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int w = getWidth();
        int h = getHeight();
        int arc = 8;

        if (isSelected()) {
            g2.setColor(RenderContext.BUTTON_SELECTED_BG);
            g2.fillRoundRect(2, 2, w - 4, h - 4, arc, arc);
            g2.setColor(RenderContext.BUTTON_SELECTED);
        } else if (hovered) {
            g2.setColor(RenderContext.BUTTON_HOVER);
            g2.fillRoundRect(2, 2, w - 4, h - 4, arc, arc);
            g2.setColor(RenderContext.NOTE_COLOR);
        } else {
            g2.setColor(RenderContext.NOTE_COLOR);
        }

        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        String text = duration.getDisplayName();
        String shortcut = duration.getShortcut();
        int totalHeight = fm.getAscent() + fm.getDescent() + fm.getAscent();
        int baseY = (h - totalHeight) / 2 + fm.getAscent();
        int textX = (w - fm.stringWidth(text)) / 2;
        g2.drawString(text, textX, baseY);

        // Draw shortcut hint below
        Font shortcutFont = getFont().deriveFont(9f);
        g2.setFont(shortcutFont);
        FontMetrics sfm = g2.getFontMetrics();
        Color baseColor = g2.getColor();
        g2.setColor(new Color(baseColor.getRed(), baseColor.getGreen(), baseColor.getBlue(), 140));
        int sx = (w - sfm.stringWidth(shortcut)) / 2;
        g2.drawString(shortcut, sx, baseY + fm.getDescent() + sfm.getAscent() - 2);
        g2.setColor(baseColor);

        g2.dispose();
    }
}
