package com.notation.rendering;

import com.notation.font.SMuFLGlyphs;
import com.notation.model.KeySignature;
import com.notation.model.Measure;
import com.notation.model.Staff;
import com.notation.model.TimeSignature;

import java.awt.Graphics2D;
import java.awt.RenderingHints;

public class StaffRenderer {

    public void drawStaffLines(Graphics2D g, double x, double width, double staffTop) {
        g.setColor(RenderContext.STAFF_LINE_COLOR);
        g.setStroke(RenderContext.STAFF_LINE_STROKE);

        // Disable anti-aliasing for crisp horizontal lines
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        for (int i = 0; i < 5; i++) {
            int y = (int) (staffTop + i * RenderContext.STAFF_SPACING);
            g.drawLine((int) x, y, (int) (x + width), y);
        }

        // Restore anti-aliasing
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    public void drawClef(Graphics2D g, Staff.ClefType clef, double x, double staffTop, RenderContext ctx) {
        g.setColor(RenderContext.NOTE_COLOR);
        g.setFont(ctx.getBravuraFont());

        String glyph = String.valueOf(clef.getGlyph());

        if (clef == Staff.ClefType.TREBLE) {
            // Treble clef origin is on the G line (second from bottom = line index 3 from top)
            double y = staffTop + 3 * RenderContext.STAFF_SPACING;
            g.drawString(glyph, (float) x, (float) y);
        } else if (clef == Staff.ClefType.ALTO) {
            // Alto clef origin is on the middle line (line index 2 from top)
            double y = staffTop + 2 * RenderContext.STAFF_SPACING;
            g.drawString(glyph, (float) x, (float) y);
        } else if (clef == Staff.ClefType.PERCUSSION) {
            // Percussion clef: two vertical lines centered on the middle line
            double y = staffTop + 2 * RenderContext.STAFF_SPACING;
            g.drawString(glyph, (float) x, (float) y);
        } else {
            // Bass clef origin is on the F line (second from top = line index 1)
            double y = staffTop + 1 * RenderContext.STAFF_SPACING;
            g.drawString(glyph, (float) x, (float) y);
        }
    }

    public void drawTimeSignature(Graphics2D g, TimeSignature ts, double x, double staffTop, RenderContext ctx) {
        g.setColor(RenderContext.NOTE_COLOR);
        g.setFont(ctx.getBravuraFont());

        // SMuFL time sig digits span 2 staff spaces.
        // In Bravura, the baseline of time sig digits aligns with the bottom of the
        // two-space region. Adjust with a small upward nudge for visual centering.
        double nudge = RenderContext.STAFF_SPACING * 1.0;

        // Numerator: occupies top half of staff (lines 0-2), baseline at line 2 (middle)
        String numStr = String.valueOf(SMuFLGlyphs.timeSignatureDigit(ts.numerator()));
        double numY = staffTop + 2.0 * RenderContext.STAFF_SPACING - nudge;
        g.drawString(numStr, (float) x, (float) numY);

        // Denominator: occupies bottom half of staff (lines 2-4), baseline at line 4 (bottom)
        String denStr = String.valueOf(SMuFLGlyphs.timeSignatureDigit(ts.denominator()));
        double denY = staffTop + 4.0 * RenderContext.STAFF_SPACING - nudge;
        g.drawString(denStr, (float) x, (float) denY);
    }

    public void drawBarline(Graphics2D g, Measure.BarlineType type, double x, double staffTop) {
        g.setColor(RenderContext.STAFF_LINE_COLOR);

        double bottom = staffTop + RenderContext.STAFF_HEIGHT;

        switch (type) {
            case SINGLE -> {
                g.setStroke(RenderContext.THIN_BARLINE_STROKE);
                g.drawLine((int) x, (int) staffTop, (int) x, (int) bottom);
            }
            case DOUBLE -> {
                g.setStroke(RenderContext.THIN_BARLINE_STROKE);
                g.drawLine((int) x - 4, (int) staffTop, (int) x - 4, (int) bottom);
                g.setStroke(RenderContext.BARLINE_STROKE);
                g.drawLine((int) x, (int) staffTop, (int) x, (int) bottom);
            }
            case FINAL -> {
                g.setStroke(RenderContext.THIN_BARLINE_STROKE);
                g.drawLine((int) x - 6, (int) staffTop, (int) x - 6, (int) bottom);
                g.setStroke(new java.awt.BasicStroke(4.0f));
                g.drawLine((int) x, (int) staffTop, (int) x, (int) bottom);
            }
        }
    }

    public void drawKeySignature(Graphics2D g, KeySignature keySig, double x, double staffTop, RenderContext ctx) {
        if (keySig.getCount() == 0) return;

        g.setColor(RenderContext.NOTE_COLOR);
        g.setFont(ctx.getBravuraFont());

        char glyph = keySig.isSharps() ? SMuFLGlyphs.SHARP : SMuFLGlyphs.FLAT;
        int[] positions = keySig.getPositions();

        double spacing = RenderContext.STAFF_SPACING * 0.85;
        for (int i = 0; i < positions.length; i++) {
            double accX = x + i * spacing;
            double accY = staffTop + positions[i] * (RenderContext.STAFF_SPACING / 2.0);
            g.drawString(String.valueOf(glyph), (float) accX, (float) accY);
        }
    }

    /**
     * Draw a barline with custom staff height (for tablature staves with 6 lines).
     */
    public void drawBarlineCustomHeight(Graphics2D g, Measure.BarlineType type, double x,
                                         double staffTop, double staffHeight) {
        g.setColor(RenderContext.STAFF_LINE_COLOR);
        double bottom = staffTop + staffHeight;
        switch (type) {
            case SINGLE -> {
                g.setStroke(RenderContext.THIN_BARLINE_STROKE);
                g.drawLine((int) x, (int) staffTop, (int) x, (int) bottom);
            }
            case DOUBLE -> {
                g.setStroke(RenderContext.THIN_BARLINE_STROKE);
                g.drawLine((int) x - 4, (int) staffTop, (int) x - 4, (int) bottom);
                g.setStroke(RenderContext.BARLINE_STROKE);
                g.drawLine((int) x, (int) staffTop, (int) x, (int) bottom);
            }
            case FINAL -> {
                g.setStroke(RenderContext.THIN_BARLINE_STROKE);
                g.drawLine((int) x - 6, (int) staffTop, (int) x - 6, (int) bottom);
                g.setStroke(new java.awt.BasicStroke(4.0f));
                g.drawLine((int) x, (int) staffTop, (int) x, (int) bottom);
            }
        }
    }

    /**
     * Draw the initial barline at the start of the staff.
     */
    public void drawInitialBarline(Graphics2D g, double x, double staffTop) {
        g.setColor(RenderContext.STAFF_LINE_COLOR);
        g.setStroke(RenderContext.BARLINE_STROKE);
        double bottom = staffTop + RenderContext.STAFF_HEIGHT;
        g.drawLine((int) x, (int) staffTop, (int) x, (int) bottom);
    }
}
