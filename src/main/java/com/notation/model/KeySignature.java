package com.notation.model;

public enum KeySignature {
    C_MAJOR(0, true, "C Major / A Minor"),
    G_MAJOR(1, true, "G Major / E Minor"),
    D_MAJOR(2, true, "D Major / B Minor"),
    A_MAJOR(3, true, "A Major / F\u266F Minor"),
    E_MAJOR(4, true, "E Major / C\u266F Minor"),
    B_MAJOR(5, true, "B Major / G\u266F Minor"),
    F_SHARP_MAJOR(6, true, "F\u266F Major / D\u266F Minor"),
    C_SHARP_MAJOR(7, true, "C\u266F Major / A\u266F Minor"),
    F_MAJOR(1, false, "F Major / D Minor"),
    B_FLAT_MAJOR(2, false, "B\u266D Major / G Minor"),
    E_FLAT_MAJOR(3, false, "E\u266D Major / C Minor"),
    A_FLAT_MAJOR(4, false, "A\u266D Major / F Minor"),
    D_FLAT_MAJOR(5, false, "D\u266D Major / B\u266D Minor"),
    G_FLAT_MAJOR(6, false, "G\u266D Major / E\u266D Minor"),
    C_FLAT_MAJOR(7, false, "C\u266D Major / F Minor");

    private final int count;
    private final boolean sharps;
    private final String displayName;

    // Staff positions for sharps in treble clef (halfSpacesFromTop)
    // F♯=0, C♯=3, G♯=6, D♯=2, A♯=5, E♯=1, B♯=4
    private static final int[] SHARP_POSITIONS_TREBLE = {0, 3, 6, 2, 5, 1, 4};

    // Staff positions for flats in treble clef (halfSpacesFromTop)
    // B♭=4, E♭=1, A♭=5, D♭=2, G♭=6, C♭=3, F♭=0
    private static final int[] FLAT_POSITIONS_TREBLE = {4, 1, 5, 2, 6, 3, 0};

    KeySignature(int count, boolean sharps, String displayName) {
        this.count = count;
        this.sharps = sharps;
        this.displayName = displayName;
    }

    public int getCount() {
        return count;
    }

    public boolean isSharps() {
        return sharps;
    }

    public boolean isFlats() {
        return !sharps && count > 0;
    }

    public String getDisplayName() {
        return displayName;
    }

    /**
     * Returns the halfSpacesFromTop positions for each accidental in the key signature
     * (treble clef).
     */
    public int[] getPositions() {
        int[] positions = new int[count];
        int[] source = sharps ? SHARP_POSITIONS_TREBLE : FLAT_POSITIONS_TREBLE;
        System.arraycopy(source, 0, positions, 0, count);
        return positions;
    }

    /**
     * Width in staff spacings needed to render this key signature.
     */
    public double getWidth(double staffSpacing) {
        if (count == 0) return 0;
        return count * staffSpacing * 0.85 + staffSpacing * 0.5;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
