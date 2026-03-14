package com.notation.rendering;

import com.notation.font.BravuraProvider;
import com.notation.model.KeySignature;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Stroke;

public class RenderContext {

    // Staff geometry
    public static final int STAFF_SPACING = 14;
    public static final int STAFF_HEIGHT = STAFF_SPACING * 4;
    public static final int STAFF_TOP_MARGIN = 80;
    public static final int STAFF_START_X = 80;
    public static final int STAFF_LEFT_MARGIN_BASE = 160;
    public static final int MEASURE_MIN_WIDTH = 250;
    public static final int NOTE_SPACING = 50;
    public static final int CLEF_WIDTH = 40;
    public static final int TIME_SIG_WIDTH = 30;

    // Stem and beam
    public static final double STEM_LENGTH = STAFF_SPACING * 3.5;
    public static final int BEAM_THICKNESS = 5;
    public static final int BEAM_GAP = 4;
    public static final double STEM_THICKNESS = 1.5;

    // Notehead dimensions (approximate for Bravura)
    public static final double NOTEHEAD_WIDTH = STAFF_SPACING * 1.2;
    public static final double NOTEHEAD_HEIGHT = STAFF_SPACING;
    // Small offset to shift notehead toward stem for visual connection
    public static final double NOTEHEAD_STEM_OFFSET = -1.0;
    // Minimum horizontal distance between adjacent noteheads
    public static final double MIN_NOTE_GAP = STAFF_SPACING * 2.5;

    // Colors
    public static final Color STAFF_LINE_COLOR = new Color(50, 50, 50);
    public static final Color NOTE_COLOR = new Color(20, 20, 20);
    public static final Color SELECTED_COLOR = new Color(0, 102, 204);
    public static final Color GHOST_COLOR = new Color(0, 102, 204, 80);
    public static final Color BACKGROUND_COLOR = new Color(255, 255, 253);
    public static final Color TIE_COLOR = new Color(20, 20, 20);
    public static final Color TOOLBAR_BG = new Color(245, 245, 247);
    public static final Color TOOLBAR_BORDER = new Color(210, 210, 215);
    public static final Color BUTTON_HOVER = new Color(225, 225, 230);
    public static final Color BUTTON_SELECTED = new Color(0, 102, 204);
    public static final Color BUTTON_SELECTED_BG = new Color(0, 102, 204, 20);
    public static final Color PLAYBACK_BAR_COLOR = new Color(30, 120, 255, 160);

    // Strokes
    public static final Stroke STAFF_LINE_STROKE = new BasicStroke(1.2f);
    public static final Stroke STEM_STROKE = new BasicStroke((float) STEM_THICKNESS, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    public static final Stroke BARLINE_STROKE = new BasicStroke(1.5f);
    public static final Stroke THIN_BARLINE_STROKE = new BasicStroke(1.0f);
    public static final Stroke TIE_STROKE = new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    public static final Stroke LEDGER_STROKE = new BasicStroke(1.2f);

    // Fonts
    private final Font bravuraFont;
    private final Font bravuraSmall;
    private final Font uiFont;

    public RenderContext() {
        float fontSize = 4.0f * STAFF_SPACING;
        this.bravuraFont = BravuraProvider.getFont(fontSize);
        this.bravuraSmall = BravuraProvider.getFont(fontSize * 0.5f);
        this.uiFont = new Font("SF Pro Text", Font.PLAIN, 12);
    }

    public Font getBravuraFont() {
        return bravuraFont;
    }

    public Font getBravuraSmall() {
        return bravuraSmall;
    }

    public Font getUiFont() {
        return uiFont;
    }

    /**
     * Computes the left margin (start X for first measure) accounting for key signature width.
     */
    public static double getStaffLeftMargin(KeySignature keySig) {
        return STAFF_LEFT_MARGIN_BASE + keySig.getWidth(STAFF_SPACING);
    }

    /**
     * Convert a staff position (0=C4) to a Y pixel coordinate.
     * staffTop is the Y of the top line (F5, position 10).
     */
    public static double staffPositionToY(int staffPosition, double staffTop) {
        int halfSpacesFromTop = 10 - staffPosition;
        return staffTop + halfSpacesFromTop * (STAFF_SPACING / 2.0);
    }

    /**
     * Convert a Y pixel coordinate back to the nearest staff position.
     */
    public static int yToStaffPosition(double y, double staffTop) {
        double halfSpacesFromTop = (y - staffTop) / (STAFF_SPACING / 2.0);
        int rounded = (int) Math.round(halfSpacesFromTop);
        return 10 - rounded;
    }
}
