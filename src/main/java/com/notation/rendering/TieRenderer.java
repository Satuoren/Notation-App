package com.notation.rendering;

import com.notation.model.Note.StemDirection;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.CubicCurve2D;

public class TieRenderer {

    /**
     * Draw a tie arc between two note positions.
     *
     * @param x1    X of first note
     * @param y1    Y of first note (notehead center)
     * @param x2    X of second note
     * @param y2    Y of second note
     * @param above true if tie arcs above (used for down-stem notes)
     */
    public void drawTie(Graphics2D g, double x1, double y1, double x2, double y2, boolean above) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(RenderContext.TIE_COLOR);
        g.setStroke(RenderContext.TIE_STROKE);

        double noteheadOffset = RenderContext.NOTEHEAD_WIDTH * 0.5;
        double startX = x1 + noteheadOffset;
        double endX = x2 + noteheadOffset;

        double verticalOffset = above ? -RenderContext.STAFF_SPACING * 0.5 : RenderContext.STAFF_SPACING * 0.5;
        double arcHeight = above ? -RenderContext.STAFF_SPACING * 0.8 : RenderContext.STAFF_SPACING * 0.8;

        double startY = y1 + verticalOffset;
        double endY = y2 + verticalOffset;

        double dx = endX - startX;
        double ctrlX1 = startX + dx * 0.25;
        double ctrlY1 = startY + arcHeight;
        double ctrlX2 = startX + dx * 0.75;
        double ctrlY2 = endY + arcHeight;

        CubicCurve2D curve = new CubicCurve2D.Double(
                startX, startY, ctrlX1, ctrlY1, ctrlX2, ctrlY2, endX, endY
        );

        g.draw(curve);
    }

    /**
     * Determine if the tie should curve above or below based on stem direction.
     */
    public static boolean tieAbove(StemDirection dir) {
        // If stems go down, tie curves above (and vice versa)
        return dir == StemDirection.DOWN;
    }
}
