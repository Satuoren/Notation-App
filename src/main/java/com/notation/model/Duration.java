package com.notation.model;

public enum Duration {
    WHOLE(4.0, 0, "Whole", "\u21E71"),
    HALF(2.0, 0, "Half", "\u21E72"),
    QUARTER(1.0, 0, "Quarter", "\u21E73"),
    EIGHTH(0.5, 1, "8th", "\u21E74"),
    SIXTEENTH(0.25, 2, "16th", "\u21E75"),
    THIRTY_SECOND(0.125, 3, "32nd", "\u21E76"),
    SIXTY_FOURTH(0.0625, 4, "64th", "\u21E77");

    private final double beats;
    private final int beamCount;
    private final String displayName;
    private final String shortcut;

    Duration(double beats, int beamCount, String displayName, String shortcut) {
        this.beats = beats;
        this.beamCount = beamCount;
        this.displayName = displayName;
        this.shortcut = shortcut;
    }

    public double getBeats() {
        return beats;
    }

    public int getBeamCount() {
        return beamCount;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getShortcut() {
        return shortcut;
    }

    public boolean hasStem() {
        return this != WHOLE;
    }

    public boolean hasFlag() {
        return beamCount >= 1;
    }
}
