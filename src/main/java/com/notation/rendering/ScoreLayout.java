package com.notation.rendering;

import com.notation.model.*;

import java.util.ArrayList;
import java.util.List;

public class ScoreLayout {

    public record NoteLayout(
            double x, double y,
            NoteOrRest element,
            int staffIndex, int measureIndex, int elementIndex,
            double beatPosition,
            boolean isAutoRest
    ) {
        /** Backward-compatible constructor for single-staff usage */
        public NoteLayout(double x, double y, NoteOrRest element,
                          int measureIndex, int elementIndex,
                          double beatPosition, boolean isAutoRest) {
            this(x, y, element, 0, measureIndex, elementIndex, beatPosition, isAutoRest);
        }
    }

    public record MeasureLayout(
            double x, double width,
            int measureIndex
    ) {}

    public record StaffLayout(
            int staffIndex,
            double staffTop,
            Staff staff
    ) {}

    /** Position of a clickable "add L.H." button for a piano staff */
    public record AddLHButton(
            int staffIndex,
            double x, double y,
            double width, double height
    ) {}

    /** A brace group connecting two staves (e.g., piano R.H. + L.H.) */
    public record BraceGroup(
            int topStaffIndex,
            int bottomStaffIndex,
            double x,
            double topY,
            double bottomY
    ) {}

    /** Clickable instrument name label */
    public record InstrumentLabel(
            int staffIndex,
            double x, double y,
            double width, double height,
            String name
    ) {}

    /** Vertical spacing between staves */
    private static final int STAFF_VERTICAL_GAP = 80;

    private final List<MeasureLayout> measureLayouts = new ArrayList<>();
    private final List<NoteLayout> noteLayouts = new ArrayList<>();
    private final List<StaffLayout> staffLayouts = new ArrayList<>();
    private final List<AddLHButton> addLHButtons = new ArrayList<>();
    private final List<InstrumentLabel> instrumentLabels = new ArrayList<>();
    private final List<BraceGroup> braceGroups = new ArrayList<>();
    private int totalWidth;
    private int totalHeight;
    private double staffTop; // Top of the first staff (backward compat)

