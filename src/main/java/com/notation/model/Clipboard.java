package com.notation.model;

import java.util.ArrayList;
import java.util.List;

public class Clipboard {

    private List<NoteOrRest> contents = List.of();

    public void set(List<NoteOrRest> elements) {
        this.contents = elements.stream().map(Clipboard::copyElement).toList();
    }

    public List<NoteOrRest> get() {
        return contents.stream().map(Clipboard::copyElement).toList();
    }

    public boolean isEmpty() {
        return contents.isEmpty();
    }

    public static NoteOrRest copyElement(NoteOrRest element) {
        if (element instanceof Note note) {
            Note copy = new Note(note.getPitch(), note.getDuration());
            copy.setTiedToNext(note.isTiedToNext());
            copy.setTiedFromPrevious(note.isTiedFromPrevious());
            copy.setTriplet(note.isTriplet());
            copy.setDrumVoiceIndex(note.getDrumVoiceIndex());
            return copy;
        } else if (element instanceof Rest rest) {
            Rest copy = new Rest(rest.getDuration());
            copy.setTriplet(rest.isTriplet());
            return copy;
        } else if (element instanceof Chord chord) {
            List<Pitch> pitches = new ArrayList<>(chord.getPitches());
            Chord copy = new Chord(pitches, chord.getDuration());
            for (int sp : chord.getTiedToNextPitches()) copy.setTiedToNextForPitch(sp, true);
            for (int sp : chord.getTiedFromPreviousPitches()) copy.setTiedFromPreviousForPitch(sp, true);
            for (var entry : chord.getDrumVoiceIndices().entrySet()) {
                copy.setDrumVoiceIndex(entry.getKey(), entry.getValue());
            }
            copy.setTriplet(chord.isTriplet());
            return copy;
        } else if (element instanceof TabNote tabNote) {
            List<TabNote.StringFret> entries = new ArrayList<>(tabNote.getEntries());
            TabNote copy = new TabNote(entries, tabNote.getDuration());
            copy.setTriplet(tabNote.isTriplet());
            copy.setTiedToNext(tabNote.isTiedToNext());
            copy.setTiedFromPrevious(tabNote.isTiedFromPrevious());
            return copy;
        }
        throw new IllegalArgumentException("Unknown NoteOrRest type: " + element.getClass());
    }
}
