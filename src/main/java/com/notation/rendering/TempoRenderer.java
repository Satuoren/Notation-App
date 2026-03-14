package com.notation.rendering;

import com.notation.font.SMuFLGlyphs;

import java.awt.*;

/**
 * Renders a tempo marking (e.g., ♩ = 100) above the first staff.
 */
public class TempoRenderer {

    /**
     * Draws a tempo marking at the given position.
     *
     * @param g   Graphics context
     * @param bpm Beats per minute
     * @param x   X position (left edge of first measure)
     * @param y   Y position (baseline for the text)
     * @param ctx Render context for fonts
     */
    public void drawTempoMarking(Graphics2D g, int bpm, double x, double y, RenderContext ctx) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(RenderContext.NOTE_COLOR);

        // Draw quarter note glyph using Bravura small font
        Font metFont = ctx.getBravuraSmall();
        g.setFont(metFont);
        String noteGlyph = String.valueOf(SMuFLGlyphs.METRONOME_NOTE_QUARTER_UP);
        FontMetrics mfm = g.getFontMetrics();
        g.drawString(noteGlyph, (float) x, (float) y);
        int glyphWidth = mfm.stringWidth(noteGlyph);

        // Draw " = 100" in bold UI font
        Font tempoFont = new Font("SF Pro Text", Font.BOLD, 13);
        g.setFont(tempoFont);
        String tempoText = " = " + bpm;
        g.drawString(tempoText, (float) (x + glyphWidth + 1), (float) y);
    }
}
