package com.notation.model;

/**
 * Maps staff positions to General MIDI percussion sounds and notehead types.
 * Uses standard drum notation conventions on a 5-line staff.
 *
 * Staff positions (staffPosition system: C4=0, each diatonic step = +1):
 *   Above staff: Crash cymbal (A5=13), Ride cymbal (G5=12)
 *   Top line:    Hi-hat (F5=11)
 *   4th line:    High tom (E5=10)
 *   3rd line:    Snare drum (D5=9) — also rim shot
 *   2nd line:    Mid tom (C5=7)
 *   Bottom space: Floor tom (B4=6)
 *   Bottom line: Bass drum (A4=5)
 *   Below staff: Kick drum (G4=4)
 */
public final class DrumMap {

    public enum NoteheadType {
        NORMAL,    // Standard filled/open notehead for drums (snare, toms, bass)
        X,         // X notehead for cymbals (hi-hat, crash, ride)
        X_CIRCLE,  // X with circle notehead for open hi-hat
        DIAMOND    // Diamond notehead for bell/ride bell
    }

    public record DrumVoice(String name, int midiNote, NoteheadType notehead) {}

    // GM Percussion note numbers (channel 10)
    private static final int BASS_DRUM = 36;
    private static final int SNARE = 38;
    private static final int FLOOR_TOM = 43;
    private static final int MID_TOM = 47;
    private static final int HIGH_TOM = 50;
    private static final int CRASH = 49;
    private static final int RIDE = 51;
    private static final int CLOSED_HI_HAT = 42;
    private static final int OPEN_HI_HAT = 46;
    private static final int RIDE_BELL = 53;

    /** Returns the drum voice for a given staff position, or null if unmapped. */
    public static DrumVoice getVoice(int staffPosition) {
        return switch (staffPosition) {
            case 13 -> new DrumVoice("Crash", CRASH, NoteheadType.X);
            case 12 -> new DrumVoice("Ride", RIDE, NoteheadType.X);
            case 11 -> new DrumVoice("Hi-Hat", CLOSED_HI_HAT, NoteheadType.X);
            case 10 -> new DrumVoice("High Tom", HIGH_TOM, NoteheadType.NORMAL);
            case 9  -> new DrumVoice("Snare", SNARE, NoteheadType.NORMAL);
            case 8  -> new DrumVoice("Mid Tom", MID_TOM, NoteheadType.NORMAL);
            case 7  -> new DrumVoice("Mid Tom Low", MID_TOM - 2, NoteheadType.NORMAL);
            case 6  -> new DrumVoice("Floor Tom", FLOOR_TOM, NoteheadType.NORMAL);
            case 5  -> new DrumVoice("Bass Drum", BASS_DRUM, NoteheadType.NORMAL);
            case 4  -> new DrumVoice("Kick", BASS_DRUM, NoteheadType.NORMAL);
            default -> {
                // For unmapped positions, default to snare with normal notehead
                if (staffPosition >= 3 && staffPosition <= 14) {
                    yield new DrumVoice("Percussion", SNARE, NoteheadType.NORMAL);
                }
                yield null;
            }
        };
    }

    /**
     * Returns all available voice variants for a given staff position.
     * The first variant is the default. Users can cycle through these.
     */
    public static DrumVoice[] getVoiceVariants(int staffPosition) {
        return switch (staffPosition) {
            case 13 -> new DrumVoice[]{
                new DrumVoice("Crash", CRASH, NoteheadType.X)
            };
            case 12 -> new DrumVoice[]{
                new DrumVoice("Ride", RIDE, NoteheadType.X),
                new DrumVoice("Ride Bell", RIDE_BELL, NoteheadType.DIAMOND)
            };
            case 11 -> new DrumVoice[]{
                new DrumVoice("Hi-Hat (Closed)", CLOSED_HI_HAT, NoteheadType.X),
                new DrumVoice("Hi-Hat (Open)", OPEN_HI_HAT, NoteheadType.X_CIRCLE)
            };
            case 9 -> new DrumVoice[]{
                new DrumVoice("Snare", SNARE, NoteheadType.NORMAL),
                new DrumVoice("Cross-Stick", 37, NoteheadType.X)
            };
            default -> getVoice(staffPosition) != null
                ? new DrumVoice[]{ getVoice(staffPosition) }
                : new DrumVoice[]{ new DrumVoice("Percussion", SNARE, NoteheadType.NORMAL) };
        };
    }

    /** Returns the voice for a given position and voice variant index. */
    public static DrumVoice getVoiceAtIndex(int staffPosition, int voiceIndex) {
        DrumVoice[] variants = getVoiceVariants(staffPosition);
        int idx = Math.max(0, Math.min(voiceIndex, variants.length - 1));
        return variants[idx];
    }

    /** Returns how many voice variants exist for a position. */
    public static int getVariantCount(int staffPosition) {
        return getVoiceVariants(staffPosition).length;
    }

    /** Returns the MIDI note number for a staff position (defaults to snare). */
    public static int getMidiNote(int staffPosition) {
        DrumVoice voice = getVoice(staffPosition);
        return voice != null ? voice.midiNote() : SNARE;
    }

    /** Returns the MIDI note number using the drum voice variant index. */
    public static int getMidiNote(int staffPosition, int voiceIndex) {
        return getVoiceAtIndex(staffPosition, voiceIndex).midiNote();
    }

    /** Returns the notehead type for a staff position. */
    public static NoteheadType getNoteheadType(int staffPosition) {
        DrumVoice voice = getVoice(staffPosition);
        return voice != null ? voice.notehead() : NoteheadType.NORMAL;
    }
}
