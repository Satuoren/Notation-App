package com.notation.font;

import com.notation.model.Duration;
import com.notation.model.Note.StemDirection;

public final class SMuFLGlyphs {

    private SMuFLGlyphs() {}

    // Clefs
    public static final char TREBLE_CLEF = '\uE050';
    public static final char BASS_CLEF = '\uE062';
    public static final char ALTO_CLEF = '\uE05C';
    public static final char PERCUSSION_CLEF = '\uE069';

    // Metronome marks
    public static final char METRONOME_NOTE_QUARTER_UP = '\uE1D5';

    // Noteheads
    public static final char NOTEHEAD_WHOLE = '\uE0A2';
    public static final char NOTEHEAD_HALF = '\uE0A3';
    public static final char NOTEHEAD_BLACK = '\uE0A4';
    // Percussion noteheads
    public static final char NOTEHEAD_X_WHOLE = '\uE0A7';
    public static final char NOTEHEAD_X_HALF = '\uE0A8';
    public static final char NOTEHEAD_X_BLACK = '\uE0A9';
    public static final char NOTEHEAD_DIAMOND = '\uE0DB';
    // X with circle (open hi-hat) - SMuFL noteheadCircleX
    public static final char NOTEHEAD_X_CIRCLE = '\uE0B3';

    // Flags (up-stem)
    public static final char FLAG_8TH_UP = '\uE240';
    public static final char FLAG_16TH_UP = '\uE242';
    public static final char FLAG_32ND_UP = '\uE244';
    public static final char FLAG_64TH_UP = '\uE246';

    // Flags (down-stem)
    public static final char FLAG_8TH_DOWN = '\uE241';
    public static final char FLAG_16TH_DOWN = '\uE243';
    public static final char FLAG_32ND_DOWN = '\uE245';
    public static final char FLAG_64TH_DOWN = '\uE247';

    // Rests
    public static final char REST_WHOLE = '\uE4E3';
    public static final char REST_HALF = '\uE4E4';
    public static final char REST_QUARTER = '\uE4E5';
    public static final char REST_8TH = '\uE4E6';
    public static final char REST_16TH = '\uE4E7';
    public static final char REST_32ND = '\uE4E8';
    public static final char REST_64TH = '\uE4E9';

    // Augmentation dot
    public static final char AUGMENTATION_DOT = '\uE1E7';

    // Accidentals
    public static final char FLAT = '\uE260';
    public static final char NATURAL = '\uE261';
    public static final char SHARP = '\uE262';

    // Time signature digits (U+E080 through U+E089)
    public static final char TIME_SIG_0 = '\uE080';

    public static char timeSignatureDigit(int digit) {
        return (char) (TIME_SIG_0 + digit);
    }

    public static char noteheadGlyph(Duration duration) {
        return switch (duration) {
            case WHOLE -> NOTEHEAD_WHOLE;
            case HALF -> NOTEHEAD_HALF;
            default -> NOTEHEAD_BLACK;
        };
    }

    /** Returns the X-shaped notehead glyph for cymbals in percussion notation. */
    public static char noteheadXGlyph(Duration duration) {
        return switch (duration) {
            case WHOLE -> NOTEHEAD_X_WHOLE;
            case HALF -> NOTEHEAD_X_HALF;
            default -> NOTEHEAD_X_BLACK;
        };
    }

    public static char flagGlyph(Duration duration, StemDirection direction) {
        boolean up = direction == StemDirection.UP;
        return switch (duration) {
            case EIGHTH -> up ? FLAG_8TH_UP : FLAG_8TH_DOWN;
            case SIXTEENTH -> up ? FLAG_16TH_UP : FLAG_16TH_DOWN;
            case THIRTY_SECOND -> up ? FLAG_32ND_UP : FLAG_32ND_DOWN;
            case SIXTY_FOURTH -> up ? FLAG_64TH_UP : FLAG_64TH_DOWN;
            default -> '\0';
        };
    }

    public static char restGlyph(Duration duration) {
        return switch (duration) {
            case WHOLE -> REST_WHOLE;
            case HALF -> REST_HALF;
            case QUARTER -> REST_QUARTER;
            case EIGHTH -> REST_8TH;
            case SIXTEENTH -> REST_16TH;
            case THIRTY_SECOND -> REST_32ND;
            case SIXTY_FOURTH -> REST_64TH;
        };
    }
}
