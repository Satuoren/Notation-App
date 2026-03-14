package com.notation.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * A tablature note representing one or more fret positions on guitar strings.
 * Supports single notes and chords (multiple strings at the same beat).
 * String numbering: 1 = high E (thinnest), 6 = low E (thickest).
 * Standard tuning: E2, A2, D3, G3, B3, E4.
 */
public final class TabNote implements NoteOrRest {

    // Default open string MIDI numbers for standard tuning (index 0 = string 1 = high E)
    public static final int[] DEFAULT_TUNING = {64, 59, 55, 50, 45, 40};

    public record StringFret(int string, int fret) {
        public StringFret {
            string = Math.max(1, Math.min(8, string));
            fret = Math.max(0, Math.min(24, fret));
        }
    }

    private final List<StringFret> entries;
    private final Duration duration;
    private boolean triplet;
    private boolean dotted;
    private boolean tiedToNext;
    private boolean tiedFromPrevious;

    /** Single-note constructor. */
    public TabNote(int string, int fret, Duration duration) {
        this.entries = new ArrayList<>();
        this.entries.add(new StringFret(string, fret));
        this.duration = duration;
    }

    /** Multi-entry constructor. */
    public TabNote(List<StringFret> entries, Duration duration) {
        this.entries = new ArrayList<>(entries);
        this.entries.sort((a, b) -> Integer.compare(a.string(), b.string()));
        this.duration = duration;
    }

    /** Returns the first (or only) string. */
    public int getString() {
        return entries.get(0).string();
    }

    /** Returns the first (or only) fret. */
    public int getFret() {
        return entries.get(0).fret();
    }

    /** Sets the fret of the first (or only) entry. */
    public void setFret(int fret) {
        fret = Math.max(0, Math.min(24, fret));
        entries.set(0, new StringFret(entries.get(0).string(), fret));
    }

    /** Sets the fret for a specific string. */
    public void setFretForString(int string, int fret) {
        fret = Math.max(0, Math.min(24, fret));
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).string() == string) {
                entries.set(i, new StringFret(string, fret));
                return;
            }
        }
    }

    public List<StringFret> getEntries() {
        return Collections.unmodifiableList(entries);
    }

    public int entryCount() {
        return entries.size();
    }

    /** Adds a string/fret entry. If the string already exists, updates its fret. */
    public void addEntry(int string, int fret) {
        for (int i = 0; i < entries.size(); i++) {
            if (entries.get(i).string() == string) {
                entries.set(i, new StringFret(string, fret));
                return;
            }
        }
        entries.add(new StringFret(string, fret));
        entries.sort((a, b) -> Integer.compare(a.string(), b.string()));
    }

    /** Returns true if this tab note has an entry on the given string. */
    public boolean hasString(int string) {
        for (StringFret e : entries) {
            if (e.string() == string) return true;
        }
        return false;
    }

    /** Returns the fret for a given string, or -1 if not present. */
    public int fretForString(int string) {
        for (StringFret e : entries) {
            if (e.string() == string) return e.fret();
        }
        return -1;
    }

    /** Returns MIDI number for the first entry using default tuning. */
    public int midiNumber() {
        return midiNumber(DEFAULT_TUNING);
    }

    /** Returns MIDI number for the first entry using given tuning. */
    public int midiNumber(int[] tuning) {
        StringFret sf = entries.get(0);
        int idx = sf.string() - 1;
        if (idx >= tuning.length) return 60; // fallback
        return tuning[idx] + sf.fret();
    }

    /** Returns all MIDI numbers using default tuning. */
    public List<Integer> midiNumbers() {
        return midiNumbers(DEFAULT_TUNING);
    }

    /** Returns all MIDI numbers using given tuning. */
    public List<Integer> midiNumbers(int[] tuning) {
        List<Integer> result = new ArrayList<>();
        for (StringFret e : entries) {
            int idx = e.string() - 1;
            if (idx < tuning.length) {
                result.add(tuning[idx] + e.fret());
            }
        }
        return result;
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

    @Override
    public String toString() {
        String t = triplet ? " (triplet)" : "";
        if (entries.size() == 1) {
            StringFret sf = entries.get(0);
            return "Tab S" + sf.string() + " F" + sf.fret() + " " + duration.getDisplayName() + t;
        }
        StringBuilder sb = new StringBuilder("Tab[");
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) sb.append(",");
            sb.append("S").append(entries.get(i).string()).append("F").append(entries.get(i).fret());
        }
        sb.append("] ").append(duration.getDisplayName()).append(t);
        return sb.toString();
    }
}
