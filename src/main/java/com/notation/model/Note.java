package com.notation.model;

public final class Note implements NoteOrRest {

    private final Pitch pitch;
    private final Duration duration;
    private boolean tiedToNext;
    private boolean tiedFromPrevious;
    private boolean triplet;
    private boolean dotted;
    private int drumVoiceIndex = 0; // Index into DrumMap voice variants for percussion staves

    public Note(Pitch pitch, Duration duration) {
        this.pitch = pitch;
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

    public Pitch getPitch() {
        return pitch;
    }

    public boolean isTiedToNext() {
        return tiedToNext;
    }

    public void setTiedToNext(boolean tiedToNext) {
        this.tiedToNext = tiedToNext;
    }

    public boolean isTiedFromPrevious() {
        return tiedFromPrevious;
    }

    public void setTiedFromPrevious(boolean tiedFromPrevious) {
        this.tiedFromPrevious = tiedFromPrevious;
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

    public int getDrumVoiceIndex() {
        return drumVoiceIndex;
    }

    public void setDrumVoiceIndex(int index) {
        this.drumVoiceIndex = Math.max(0, index);
    }

    public enum StemDirection { UP, DOWN }

    public StemDirection stemDirection() {
        return pitch.staffPosition() < 6 ? StemDirection.UP : StemDirection.DOWN;
    }

    @Override
    public String toString() {
        String t = triplet ? " (triplet)" : "";
        return pitch.toString() + " " + duration.getDisplayName() + t;
    }
}
