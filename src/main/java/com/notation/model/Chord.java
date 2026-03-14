package com.notation.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A chord: multiple pitches sounding simultaneously with the same duration.
 * Ties are per-pitch: each pitch can be independently tied to the next element.
 */
public final class Chord implements NoteOrRest {

    private final List<Pitch> pitches;
    private final Duration duration;
    // Per-pitch ties: store staff positions of tied pitches
    private final Set<Integer> tiedToNextPitches = new HashSet<>();
    private final Set<Integer> tiedFromPreviousPitches = new HashSet<>();
    // Per-pitch drum voice indices: staff position -> voice variant index
    private final Map<Integer, Integer> drumVoiceIndices = new HashMap<>();
    private boolean triplet;
    private boolean dotted;

    public Chord(List<Pitch> pitches, Duration duration) {
        this.pitches = new ArrayList<>(pitches);
        this.pitches.sort(Comparator.comparingInt(Pitch::staffPosition));
        this.duration = duration;
    }

    /**
     * Create a chord from a single note (when adding a second pitch to a note).
     */
    public static Chord fromNote(Note note) {
        Chord chord = new Chord(List.of(note.getPitch()), note.getDuration());
        chord.setTriplet(note.isTriplet());
        chord.setDotted(note.isDotted());
        if (note.isTiedToNext()) {
            chord.setTiedToNextForPitch(note.getPitch().staffPosition(), true);
        }
        if (note.isTiedFromPrevious()) {
            chord.setTiedFromPreviousForPitch(note.getPitch().staffPosition(), true);
        }
        if (note.getDrumVoiceIndex() != 0) {
            chord.setDrumVoiceIndex(note.getPitch().staffPosition(), note.getDrumVoiceIndex());
        }
        return chord;
    }

    public void addPitch(Pitch pitch) {
        // Don't add duplicate pitches
        for (Pitch p : pitches) {
            if (p.staffPosition() == pitch.staffPosition()) return;
        }
        pitches.add(pitch);
        pitches.sort(Comparator.comparingInt(Pitch::staffPosition));
    }

    public void removePitch(Pitch pitch) {
        pitches.removeIf(p -> p.staffPosition() == pitch.staffPosition());
    }

    public List<Pitch> getPitches() {
        return Collections.unmodifiableList(pitches);
    }

    public int pitchCount() {
        return pitches.size();
    }

    public boolean containsPitch(int staffPosition) {
        return pitches.stream().anyMatch(p -> p.staffPosition() == staffPosition);
    }

    /**
     * Returns the lowest pitch (for rendering purposes).
     */
    public Pitch getLowestPitch() {
        return pitches.get(0);
    }

    /**
     * Returns the highest pitch (for rendering purposes).
     */
    public Pitch getHighestPitch() {
        return pitches.get(pitches.size() - 1);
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

    /** Returns true if ANY pitch in this chord is tied to the next element. */
    public boolean isTiedToNext() {
        return !tiedToNextPitches.isEmpty();
    }

    /** Sets/clears all pitches tied to next (for backward compatibility). */
    public void setTiedToNext(boolean tiedToNext) {
        tiedToNextPitches.clear();
        if (tiedToNext) {
            for (Pitch p : pitches) tiedToNextPitches.add(p.staffPosition());
        }
    }

    /** Returns true if ANY pitch in this chord is tied from the previous element. */
    public boolean isTiedFromPrevious() {
        return !tiedFromPreviousPitches.isEmpty();
    }

    /** Sets/clears all pitches tied from previous (for backward compatibility). */
    public void setTiedFromPrevious(boolean tiedFromPrevious) {
        tiedFromPreviousPitches.clear();
        if (tiedFromPrevious) {
            for (Pitch p : pitches) tiedFromPreviousPitches.add(p.staffPosition());
        }
    }

    /** Tie a specific pitch to the next element. */
    public void setTiedToNextForPitch(int staffPosition, boolean tied) {
        if (tied) tiedToNextPitches.add(staffPosition);
        else tiedToNextPitches.remove(staffPosition);
    }

    /** Check if a specific pitch is tied to the next element. */
    public boolean isPitchTiedToNext(int staffPosition) {
        return tiedToNextPitches.contains(staffPosition);
    }

    /** Tie a specific pitch from the previous element. */
    public void setTiedFromPreviousForPitch(int staffPosition, boolean tied) {
        if (tied) tiedFromPreviousPitches.add(staffPosition);
        else tiedFromPreviousPitches.remove(staffPosition);
    }

    /** Check if a specific pitch is tied from the previous element. */
    public boolean isPitchTiedFromPrevious(int staffPosition) {
        return tiedFromPreviousPitches.contains(staffPosition);
    }

    /** Returns the set of staff positions tied to next. */
    public Set<Integer> getTiedToNextPitches() {
        return Collections.unmodifiableSet(tiedToNextPitches);
    }

    /** Returns the set of staff positions tied from previous. */
    public Set<Integer> getTiedFromPreviousPitches() {
        return Collections.unmodifiableSet(tiedFromPreviousPitches);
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

    /** Gets the drum voice index for a specific pitch (by staff position). */
    public int getDrumVoiceIndex(int staffPosition) {
        return drumVoiceIndices.getOrDefault(staffPosition, 0);
    }

    /** Sets the drum voice index for a specific pitch (by staff position). */
    public void setDrumVoiceIndex(int staffPosition, int voiceIndex) {
        if (voiceIndex == 0) {
            drumVoiceIndices.remove(staffPosition);
        } else {
            drumVoiceIndices.put(staffPosition, Math.max(0, voiceIndex));
        }
    }

    /** Returns all per-pitch drum voice indices (staff position -> voice index). */
    public Map<Integer, Integer> getDrumVoiceIndices() {
        return Collections.unmodifiableMap(drumVoiceIndices);
    }

    /**
     * Stem direction based on the average staff position of all pitches.
     */
    public Note.StemDirection stemDirection() {
        double avg = pitches.stream().mapToInt(Pitch::staffPosition).average().orElse(6);
        return avg < 6 ? Note.StemDirection.UP : Note.StemDirection.DOWN;
    }

    @Override
    public String toString() {
        String t = triplet ? " (triplet)" : "";
        return "Chord" + pitches + " " + duration.getDisplayName() + t;
    }
}
