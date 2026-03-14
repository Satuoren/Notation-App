package com.notation.rendering;

import com.notation.font.SMuFLGlyphs;
import com.notation.model.Duration;
import com.notation.model.Rest;

import java.awt.Graphics2D;
import java.awt.RenderingHints;

public class RestRenderer {

    public void drawRest(Graphics2D g, Rest rest, double x, double staffTop, RenderContext ctx) {
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(RenderContext.NOTE_COLOR);
        g.setFont(ctx.getBravuraFont());

        char glyph = SMuFLGlyphs.restGlyph(rest.getDuration());
        double y = getRestY(rest.getDuration(), staffTop);

        g.drawString(String.valueOf(glyph), (float) x, (float) y);

        // Draw augmentation dot for dotted rests
        if (rest.isDotted()) {
            double dotX = x + RenderContext.STAFF_SPACING * 1.5;
            // Position dot in a space (between 2nd and 3rd lines)
            double dotY = staffTop + 1.5 * RenderContext.STAFF_SPACING;
            int dotSize = 4;
            g.fillOval((int) dotX, (int) (dotY - dotSize / 2.0), dotSize, dotSize);
        }
    }

    /**
     * Returns the Y position for a rest glyph.
     * Rest positions follow standard engraving conventions.
     */
    private double getRestY(Duration duration, double staffTop) {
        return switch (duration) {
            // Whole rest hangs from the 4th line (index 1 from top)
            case WHOLE -> staffTop + RenderContext.STAFF_SPACING;
            // Half rest sits on the 3rd line (index 2 from top, middle)
            case HALF -> staffTop + 2 * RenderContext.STAFF_SPACING;
            // Quarter rest and shorter are centered on the staff
            default -> staffTop + 2 * RenderContext.STAFF_SPACING;
        };
    }
}
