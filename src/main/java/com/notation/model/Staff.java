package com.notation.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Staff {

    public enum ClefType {
        TREBLE('\uE050', "Treble"),
        BASS('\uE062', "Bass"),
        ALTO('\uE05C', "Alto"),
        PERCUSSION('\uE069', "Percussion");

        private final char glyph;
        private final String displayName;

        ClefType(char glyph, String displayName) {
            this.glyph = glyph;
            this.displayName = displayName;
        }

        public char getGlyph() {
            return glyph;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    private final ClefType clef;
    private TimeSignature timeSignature;
    private final List<Measure> measures;
    private KeySignature keySignature;
    private String instrumentName;
    private boolean tablature;
    private int stringCount = 6;
    private int[] tuning = TabNote.DEFAULT_TUNING.clone();
    private int capo = 0;

    public Staff(ClefType clef, TimeSignature timeSignature) {
        this(clef, timeSignature, KeySignature.C_MAJOR);
    }

    public Staff(ClefType clef, TimeSignature timeSignature, KeySignature keySignature) {
        this.clef = clef;
        this.timeSignature = timeSignature;
        this.keySignature = keySignature;
        this.measures = new ArrayList<>();
        this.instrumentName = "";
    }

    public void setTimeSignature(TimeSignature ts) {
        this.timeSignature = ts;
        for (Measure m : measures) {
            m.setTimeSignature(ts);
        }
    }

    public String getInstrumentName() {
        return instrumentName;
    }

    public void setInstrumentName(String instrumentName) {
        this.instrumentName = instrumentName;
    }

    public boolean isTablature() {
        return tablature;
    }

    public void setTablature(boolean tablature) {
        this.tablature = tablature;
    }

    public int getStringCount() {
        return stringCount;
    }

    public void setStringCount(int count) {
        this.stringCount = Math.max(4, Math.min(8, count));
    }

    public int[] getTuning() {
        return tuning;
    }

    public void setTuning(int[] tuning) {
        if (tuning != null && tuning.length >= 4) {
            this.tuning = tuning.clone();
        }
    }

    /** Sets the open-string MIDI number for a specific string (1-based). */
    public void setStringTuning(int string, int midiNumber) {
        if (string >= 1 && string <= tuning.length) {
            tuning[string - 1] = midiNumber;
        }
    }

    public int getCapo() {
        return capo;
    }

    public void setCapo(int capo) {
        this.capo = Math.max(0, Math.min(12, capo));
    }

    public ClefType getClef() {
        return clef;
    }

    public TimeSignature getTimeSignature() {
        return timeSignature;
    }

    public KeySignature getKeySignature() {
        return keySignature;
    }

    public void setKeySignature(KeySignature keySignature) {
        this.keySignature = keySignature;
    }

    public List<Measure> getMeasures() {
        return Collections.unmodifiableList(measures);
    }

    public Measure getMeasure(int index) {
        return measures.get(index);
    }

    public int measureCount() {
        return measures.size();
    }

    public void addMeasure() {
        Measure m = new Measure(timeSignature);
        measures.add(m);
    }

    public Note findLastNote() {
        for (int i = measures.size() - 1; i >= 0; i--) {
            List<NoteOrRest> elements = measures.get(i).getElements();
            for (int j = elements.size() - 1; j >= 0; j--) {
                if (elements.get(j) instanceof Note note) {
                    return note;
                }
            }
        }
        return null;
    }

    public TabNote findLastTabNote() {
        for (int i = measures.size() - 1; i >= 0; i--) {
            List<NoteOrRest> elements = measures.get(i).getElements();
            for (int j = elements.size() - 1; j >= 0; j--) {
                if (elements.get(j) instanceof TabNote tabNote) {
                    return tabNote;
                }
            }
        }
        return null;
    }
}