    public void compute(Score score, RenderContext ctx) {
        measureLayouts.clear();
        noteLayouts.clear();
        staffLayouts.clear();
        addLHButtons.clear();
        instrumentLabels.clear();
        braceGroups.clear();

        List<Staff> staves = score.getStaves();
        if (staves.isEmpty()) return;

        // Use the first staff for measure layout (all staves share same measure widths)
        Staff primaryStaff = staves.get(0);
        staffTop = RenderContext.STAFF_TOP_MARGIN;

        double leftMargin = RenderContext.getStaffLeftMargin(primaryStaff.getKeySignature());
        double currentX = leftMargin;

        // First pass: compute measure widths based on all staves
        for (int mi = 0; mi < primaryStaff.measureCount(); mi++) {
            double maxMeasureWidth = RenderContext.MEASURE_MIN_WIDTH;

            for (Staff staff : staves) {
                if (mi >= staff.measureCount()) continue;
                Measure measure = staff.getMeasure(mi);
                List<NoteOrRest> displayElements = buildDisplayElements(measure);
                double w = computeMeasureWidth(displayElements);
                maxMeasureWidth = Math.max(maxMeasureWidth, w);
            }

            measureLayouts.add(new MeasureLayout(currentX, maxMeasureWidth, mi));
            currentX += maxMeasureWidth;
        }

        // Second pass: compute note layouts for each staff
        // Compute cumulative Y offset accounting for different staff heights (tab = 5 spaces, standard = 4)
        double cumulativeY = staffTop;
        for (int si = 0; si < staves.size(); si++) {
            Staff staff = staves.get(si);
            double thisStaffTop = cumulativeY;
            int staffHeight = staff.isTablature() ? RenderContext.STAFF_SPACING * (staff.getStringCount() - 1) : RenderContext.STAFF_HEIGHT;
            cumulativeY += staffHeight + STAFF_VERTICAL_GAP;
            staffLayouts.add(new StaffLayout(si, thisStaffTop, staff));

            for (int mi = 0; mi < staff.measureCount(); mi++) {
                if (mi >= measureLayouts.size()) break;
                MeasureLayout ml = measureLayouts.get(mi);
                Measure measure = staff.getMeasure(mi);

                List<NoteOrRest> userElements = measure.getElements();
                List<NoteOrRest> displayElements = new ArrayList<>(userElements);
                List<Boolean> isAutoFlags = new ArrayList<>();
                for (int i = 0; i < userElements.size(); i++) {
                    isAutoFlags.add(false);
                }

                double remaining = measure.remainingBeats();
                if (userElements.isEmpty()) {
                    displayElements.add(new Rest(Duration.WHOLE));
                    isAutoFlags.add(true);
                } else if (remaining > 0.001) {
                    List<Rest> fillRests = RestFiller.fillBeats(remaining);
                    for (Rest r : fillRests) {
                        displayElements.add(r);
                        isAutoFlags.add(true);
                    }
                }

                double measureWidth = ml.width();
                double noteAreaWidth = measureWidth - 30;
                double noteStartX = ml.x() + 20;

                if (displayElements.size() == 1) {
                    NoteOrRest element = displayElements.get(0);
                    double noteX = ml.x() + measureWidth / 2.0 - RenderContext.NOTEHEAD_WIDTH / 2.0;
                    double noteY = computeNoteY(element, thisStaffTop, staff);
                    int ei = isAutoFlags.get(0) ? -1 : 0;
                    noteLayouts.add(new NoteLayout(noteX, noteY, element, si, mi, ei, 0, isAutoFlags.get(0)));
                } else {
                    double totalBeats = measure.getTimeSignature().totalBeats();
                    double[] beatPositions = new double[displayElements.size()];
                    double cumBeat = 0;
                    for (int i = 0; i < displayElements.size(); i++) {
                        beatPositions[i] = cumBeat;
                        cumBeat += displayElements.get(i).getBeats();
                    }

                    double[] xPositions = new double[displayElements.size()];
                    for (int i = 0; i < displayElements.size(); i++) {
                        xPositions[i] = noteStartX + (beatPositions[i] / totalBeats) * noteAreaWidth;
                    }

                    for (int i = 1; i < xPositions.length; i++) {
                        double gap = xPositions[i] - xPositions[i - 1];
                        if (gap < RenderContext.MIN_NOTE_GAP) {
                            xPositions[i] = xPositions[i - 1] + RenderContext.MIN_NOTE_GAP;
                        }
                    }

                    // Check if we need to expand measure
                    double lastX = xPositions[xPositions.length - 1];
                    double neededWidth = lastX - ml.x() + RenderContext.MIN_NOTE_GAP + 10;
                    if (neededWidth > measureWidth) {
                        measureWidth = neededWidth;
                        measureLayouts.set(mi, new MeasureLayout(ml.x(), measureWidth, mi));
                    }

                    for (int i = 0; i < displayElements.size(); i++) {
                        NoteOrRest element = displayElements.get(i);
                        double noteY = computeNoteY(element, thisStaffTop, staff);
                        boolean isAuto = isAutoFlags.get(i);
                        int ei = isAuto ? -(i + 1) : i;
                        noteLayouts.add(new NoteLayout(xPositions[i], noteY, element, si, mi, ei,
                                beatPositions[i], isAuto));
                    }
                }
            }
        }

        // Compute "Add L.H." button positions for piano staves
        for (int si = 0; si < staves.size(); si++) {
            Staff lhStaff = staves.get(si);
            String name = lhStaff.getInstrumentName();
            if (name != null && name.contains("Piano") && name.contains("R.H.")) {
                boolean hasLH = (si + 1 < staves.size() &&
                        staves.get(si + 1).getInstrumentName() != null &&
                        staves.get(si + 1).getInstrumentName().contains("Piano L.H."));
                if (!hasLH) {
                    double thisStaffTop2 = getStaffTop(si);
                    int staffH = lhStaff.isTablature() ? RenderContext.STAFF_SPACING * 5 : RenderContext.STAFF_HEIGHT;
                    double btnX = RenderContext.STAFF_START_X + 2;
                    double btnY = thisStaffTop2 + staffH + 4;
                    addLHButtons.add(new AddLHButton(si, btnX, btnY, 50, 16));
                }
            }
        }

        // Compute instrument label positions (to the left of each staff, vertically centered)
        for (int si = 0; si < staves.size(); si++) {
            Staff labelStaff = staves.get(si);
            String name = labelStaff.getInstrumentName();
            if (name != null && !name.isEmpty()) {
                double thisStaffTop2 = getStaffTop(si);
                int staffH = labelStaff.isTablature() ? RenderContext.STAFF_SPACING * 5 : RenderContext.STAFF_HEIGHT;
                double labelWidth = 70;
                double labelHeight = 14;
                double labelX = RenderContext.STAFF_START_X - labelWidth - 6;
                if (labelX < 0) labelX = 0;
                double labelY = thisStaffTop2 + (staffH - labelHeight) / 2.0;
                instrumentLabels.add(new InstrumentLabel(si, labelX, labelY, labelWidth, labelHeight, name));
            }
        }

        // Compute brace groups for piano (R.H. + L.H. pairs)
        for (int si = 0; si < staves.size() - 1; si++) {
            Staff thisStaff = staves.get(si);
            Staff nextStaff = staves.get(si + 1);
            String thisName = thisStaff.getInstrumentName();
            String nextName = nextStaff.getInstrumentName();
            if (thisName != null && nextName != null
                    && thisName.contains("Piano") && thisName.contains("R.H.")
                    && nextName.contains("Piano") && nextName.contains("L.H.")) {
                double topStaffTop2 = getStaffTop(si);
                double bottomStaffTop2 = getStaffTop(si + 1);
                double braceX = RenderContext.STAFF_START_X - 5;
                double braceTopY = topStaffTop2;
                int bottomH = nextStaff.isTablature() ? RenderContext.STAFF_SPACING * 5 : RenderContext.STAFF_HEIGHT;
                double braceBottomY = bottomStaffTop2 + bottomH;
                braceGroups.add(new BraceGroup(si, si + 1, braceX, braceTopY, braceBottomY));
            }
        }

        totalWidth = (int) currentX + 40;
        totalHeight = (int) cumulativeY + 40;
    }

