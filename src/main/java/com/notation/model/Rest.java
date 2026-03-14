package com.notation.model;

public final class Rest implements NoteOrRest {

    private final Duration duration;
    private boolean triplet;
    private boolean dotted;

    public Rest(Duration duration) {
        this.duration = duration;
    }

    @Override
    public Duration getDuration() {
        return duration;
    }

    @Override
    public double getBeats() {
        double beats = duration.getBeats();
        if (dotted) beats *= 1.5;
        if (triplet) beats = beats * 2.0 / 3.0;
        return beats;
    }

    public boolean isTriplet() {
        return triplet;
    }

    public void setTriplet(boolean triplet) {
        this.triplet = triplet;
    }

    public boolean isDotted() {
        return dotted;
    }

    public void setDotted(boolean dotted) {
        this.dotted = dotted;
    }

    @Override
    public String toString() {
        String t = triplet ? " (triplet)" : "";
        return "Rest " + duration.getDisplayName() + t;
    }
}
