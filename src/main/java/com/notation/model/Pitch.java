package com.notation.model;

import java.util.Objects;

public class Pitch {

    public enum NoteName {
        C, D, E, F, G, A, B;

        public int diatonicIndex() {
            return ordinal();
        }
    }

    private final NoteName name;
    private final int octave;
    private final Accidental accidental;

    public Pitch(NoteName name, int octave) {
        this(name, octave, Accidental.NONE);
    }

    public Pitch(NoteName name, int octave, Accidental accidental) {
        this.name = name;
        this.octave = octave;
        this.accidental = accidental;
    }

    public NoteName getName() {
        return name;
    }

    public int getOctave() {
        return octave;
    }

    public Accidental getAccidental() {
        return accidental;
    }

    public Pitch withAccidental(Accidental acc) {
        return new Pitch(name, octave, acc);
    }

    /**
     * Returns the staff position relative to treble clef.
     * 0 = middle C (C4, one ledger line below staff)
     * Positive = higher, Negative = lower
     * Each increment is one staff half-space (line or space).
     *
     * Treble clef staff lines (bottom to top): E4=2, G4=4, B4=6, D5=8, F5=10
     */
    public int staffPosition() {
        int octaveBase = (octave - 4) * 7;
        return octaveBase + name.diatonicIndex();
    }

    /**
     * Returns the number of half-spaces from the top line of the treble clef staff.
     * Top line F5 = staffPosition 10.
     * halfSpacesFromTop = 10 - staffPosition
     */
    public int halfSpacesFromTop() {
        return 10 - staffPosition();
    }

    /**
     * Returns true if this note needs ledger lines in treble clef.
     * Staff spans E4 (pos 2) to F5 (pos 10).
     */
    public boolean needsLedgerLines() {
        int pos = staffPosition();
        return pos <= 0 || pos >= 12;
    }

    /**
     * Returns the number of ledger lines needed.
     * Positive = below staff, negative would mean above (use abs).
     */
    public int ledgerLineCount() {
        int pos = staffPosition();
        if (pos <= 0) {
            // Below staff: C4=0 needs 1, A3=-2 needs 2, etc.
            return (2 - pos) / 2;
        } else if (pos >= 12) {
            // Above staff: A5=12 needs 1, C6=14 needs 2, etc.
            return (pos - 10) / 2;
        }
        return 0;
    }

    public boolean isAboveStaff() {
        return staffPosition() >= 12;
    }

    public boolean isBelowStaff() {
        return staffPosition() <= 0;
    }

    public int midiNumber() {
        int[] semitones = {0, 2, 4, 5, 7, 9, 11};
        int midi = (octave + 1) * 12 + semitones[name.ordinal()];
        if (accidental == Accidental.SHARP) midi++;
        else if (accidental == Accidental.FLAT) midi--;
        return midi;
    }

    /**
     * Creates a Pitch from a half-spaces-from-top value (treble clef).
     * 0 = F5 (top line), 8 = E4 (bottom line)
     */
    public static Pitch fromHalfSpacesFromTop(int halfSpaces, Accidental accidental) {
        int staffPos = 10 - halfSpaces;
        int octave = 4 + staffPos / 7;
        int noteIndex = staffPos % 7;
        if (noteIndex < 0) {
            noteIndex += 7;
            octave--;
        }
        NoteName noteName = NoteName.values()[noteIndex];
        return new Pitch(noteName, octave, accidental);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Pitch p)) return false;
        return octave == p.octave && name == p.name && accidental == p.accidental;
    }

    public boolean samePitch(Pitch other) {
        return midiNumber() == other.midiNumber();
    }

    @Override
    public int hashCode() {
        return Objects.hash(name, octave, accidental);
    }

    @Override
    public String toString() {
        String acc = accidental == Accidental.NONE ? "" : accidental.getUnicodeSymbol();
        return name.name() + acc + octave;
    }
}