    private List<NoteOrRest> buildDisplayElements(Measure measure) {
        List<NoteOrRest> userElements = measure.getElements();
        List<NoteOrRest> displayElements = new ArrayList<>(userElements);
        double remaining = measure.remainingBeats();
        if (userElements.isEmpty()) {
            displayElements.add(new Rest(Duration.WHOLE));
        } else if (remaining > 0.001) {
            displayElements.addAll(RestFiller.fillBeats(remaining));
        }
        return displayElements;
    }

    private double computeNoteY(NoteOrRest element, double localStaffTop, Staff staff) {
        if (element instanceof Note note) {
            return RenderContext.staffPositionToY(note.getPitch().staffPosition(), localStaffTop);
        }
        if (element instanceof Chord chord) {
            // Use the average Y of all pitches for layout positioning
            double sum = 0;
            for (Pitch p : chord.getPitches()) {
                sum += RenderContext.staffPositionToY(p.staffPosition(), localStaffTop);
            }
            return sum / chord.pitchCount();
        }
        if (element instanceof TabNote tabNote) {
            // Tab note Y is determined by string number (1-6)
            // String 1 = top line, String 6 = bottom line
            return localStaffTop + (tabNote.getString() - 1) * RenderContext.STAFF_SPACING;
        }
        // Rest — for tab staves, center vertically
        if (staff != null && staff.isTablature()) {
            return localStaffTop + RenderContext.STAFF_SPACING * (staff.getStringCount() - 1) / 2.0;
        }
        return localStaffTop + RenderContext.STAFF_HEIGHT / 2.0;
    }

    /** Backward-compatible version for non-staff-aware callers */
    private double computeNoteY(NoteOrRest element, double localStaffTop) {
        return computeNoteY(element, localStaffTop, null);
    }

