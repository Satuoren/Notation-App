package com.notation.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Score {

    private final List<Staff> staves;
    private int tempo = 100;

    public Score() {
        this.staves = new ArrayList<>();
    }

    public int getTempo() {
        return tempo;
    }

    public void setTempo(int tempo) {
        this.tempo = tempo;
    }

    public void addStaff(Staff.ClefType clef, TimeSignature timeSignature) {
        Staff staff = new Staff(clef, timeSignature);
        staff.addMeasure();
        staves.add(staff);
    }

    /**
     * Add a staff with instrument name. Matches measure count of existing staves.
     */
    public Staff addInstrumentStaff(Staff.ClefType clef, TimeSignature timeSignature, String instrumentName) {
        Staff staff = new Staff(clef, timeSignature);
        staff.setInstrumentName(instrumentName);
        // Match the measure count of the first staff
        int targetMeasures = staves.isEmpty() ? 1 : staves.get(0).measureCount();
        for (int i = 0; i < targetMeasures; i++) {
            staff.addMeasure();
        }
        staves.add(staff);
        return staff;
    }

    /**
     * Add a piano left hand staff immediately after the given staff index.
     */
    public Staff addPianoLeftHand(int afterStaffIndex, TimeSignature timeSignature) {
        Staff lhStaff = new Staff(Staff.ClefType.BASS, timeSignature);
        lhStaff.setInstrumentName("Piano L.H.");
        int targetMeasures = staves.isEmpty() ? 1 : staves.get(0).measureCount();
        for (int i = 0; i < targetMeasures; i++) {
            lhStaff.addMeasure();
        }
        // Insert right after the specified staff
        int insertIndex = Math.min(afterStaffIndex + 1, staves.size());
        staves.add(insertIndex, lhStaff);
        return lhStaff;
    }

    /**
     * Add a measure to ALL staves at once.
     */
    public void addMeasureToAll() {
        for (Staff staff : staves) {
            staff.addMeasure();
        }
    }

    public Staff getPrimaryStaff() {
        return staves.get(0);
    }

    public Staff getStaff(int index) {
        return staves.get(index);
    }

    public int staffCount() {
        return staves.size();
    }

    public int indexOf(Staff staff) {
        return staves.indexOf(staff);
    }

    /**
     * Add a pre-constructed Staff directly (used by file loading).
     */
    public void addStaffDirect(Staff staff) {
        staves.add(staff);
    }

    /**
     * Remove a staff by index. Must have at least 1 staff remaining.
     */
    public void removeStaff(int index) {
        if (staves.size() > 1 && index >= 0 && index < staves.size()) {
            staves.remove(index);
        }
    }

    /**
     * Replace this score's contents with another score's data.
     * Used for loading files without changing the Score reference.
     */
    public void replaceFrom(Score other) {
        staves.clear();
        staves.addAll(other.staves);
        this.tempo = other.tempo;
    }

    public List<Staff> getStaves() {
        return Collections.unmodifiableList(staves);
    }
}
