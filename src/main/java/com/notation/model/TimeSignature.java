package com.notation.model;

public record TimeSignature(int numerator, int denominator) {

    /** Common time signatures for the toolbar selector. */
    public static final TimeSignature[] COMMON_TIME_SIGNATURES = {
        new TimeSignature(2, 4),
        new TimeSignature(3, 4),
        new TimeSignature(4, 4),
        new TimeSignature(5, 4),
        new TimeSignature(6, 4),
        new TimeSignature(2, 2),
        new TimeSignature(3, 8),
        new TimeSignature(6, 8),
        new TimeSignature(9, 8),
        new TimeSignature(12, 8),
    };

    public static final TimeSignature FOUR_FOUR = new TimeSignature(4, 4);

    public String getDisplayName() {
        return numerator + "/" + denominator;
    }

    public double totalBeats() {
        return numerator * (4.0 / denominator);
    }

    /**
     * Returns the beat group size for beaming purposes.
     * For x/4 time: 1.0 (quarter note beats)
     * For x/8 time with compound grouping (6/8, 9/8, 12/8): 1.5
     * For x/8 simple: 0.5
     * For x/2 time: 2.0
     */
    public double beatGroupSize() {
        if (denominator == 4) return 1.0;
        if (denominator == 8) {
            if (numerator % 3 == 0 && numerator > 3) return 1.5;
            return 0.5;
        }
        if (denominator == 2) return 2.0;
        if (denominator == 16) return 0.25;
        return 1.0;
    }

    @Override
    public String toString() {
        return numerator + "/" + denominator;
    }
}