    private double computeMeasureWidth(List<NoteOrRest> displayElements) {
        if (displayElements.isEmpty()) {
            return RenderContext.MEASURE_MIN_WIDTH;
        }

        double minWidth = displayElements.size() * RenderContext.MIN_NOTE_GAP + 40;
        double proportionalWidth = 0;
        for (NoteOrRest e : displayElements) {
            proportionalWidth += Math.max(e.getBeats() * RenderContext.NOTE_SPACING, RenderContext.MIN_NOTE_GAP);
        }
        proportionalWidth += 40;

        return Math.max(Math.max(minWidth, proportionalWidth), RenderContext.MEASURE_MIN_WIDTH);
    }

    public List<MeasureLayout> getMeasureLayouts() {
        return measureLayouts;
    }

    public List<NoteLayout> getNoteLayouts() {
        return noteLayouts;
    }

    public List<StaffLayout> getStaffLayouts() {
        return staffLayouts;
    }

    public List<AddLHButton> getAddLHButtons() {
        return addLHButtons;
    }

    public List<InstrumentLabel> getInstrumentLabels() {
        return instrumentLabels;
    }

    public List<BraceGroup> getBraceGroups() {
        return braceGroups;
    }

    /**
     * Get all note layouts for a specific measure across all staves (backward compat).
     */
    public List<NoteLayout> getNoteLayoutsForMeasure(int measureIndex) {
        return noteLayouts.stream()
                .filter(nl -> nl.measureIndex() == measureIndex && nl.staffIndex() == 0)
                .toList();
    }

    /**
     * Get all note layouts for a specific staff and measure.
     */
    public List<NoteLayout> getNoteLayoutsForStaffMeasure(int staffIndex, int measureIndex) {
        return noteLayouts.stream()
                .filter(nl -> nl.staffIndex() == staffIndex && nl.measureIndex() == measureIndex)
                .toList();
    }

    /**
     * Get all note layouts for a specific staff.
     */
    public List<NoteLayout> getNoteLayoutsForStaff(int staffIndex) {
        return noteLayouts.stream()
                .filter(nl -> nl.staffIndex() == staffIndex)
                .toList();
    }

    public int getTotalWidth() {
        return totalWidth;
    }

    public int getTotalHeight() {
        return totalHeight;
    }

    public double getStaffTop() {
        return staffTop;
    }

    /**
     * Get the staff top Y for a given staff index.
     */
    public double getStaffTop(int staffIndex) {
        for (StaffLayout sl : staffLayouts) {
            if (sl.staffIndex() == staffIndex) return sl.staffTop();
        }
        return staffTop;
    }

    /**
     * Finds which measure index a given X coordinate falls within.
     */
    public int findMeasureAtX(double x) {
        for (MeasureLayout ml : measureLayouts) {
            if (x >= ml.x() && x < ml.x() + ml.width()) {
                return ml.measureIndex();
            }
        }
        return -1;
    }

    /**
     * Finds which staff index a given Y coordinate falls within.
     * Returns -1 if outside all staves.
     */
    public int findStaffAtY(double y) {
        double bestDist = Double.MAX_VALUE;
        int bestIndex = -1;
        for (StaffLayout sl : staffLayouts) {
            double top = sl.staffTop() - RenderContext.STAFF_SPACING * 4;
            double bottom = sl.staffTop() + RenderContext.STAFF_HEIGHT + RenderContext.STAFF_SPACING * 4;
            if (y >= top && y <= bottom) {
                double dist = Math.abs(y - (sl.staffTop() + RenderContext.STAFF_HEIGHT / 2.0));
                if (dist < bestDist) {
                    bestDist = dist;
                    bestIndex = sl.staffIndex();
                }
            }
        }
        return bestIndex;
    }

    /**
     * Returns the beat position within a measure for a given X coordinate.
     */
    public double findBeatAtX(double x, int measureIndex) {
        if (measureIndex < 0 || measureIndex >= measureLayouts.size()) return 0;
        MeasureLayout ml = measureLayouts.get(measureIndex);
        double noteAreaWidth = ml.width() - 30;
        double relativeX = x - ml.x() - 20;
        double pixelsPerBeat = noteAreaWidth / 4.0;
        return Math.max(0, relativeX / pixelsPerBeat);
    }
}
