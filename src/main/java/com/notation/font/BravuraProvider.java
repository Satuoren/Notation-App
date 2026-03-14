package com.notation.font;

import java.awt.Font;
import java.awt.FontFormatException;
import java.io.IOException;
import java.io.InputStream;

public final class BravuraProvider {

    private static Font baseFont;

    private BravuraProvider() {}

    public static void initialize() {
        try (InputStream is = BravuraProvider.class.getResourceAsStream("/fonts/Bravura.otf")) {
            if (is == null) {
                throw new RuntimeException("Bravura.otf not found in resources/fonts/");
            }
            baseFont = Font.createFont(Font.TRUETYPE_FONT, is);
        } catch (FontFormatException | IOException e) {
            throw new RuntimeException("Failed to load Bravura font", e);
        }
    }

    /**
     * Returns the Bravura font at the specified point size.
     * For correct staff rendering, size should be 4 * staffSpacing
     * (since Bravura defines 1 staff space = 0.25 em).
     */
    public static Font getFont(float size) {
        if (baseFont == null) {
            initialize();
        }
        return baseFont.deriveFont(size);
    }
}
