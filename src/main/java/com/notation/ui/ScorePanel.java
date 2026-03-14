package com.notation.ui;

import com.notation.input.ClickHandler;
import com.notation.model.*;
import com.notation.model.DrumMap;
import com.notation.playback.PlaybackEngine;
import com.notation.rendering.*;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ScorePanel extends JPanel {

    private final Score score;
    private final RenderContext ctx;
    private final ScoreRenderer renderer;
    private final ClickHandler clickHandler;
    private final NoteRenderer noteRenderer;

    private Duration selectedDuration = Duration.QUARTER;
    private Accidental selectedAccidental = Accidental.NONE;
    private boolean tieMode = false;
    private boolean restMode = false;

    // Ghost note preview
    private Pitch ghostPitch = null;
    private int ghostStaffIndex = -1;
    private int ghostMeasureIndex = -1;
    private double ghostX = -1;
    private int mouseX = -1, mouseY = -1;

    // Note selection (selectedElementIndex: >= 0 for real elements, negative for auto-rests, MIN_VALUE for none)
    private int selectedStaffIndex = -1;
    private int selectedMeasureIndex = -1;
    private int selectedElementIndex = Integer.MIN_VALUE;
    private int selectedPitchIndex = -1; // which pitch within a Chord is selected (-1 = whole chord)

    // Range selection endpoint (for shift-click multi-select within the same staff)
    private int selectionEndMeasureIndex = -1;
    private int selectionEndElementIndex = Integer.MIN_VALUE;

    // Active staff (which staff the user last interacted with)
    private int activeStaffIndex = 0;

    // Playback state
    private PlaybackEngine playbackEngine;
    private int playbackMeasureIndex = -1;
    private double playbackBeatPosition = 0;
    private boolean playbackActive = false;
    private Set<Integer> mutedStaves = new HashSet<>();
    private boolean metronomeEnabled = false;

    // Tab note editing state
    private boolean editingTabFret = false;
    private String tabFretBuffer = "";
    private int editingTabString = -1; // which string in a multi-entry TabNote is being edited

    // Callbacks
    private Runnable onScoreChanged;
    private Runnable onSelectionChanged;
    private Runnable onTempoClicked;
    private java.util.function.IntConsumer onAddPianoLH;
    private java.util.function.IntConsumer onRenameStaff;
    private java.util.function.IntConsumer onStaffSelected;

    public ScorePanel(Score score) {
        this.score = score;
        this.ctx = new RenderContext();
        this.renderer = new ScoreRenderer();
        this.clickHandler = new ClickHandler();
        this.noteRenderer = new NoteRenderer();

        setBackground(RenderContext.BACKGROUND_COLOR);
        setFocusable(true);

        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                handleClick(e.getX(), e.getY(), e.isShiftDown());
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                requestFocusInWindow();
            }
        });

        addMouseMotionListener(new MouseMotionAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                updateGhostNote(e.getX(), e.getY());
            }
        });
    }

    public void setOnScoreChanged(Runnable callback) {
        this.onScoreChanged = callback;
    }

    public void setOnSelectionChanged(Runnable callback) {
        this.onSelectionChanged = callback;
    }

    public void setOnAddPianoLH(java.util.function.IntConsumer callback) {
        this.onAddPianoLH = callback;
    }

    public void setOnRenameStaff(java.util.function.IntConsumer callback) {
        this.onRenameStaff = callback;
    }

    public void setOnTempoClicked(Runnable callback) {
        this.onTempoClicked = callback;
    }

    public void setOnStaffSelected(java.util.function.IntConsumer callback) {
        this.onStaffSelected = callback;
    }

    // ─────────────────────────────────────────────────────────
    // Playback
    // ─────────────────────────────────────────────────────────

    public void togglePlayback() {
        if (playbackActive) {
            stopPlayback();
        } else {
            startPlayback();
        }
    }

    public void setMutedStaves(Set<Integer> muted) {
        this.mutedStaves = muted != null ? muted : new HashSet<>();
    }

    public boolean isMetronomeEnabled() {
        return metronomeEnabled;
    }

    public void setMetronomeEnabled(boolean enabled) {
        this.metronomeEnabled = enabled;
    }

    private void startPlayback() {
        int startMeasure = 0;
        if (hasSelection()) {
            startMeasure = selectedMeasureIndex;
        }
        clearSelection();

        playbackEngine = new PlaybackEngine();
        playbackActive = true;
        playbackMeasureIndex = startMeasure;
        playbackBeatPosition = 0;

        PlaybackEngine.PlaybackListener listener = new PlaybackEngine.PlaybackListener() {
            @Override public void onPositionChanged(int measureIndex, double beatPosition) {
                playbackMeasureIndex = measureIndex;
                playbackBeatPosition = beatPosition;
                repaint();

                // Auto-scroll to keep playback bar visible
                ScoreLayout layout = renderer.getLayout();
                List<ScoreLayout.MeasureLayout> measures = layout.getMeasureLayouts();
                if (measureIndex >= 0 && measureIndex < measures.size()) {
                    ScoreLayout.MeasureLayout ml = measures.get(measureIndex);
                    double totalBeats = score.getPrimaryStaff().getTimeSignature().totalBeats();
                    double fraction = beatPosition / totalBeats;
                    double barX = ml.x() + 20 + fraction * (ml.width() - 30);
                    Rectangle visible = new Rectangle((int) barX - 100, 0, 200, getHeight());
                    scrollRectToVisible(visible);
                }
            }

            @Override
            public void onPlaybackFinished() {
                playbackActive = false;
                playbackMeasureIndex = -1;
                repaint();
            }
        };
        playbackEngine.start(score, startMeasure, listener, mutedStaves, metronomeEnabled);
    }

    private void stopPlayback() {
        if (playbackEngine != null) {
            playbackEngine.stop();
        }
        playbackActive = false;
        playbackMeasureIndex = -1;
        repaint();
    }

    public boolean isPlaybackActive() {
        return playbackActive;
    }

    private void handleClick(int x, int y, boolean shiftDown) {
        // If playing, stop playback instead of editing
        if (playbackActive) {
            stopPlayback();
            return;
        }

        // Shift-click extends selection to a range
        if (shiftDown && hasSelection()) {
            ScoreLayout layout2 = renderer.getLayout();
            if (layout2 != null) {
                ScoreLayout.NoteLayout hit = hitTest(x, y, layout2);
                if (hit != null && hit.staffIndex() == selectedStaffIndex && !hit.isAutoRest()) {
                    selectionEndMeasureIndex = hit.measureIndex();
                    selectionEndElementIndex = hit.elementIndex();
                    if (onSelectionChanged != null) onSelectionChanged.run();
                    repaint();
                    return;
                }
            }
        }

        // Clear range selection on non-shift click
        clearRangeSelection();

        // Commit any in-progress tab fret editing
        commitTabFretEdit();

        ScoreLayout layout = renderer.getLayout();
        if (layout.getMeasureLayouts().isEmpty()) return;

        // Check if clicking on the tempo marker
        List<ScoreLayout.MeasureLayout> measureLayouts = layout.getMeasureLayouts();
        if (!measureLayouts.isEmpty()) {
            double tempoX = measureLayouts.get(0).x();
            double tempoY = RenderContext.STAFF_TOP_MARGIN - 20;
            if (x >= tempoX - 5 && x <= tempoX + 80 && y >= tempoY - 16 && y <= tempoY + 4) {
                if (onTempoClicked != null) {
                    onTempoClicked.run();
                }
                return;
            }
        }

        // Check if clicking on a "+ L.H." button
        for (ScoreLayout.AddLHButton btn : layout.getAddLHButtons()) {
            if (x >= btn.x() && x <= btn.x() + btn.width()
                    && y >= btn.y() && y <= btn.y() + btn.height()) {
                if (onAddPianoLH != null) {
                    onAddPianoLH.accept(btn.staffIndex());
                }
                return;
            }
        }

        // Check if clicking on an instrument name label → select that staff
        for (ScoreLayout.InstrumentLabel lbl : layout.getInstrumentLabels()) {
            if (x >= lbl.x() && x <= lbl.x() + lbl.width()
                    && y >= lbl.y() && y <= lbl.y() + lbl.height()) {
                activeStaffIndex = lbl.staffIndex();
                if (onStaffSelected != null) onStaffSelected.accept(lbl.staffIndex());
                return;
            }
        }

        // Determine which staff was clicked
        int clickedStaff = layout.findStaffAtY(y);
        if (clickedStaff < 0) clickedStaff = 0;
        activeStaffIndex = clickedStaff;

        // Notify staff selection
        if (onStaffSelected != null) onStaffSelected.accept(clickedStaff);

        Staff staff = score.getStaff(clickedStaff);

        // ─── Tablature staff handling ───
        if (staff.isTablature()) {
            handleTabClick(x, y, clickedStaff, layout);
            return;
        }

        // ─── Standard staff handling ───

        // First, check if clicking on an existing note/rest (for selection or replacement)
        ScoreLayout.NoteLayout hitNote = hitTest(x, y, layout);
        if (hitNote != null) {
            NoteOrRest hitElement = hitNote.element();

            // If clicking a rest (not in rest mode), replace it with a note at the clicked pitch
            if (hitElement instanceof Rest rest && !restMode) {
                double staffTop = layout.getStaffTop(hitNote.staffIndex());
                ClickHandler.ClickResult result = clickHandler.resolveForStaff(x, y, layout, selectedAccidental, staffTop);
                if (result != null) {
                    Measure measure = staff.getMeasure(hitNote.measureIndex());
                    Note newNote = new Note(result.pitch(), rest.getDuration());
                    if (rest.isTriplet()) newNote.setTriplet(true);
                    if (hitNote.isAutoRest()) {
                        // Auto-rest — add a real note to the measure
                        if (measure.canAdd(rest.getDuration())) {
                            measure.addElement(newNote);
                            selectedStaffIndex = hitNote.staffIndex();
                            selectedMeasureIndex = hitNote.measureIndex();
                            selectedElementIndex = measure.elementCount() - 1;
                            if (onSelectionChanged != null) onSelectionChanged.run();
                            notifyChanged();
                        }
                    } else {
                        measure.replaceElementAt(hitNote.elementIndex(), newNote);
                        selectedStaffIndex = hitNote.staffIndex();
                        selectedMeasureIndex = hitNote.measureIndex();
                        selectedElementIndex = hitNote.elementIndex();
                        if (onSelectionChanged != null) onSelectionChanged.run();
                        notifyChanged();
                    }
                    return;
                }
            }

            // If clicking near a Note/Chord at a different pitch, create/extend chord
            if (!restMode && (hitElement instanceof Note || hitElement instanceof Chord)) {
                double staffTop = layout.getStaffTop(hitNote.staffIndex());
                ClickHandler.ClickResult result = clickHandler.resolveForStaff(x, y, layout, selectedAccidental, staffTop);
                if (result != null && !hitNote.isAutoRest()) {
                    Measure measure = staff.getMeasure(hitNote.measureIndex());
                    if (hitElement instanceof Note existingNote) {
                        if (existingNote.getPitch().staffPosition() != result.pitch().staffPosition()) {
                            Chord chord = Chord.fromNote(existingNote);
                            chord.addPitch(result.pitch());
                            measure.replaceElementAt(hitNote.elementIndex(), chord);
                            notifyChanged();
                            return;
                        }
                    } else if (hitElement instanceof Chord existingChord) {
                        if (!existingChord.containsPitch(result.pitch().staffPosition())) {
                            existingChord.addPitch(result.pitch());
                            notifyChanged();
                            return;
                        }
                    }
                }
            }

            // Select or deselect
            if (selectedStaffIndex == hitNote.staffIndex()
                    && selectedMeasureIndex == hitNote.measureIndex()
                    && selectedElementIndex == hitNote.elementIndex()) {
                clearSelection();
            } else {
                selectedStaffIndex = hitNote.staffIndex();
                selectedMeasureIndex = hitNote.measureIndex();
                selectedElementIndex = hitNote.elementIndex();
                // For chords, determine which pitch was clicked
                if (hitElement instanceof Chord chord) {
                    double staffTop = layout.getStaffTop(hitNote.staffIndex());
                    ClickHandler.ClickResult result = clickHandler.resolveForStaff(x, y, layout, selectedAccidental, staffTop);
                    if (result != null) {
                        int clickedPos = result.pitch().staffPosition();
                        // Find nearest pitch in chord
                        int bestIdx = 0;
                        int bestDist = Integer.MAX_VALUE;
                        for (int pi = 0; pi < chord.pitchCount(); pi++) {
                            int dist = Math.abs(chord.getPitches().get(pi).staffPosition() - clickedPos);
                            if (dist < bestDist) {
                                bestDist = dist;
                                bestIdx = pi;
                            }
                        }
                        selectedPitchIndex = bestIdx;
                    } else {
                        selectedPitchIndex = 0;
                    }
                } else {
                    selectedPitchIndex = -1;
                }
                if (onSelectionChanged != null) onSelectionChanged.run();
            }
            repaint();
            return;
        }

        // If a rest is selected and we click elsewhere on the staff (not on an element),
        // replace the rest with a note at the clicked pitch
        if (hasSelection() && !restMode) {
            NoteOrRest selectedElem = getSelectedElement();
            if (selectedElem == null && selectedElementIndex < 0) {
                selectedElem = getAutoRestElement();
            }
            if (selectedElem instanceof Rest rest && selectedStaffIndex == clickedStaff) {
                double staffTop = layout.getStaffTop(clickedStaff);
                ClickHandler.ClickResult result = clickHandler.resolveForStaff(x, y, layout, selectedAccidental, staffTop);
                if (result != null && result.measureIndex() == selectedMeasureIndex) {
                    Measure measure = staff.getMeasure(selectedMeasureIndex);
                    Note newNote = new Note(result.pitch(), rest.getDuration());
                    if (rest.isTriplet()) newNote.setTriplet(true);
                    if (selectedElementIndex >= 0) {
                        measure.replaceElementAt(selectedElementIndex, newNote);
                    } else {
                        // Auto-rest — add a real note
                        if (measure.canAdd(rest.getDuration())) {
                            measure.addElement(newNote);
                            selectedElementIndex = measure.elementCount() - 1;
                        }
                    }
                    if (onSelectionChanged != null) onSelectionChanged.run();
                    notifyChanged();
                    return;
                }
            }
        }

        // Clear selection when placing new notes
        clearSelection();

        if (restMode) {
            int measureIndex = layout.findMeasureAtX(x);
            if (measureIndex < 0) return;
            if (measureIndex >= staff.measureCount()) return;
            Measure measure = staff.getMeasure(measureIndex);

            if (measure.canAdd(selectedDuration)) {
                measure.addElement(new Rest(selectedDuration));
                notifyChanged();
            }
            return;
        }

        double staffTop = layout.getStaffTop(clickedStaff);
        ClickHandler.ClickResult result = clickHandler.resolveForStaff(x, y, layout, selectedAccidental, staffTop);
        if (result == null) return;

        if (result.measureIndex() >= staff.measureCount()) return;
        Measure measure = staff.getMeasure(result.measureIndex());

        // ─── Chord detection ───
        // Check if there's an existing note/chord at the same X position in this measure
        List<ScoreLayout.NoteLayout> staffMeasureLayouts =
                layout.getNoteLayoutsForStaffMeasure(clickedStaff, result.measureIndex());
        for (ScoreLayout.NoteLayout nl : staffMeasureLayouts) {
            if (nl.isAutoRest()) continue;
            double dx = Math.abs(x - nl.x());
            if (dx < RenderContext.NOTEHEAD_WIDTH * 1.5) {
                NoteOrRest existing = nl.element();
                if (existing instanceof Note existingNote) {
                    // Convert single note to chord and add the new pitch
                    if (existingNote.getPitch().staffPosition() != result.pitch().staffPosition()) {
                        Chord chord = Chord.fromNote(existingNote);
                        chord.addPitch(result.pitch());
                        measure.replaceElementAt(nl.elementIndex(), chord);
                        notifyChanged();
                        return;
                    }
                } else if (existing instanceof Chord existingChord) {
                    // Add pitch to existing chord
                    if (!existingChord.containsPitch(result.pitch().staffPosition())) {
                        existingChord.addPitch(result.pitch());
                        notifyChanged();
                        return;
                    }
                }
            }
        }

        // No chord match — place a new note
        if (!measure.canAdd(selectedDuration)) return;

        Note newNote = new Note(result.pitch(), selectedDuration);
        measure.addElement(newNote);
        notifyChanged();
    }

    // ─────────────────────────────────────────────────────────
    // Tablature click handling
    // ─────────────────────────────────────────────────────────

    private void handleTabClick(int x, int y, int staffIndex, ScoreLayout layout) {
        Staff staff = score.getStaff(staffIndex);
        double staffTop = layout.getStaffTop(staffIndex);
        int stringCount = staff.getStringCount();

        // Determine which string was clicked
        int string = resolveTabString(y, staffTop, stringCount);
        if (string < 1 || string > stringCount) return;

        // Check if clicking on an existing element (note or rest)
        ScoreLayout.NoteLayout hitNote = hitTest(x, y, layout);
        if (hitNote != null) {
            NoteOrRest hitElement = hitNote.element();

            if (hitElement instanceof TabNote existingTab) {
                // If clicking on a different string, add to chord instead of selecting
                if (!restMode && !hitNote.isAutoRest() && !existingTab.hasString(string)) {
                    existingTab.addEntry(string, 0);
                    selectedStaffIndex = hitNote.staffIndex();
                    selectedMeasureIndex = hitNote.measureIndex();
                    selectedElementIndex = hitNote.elementIndex();
                    editingTabFret = true;
                    tabFretBuffer = "";
                    editingTabString = string;
                    if (onSelectionChanged != null) onSelectionChanged.run();
                    notifyChanged();
                    return;
                }
                // Select the tab note for fret editing
                if (selectedStaffIndex == hitNote.staffIndex()
                        && selectedMeasureIndex == hitNote.measureIndex()
                        && selectedElementIndex == hitNote.elementIndex()) {
                    clearSelection();
                } else {
                    selectedStaffIndex = hitNote.staffIndex();
                    selectedMeasureIndex = hitNote.measureIndex();
                    selectedElementIndex = hitNote.elementIndex();
                    editingTabFret = true;
                    tabFretBuffer = "";
                    editingTabString = string;
                    if (onSelectionChanged != null) onSelectionChanged.run();
                }
                repaint();
                return;
            }

            if (hitElement instanceof Rest) {
                // Select or deselect the rest
                if (selectedStaffIndex == hitNote.staffIndex()
                        && selectedMeasureIndex == hitNote.measureIndex()
                        && selectedElementIndex == hitNote.elementIndex()) {
                    clearSelection();
                } else {
                    selectedStaffIndex = hitNote.staffIndex();
                    selectedMeasureIndex = hitNote.measureIndex();
                    selectedElementIndex = hitNote.elementIndex();
                    editingTabFret = false;
                    editingTabString = string;
                    if (onSelectionChanged != null) onSelectionChanged.run();
                }
                repaint();
                return;
            }
        }

        // Check if clicking near an existing TabNote on a different string (chord creation)
        if (!restMode) {
            ScoreLayout.NoteLayout nearbyTab = findNearbyTabNote(x, staffIndex, layout);
            if (nearbyTab != null && nearbyTab.element() instanceof TabNote existingTab) {
                if (!existingTab.hasString(string)) {
                    existingTab.addEntry(string, 0);
                    selectedStaffIndex = nearbyTab.staffIndex();
                    selectedMeasureIndex = nearbyTab.measureIndex();
                    selectedElementIndex = nearbyTab.elementIndex();
                    editingTabFret = true;
                    tabFretBuffer = "";
                    editingTabString = string;
                    if (onSelectionChanged != null) onSelectionChanged.run();
                    notifyChanged();
                    return;
                }
            }
        }

        clearSelection();

        int measureIndex = layout.findMeasureAtX(x);
        if (measureIndex < 0 || measureIndex >= staff.measureCount()) return;
        Measure measure = staff.getMeasure(measureIndex);

        if (!measure.canAdd(selectedDuration)) return;

        if (restMode) {
            // Place a rest in tablature
            Rest rest = new Rest(selectedDuration);
            measure.addElement(rest);
            // Select the rest
            int newIndex = measure.elementCount() - 1;
            selectedStaffIndex = staffIndex;
            selectedMeasureIndex = measureIndex;
            selectedElementIndex = newIndex;
            editingTabFret = false;
            editingTabString = string;
            if (onSelectionChanged != null) onSelectionChanged.run();
            notifyChanged();
            return;
        }

        // Place a new tab note with fret 0
        TabNote tabNote = new TabNote(string, 0, selectedDuration);
        measure.addElement(tabNote);

        // Auto-select it for fret editing
        int newIndex = measure.elementCount() - 1;
        selectedStaffIndex = staffIndex;
        selectedMeasureIndex = measureIndex;
        selectedElementIndex = newIndex;
        editingTabFret = true;
        tabFretBuffer = "";
        editingTabString = string;
        if (onSelectionChanged != null) onSelectionChanged.run();
        notifyChanged();
    }

    /** Find a TabNote in the same staff+measure whose X is close to the click X. */
    private ScoreLayout.NoteLayout findNearbyTabNote(int x, int staffIndex, ScoreLayout layout) {
        double threshold = RenderContext.NOTEHEAD_WIDTH * 1.5;
        List<ScoreLayout.NoteLayout> allLayouts = layout.getNoteLayouts();
        for (ScoreLayout.NoteLayout nl : allLayouts) {
            if (nl.staffIndex() == staffIndex && nl.element() instanceof TabNote
                    && Math.abs(nl.x() - x) < threshold) {
                return nl;
            }
        }
        return null;
    }

    private int resolveTabString(double y, double staffTop, int stringCount) {
        double halfSpacing = RenderContext.STAFF_SPACING / 2.0;
        for (int s = 1; s <= stringCount; s++) {
            double lineY = staffTop + (s - 1) * RenderContext.STAFF_SPACING;
            if (Math.abs(y - lineY) < halfSpacing) {
                return s;
            }
        }
        return -1;
    }

    /**
     * Handle keyboard input for tab fret editing.
     * Returns true if the key was consumed.
     */
    public boolean handleTabFretKey(int keyCode, char keyChar) {
        // Handle drum notehead cycling via number keys when percussion note is selected
        if (hasSelection() && keyChar >= '1' && keyChar <= '9') {
            NoteOrRest selected = getSelectedElement();
            Staff staff = score.getStaff(selectedStaffIndex);
            if (staff.getClef() == Staff.ClefType.PERCUSSION) {
                if (selected instanceof Note note) {
                    int staffPos = note.getPitch().staffPosition();
                    int variantCount = DrumMap.getVariantCount(staffPos);
                    if (variantCount > 1) {
                        int idx = (keyChar - '1') % variantCount;
                        note.setDrumVoiceIndex(idx);
                        notifyChanged();
                        return true;
                    }
                } else if (selected instanceof Chord chord
                        && selectedPitchIndex >= 0 && selectedPitchIndex < chord.pitchCount()) {
                    Pitch pitch = chord.getPitches().get(selectedPitchIndex);
                    int staffPos = pitch.staffPosition();
                    int variantCount = DrumMap.getVariantCount(staffPos);
                    if (variantCount > 1) {
                        int idx = (keyChar - '1') % variantCount;
                        chord.setDrumVoiceIndex(staffPos, idx);
                        notifyChanged();
                        return true;
                    }
                }
            }
        }

        // Handle rest-to-TabNote replacement on tab staff (real rests and auto-rests)
        // Also handle adding a new string entry to an existing TabNote after navigating strings
        if (hasSelection() && !editingTabFret && keyChar >= '0' && keyChar <= '9') {
            NoteOrRest selected = getSelectedElement();
            // Also check auto-rests (negative elementIndex)
            if (selected == null && selectedElementIndex < 0) {
                selected = getAutoRestElement();
            }
            if (selected instanceof Rest rest) {
                Staff staff = score.getStaff(selectedStaffIndex);
                if (staff.isTablature()) {
                    int string = editingTabString > 0 ? editingTabString : 1;
                    int fret = keyChar - '0';
                    TabNote newTab = new TabNote(string, fret, rest.getDuration());
                    if (rest.isTriplet()) newTab.setTriplet(true);
                    Measure measure = staff.getMeasure(selectedMeasureIndex);
                    if (selectedElementIndex >= 0) {
                        // Real rest — replace in place
                        measure.replaceElementAt(selectedElementIndex, newTab);
                        editingTabFret = true;
                        tabFretBuffer = String.valueOf(keyChar);
                        editingTabString = string;
                    } else {
                        // Auto-rest — add to end of measure (it fills remaining beats)
                        if (measure.canAdd(rest.getDuration())) {
                            measure.addElement(newTab);
                            selectedElementIndex = measure.elementCount() - 1;
                            editingTabFret = true;
                            tabFretBuffer = String.valueOf(keyChar);
                            editingTabString = string;
                        }
                    }
                    notifyChanged();
                    return true;
                }
            } else if (selected instanceof TabNote tabNote) {
                Staff staff = score.getStaff(selectedStaffIndex);
                if (staff.isTablature() && editingTabString > 0) {
                    // Start editing a new string entry on the existing TabNote
                    int fret = keyChar - '0';
                    if (tabNote.hasString(editingTabString)) {
                        tabNote.setFretForString(editingTabString, fret);
                    } else {
                        tabNote.addEntry(editingTabString, fret);
                    }
                    editingTabFret = true;
                    tabFretBuffer = String.valueOf(keyChar);
                    notifyChanged();
                    return true;
                }
            }
        }

        if (!editingTabFret || !hasSelection()) return false;
        NoteOrRest selected = getSelectedElement();
        if (!(selected instanceof TabNote tabNote)) return false;

        if (keyChar >= '0' && keyChar <= '9') {
            tabFretBuffer += keyChar;
            int fret = Integer.parseInt(tabFretBuffer);
            if (fret > 24) {
                // Too high — take only last digit
                tabFretBuffer = String.valueOf(keyChar);
                fret = keyChar - '0';
            }
            // Set fret on the specific string being edited
            if (editingTabString > 0 && tabNote.hasString(editingTabString)) {
                tabNote.setFretForString(editingTabString, fret);
            } else if (editingTabString > 0) {
                tabNote.addEntry(editingTabString, fret);
            } else {
                tabNote.setFret(fret);
            }
            // If two digits entered, commit
            if (tabFretBuffer.length() >= 2) {
                commitTabFretEdit();
            }
            notifyChanged();
            return true;
        } else if (keyCode == KeyEvent.VK_ENTER || keyCode == KeyEvent.VK_TAB) {
            commitTabFretEdit();
            return true;
        } else if (keyCode == KeyEvent.VK_ESCAPE) {
            commitTabFretEdit();
            clearSelection();
            return true;
        }
        return false;
    }

    private void commitTabFretEdit() {
        editingTabFret = false;
        tabFretBuffer = "";
        editingTabString = -1;
    }

    public boolean isEditingTabFret() {
        return editingTabFret;
    }

    private ScoreLayout.NoteLayout hitTest(int x, int y, ScoreLayout layout) {
        double hitRadiusY = RenderContext.STAFF_SPACING * 1.5;
        double hitRadiusX = RenderContext.NOTEHEAD_WIDTH * 1.5;
        List<ScoreLayout.NoteLayout> allLayouts = layout.getNoteLayouts();

        // Find the closest element within the hit radius
        ScoreLayout.NoteLayout best = null;
        double bestDist = Double.MAX_VALUE;
        for (ScoreLayout.NoteLayout nl : allLayouts) {
            double dx = Math.abs(x - nl.x());
            if (dx >= hitRadiusX) continue;

            // For TabNote chords, use expanded Y radius covering all strings
            double effectiveHitRadiusY = hitRadiusY;
            if (nl.element() instanceof TabNote tabNote && tabNote.getEntries().size() > 1) {
                Staff staff = score.getStaff(nl.staffIndex());
                effectiveHitRadiusY = staff.getStringCount() * RenderContext.STAFF_SPACING;
            }

            double dy = Math.abs(y - nl.y());
            if (dy < effectiveHitRadiusY) {
                double dist = dx * dx + dy * dy;
                if (dist < bestDist) {
                    bestDist = dist;
                    best = nl;
                }
            }
        }
        return best;
    }

    public void clearSelection() {
        selectedStaffIndex = -1;
        selectedMeasureIndex = -1;
        selectedElementIndex = Integer.MIN_VALUE;
        selectedPitchIndex = -1;
        clearRangeSelection();
        if (onSelectionChanged != null) onSelectionChanged.run();
        repaint();
    }

    private void clearRangeSelection() {
        selectionEndMeasureIndex = -1;
        selectionEndElementIndex = Integer.MIN_VALUE;
    }

    public boolean hasSelection() {
        return selectedStaffIndex >= 0 && selectedMeasureIndex >= 0
                && selectedElementIndex != Integer.MIN_VALUE;
    }

    public boolean hasRangeSelection() {
        return hasSelection() && selectionEndMeasureIndex >= 0
                && selectionEndElementIndex != Integer.MIN_VALUE
                && (selectionEndMeasureIndex != selectedMeasureIndex
                    || selectionEndElementIndex != selectedElementIndex);
    }

    /**
     * Returns the normalized selection range as [startMeasure, startElement, endMeasure, endElement].
     * Start is always before or equal to end.
     */
    public int[] getSelectionRange() {
        if (!hasRangeSelection()) {
            return new int[]{selectedMeasureIndex, selectedElementIndex, selectedMeasureIndex, selectedElementIndex};
        }
        int sm = selectedMeasureIndex, se = selectedElementIndex;
        int em = selectionEndMeasureIndex, ee = selectionEndElementIndex;
        if (sm > em || (sm == em && se > ee)) {
            return new int[]{em, ee, sm, se};
        }
        return new int[]{sm, se, em, ee};
    }

    /**
     * Returns all real selected elements across the selection range.
     */
    public java.util.List<NoteOrRest> getSelectedElements() {
        java.util.List<NoteOrRest> result = new java.util.ArrayList<>();
        if (!hasSelection()) return result;
        int staffIdx = selectedStaffIndex;
        if (staffIdx >= score.staffCount()) return result;
        Staff staff = score.getStaff(staffIdx);

        int[] range = getSelectionRange();
        int startM = range[0], startE = range[1], endM = range[2], endE = range[3];

        for (int mi = startM; mi <= endM && mi < staff.measureCount(); mi++) {
            Measure measure = staff.getMeasure(mi);
            int fromE = (mi == startM) ? startE : 0;
            int toE = (mi == endM) ? endE : measure.elementCount() - 1;
            for (int ei = fromE; ei <= toE && ei < measure.elementCount(); ei++) {
                if (ei >= 0) {
                    result.add(measure.getElements().get(ei));
                }
            }
        }
        return result;
    }

    /** Returns true if a real (non-auto) element is selected. */
    public boolean hasRealSelection() {
        return selectedStaffIndex >= 0 && selectedMeasureIndex >= 0 && selectedElementIndex >= 0;
    }

    public NoteOrRest getSelectedElement() {
        if (!hasRealSelection()) return null;
        if (selectedStaffIndex >= score.staffCount()) return null;
        Staff staff = score.getStaff(selectedStaffIndex);
        if (selectedMeasureIndex >= staff.measureCount()) return null;
        Measure measure = staff.getMeasure(selectedMeasureIndex);
        if (selectedElementIndex >= measure.elementCount()) return null;
        return measure.getElements().get(selectedElementIndex);
    }

    public int getSelectedStaffIndex() {
        return selectedStaffIndex;
    }

    public int getSelectedMeasureIndex() {
        return selectedMeasureIndex;
    }

    public int getSelectedElementIndex() {
        return selectedElementIndex;
    }

    public int getSelectedPitchIndex() {
        return selectedPitchIndex;
    }

    public int getActiveStaffIndex() {
        return activeStaffIndex;
    }

    private void updateGhostNote(int x, int y) {
        this.mouseX = x;
        this.mouseY = y;

        ScoreLayout layout = renderer.getLayout();
        if (layout.getMeasureLayouts().isEmpty()) {
            ghostPitch = null;
            repaint();
            return;
        }

        // Show hand cursor over tempo marker
        List<ScoreLayout.MeasureLayout> mLayouts = layout.getMeasureLayouts();
        if (!mLayouts.isEmpty()) {
            double tempoX = mLayouts.get(0).x();
            double tempoY = RenderContext.STAFF_TOP_MARGIN - 20;
            if (x >= tempoX - 5 && x <= tempoX + 80 && y >= tempoY - 16 && y <= tempoY + 4) {
                setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            } else {
                setCursor(Cursor.getDefaultCursor());
            }
        }

        int staffIdx = layout.findStaffAtY(y);
        int measureIdx = layout.findMeasureAtX(x);
        if (staffIdx >= 0 && measureIdx >= 0 && !restMode) {
            double staffTop = layout.getStaffTop(staffIdx);
            ghostPitch = clickHandler.resolveGhostPitchForStaff(y, staffTop, selectedAccidental);
            ghostStaffIndex = staffIdx;
            ghostMeasureIndex = measureIdx;
            ghostX = x;
        } else {
            ghostPitch = null;
        }
        repaint();
    }

    private void notifyChanged() {
        if (onScoreChanged != null) onScoreChanged.run();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g;

        renderer.render(g2, score, ctx);

        // Draw selection highlight
        if (hasSelection()) {
            ScoreLayout layout = renderer.getLayout();
            if (hasRangeSelection()) {
                // Draw highlight for all elements in the range
                int[] range = getSelectionRange();
                int startM = range[0], startE = range[1], endM = range[2], endE = range[3];
                Staff staff = score.getStaff(selectedStaffIndex);
                for (int mi = startM; mi <= endM && mi < staff.measureCount(); mi++) {
                    List<ScoreLayout.NoteLayout> mLayouts = layout.getNoteLayoutsForStaffMeasure(selectedStaffIndex, mi);
                    int fromE = (mi == startM) ? startE : 0;
                    int toE = (mi == endM) ? endE : Integer.MAX_VALUE;
                    for (ScoreLayout.NoteLayout nl : mLayouts) {
                        if (nl.elementIndex() >= fromE && nl.elementIndex() <= toE && !nl.isAutoRest()) {
                            drawSelectionHighlight(g2, nl);
                        }
                    }
                }
            } else {
                // Single element highlight
                List<ScoreLayout.NoteLayout> layouts = layout.getNoteLayoutsForStaffMeasure(selectedStaffIndex, selectedMeasureIndex);
                for (ScoreLayout.NoteLayout nl : layouts) {
                    if (nl.elementIndex() == selectedElementIndex) {
                        drawSelectionHighlight(g2, nl);
                        // If editing tab fret, draw cursor indicator
                        if (editingTabFret && nl.element() instanceof TabNote) {
                            g2.setColor(RenderContext.SELECTED_COLOR);
                            g2.setStroke(new BasicStroke(1.5f));
                            g2.drawRoundRect((int)(nl.x() - 8), (int)(nl.y() - 8), 16, 16, 4, 4);
                        }
                        break;
                    }
                }
            }
        }

        // Draw playback bar
        if (playbackActive && playbackMeasureIndex >= 0) {
            drawPlaybackBar(g2);
        }

        // Draw ghost note preview
        if (ghostPitch != null && ghostStaffIndex >= 0 && ghostMeasureIndex >= 0 && !playbackActive) {
            ScoreLayout layout = renderer.getLayout();
            double staffTop = layout.getStaffTop(ghostStaffIndex);
            double noteY = RenderContext.staffPositionToY(ghostPitch.staffPosition(), staffTop);

            Note ghostNote = new Note(ghostPitch, selectedDuration);
            noteRenderer.drawNote(g2, ghostNote, ghostX, noteY, ctx, false, RenderContext.GHOST_COLOR);
        }
    }

    private void drawSelectionHighlight(Graphics2D g, ScoreLayout.NoteLayout nl) {
        NoteOrRest element = nl.element();

        if (element instanceof Chord chord) {
            // Highlight area spanning all pitches in the chord
            ScoreLayout layout = renderer.getLayout();
            double staffTop = layout.getStaffTop(nl.staffIndex());
            double minY = Double.MAX_VALUE, maxY = Double.MIN_VALUE;
            for (Pitch p : chord.getPitches()) {
                double py = RenderContext.staffPositionToY(p.staffPosition(), staffTop);
                minY = Math.min(minY, py);
                maxY = Math.max(maxY, py);
            }
            double halfW = RenderContext.NOTEHEAD_WIDTH * 1.2;
            g.setColor(new Color(0, 102, 204, 40));
            g.fillRoundRect(
                    (int) (nl.x() - halfW / 2 + RenderContext.NOTEHEAD_STEM_OFFSET),
                    (int) (minY - RenderContext.STAFF_SPACING),
                    (int) (halfW * 1.2),
                    (int) (maxY - minY + RenderContext.STAFF_SPACING * 2),
                    8, 8
            );
            // Re-draw chord in selected color
            boolean isPerc = selectedStaffIndex >= 0 && selectedStaffIndex < score.staffCount()
                    && score.getStaff(selectedStaffIndex).getClef() == Staff.ClefType.PERCUSSION;
            noteRenderer.drawChord(g, chord, nl.x(), staffTop, ctx, false, RenderContext.SELECTED_COLOR, isPerc);
            // Draw individual pitch highlight indicator
            if (selectedPitchIndex >= 0 && selectedPitchIndex < chord.pitchCount()) {
                Pitch selectedPitch = chord.getPitches().get(selectedPitchIndex);
                double pitchY = RenderContext.staffPositionToY(selectedPitch.staffPosition(), staffTop);
                g.setColor(RenderContext.SELECTED_COLOR);
                g.setStroke(new BasicStroke(2.0f));
                g.drawRoundRect(
                        (int)(nl.x() - 8 + RenderContext.NOTEHEAD_STEM_OFFSET),
                        (int)(pitchY - 8),
                        16, 16, 4, 4);
                g.setStroke(new BasicStroke(1.0f));
            }
        } else if (element instanceof TabNote tabNote) {
            ScoreLayout layout = renderer.getLayout();
            double staffTop = layout.getStaffTop(nl.staffIndex());
            g.setColor(new Color(0, 102, 204, 40));
            if (tabNote.entryCount() == 1) {
                double entryY = staffTop + (tabNote.getString() - 1) * RenderContext.STAFF_SPACING;
                g.fillRoundRect((int)(nl.x() - 10), (int)(entryY - 10), 20, 20, 6, 6);
            } else {
                // Highlight spanning all entries
                double minY = Double.MAX_VALUE, maxY = Double.MIN_VALUE;
                for (TabNote.StringFret e : tabNote.getEntries()) {
                    double ey = staffTop + (e.string() - 1) * RenderContext.STAFF_SPACING;
                    minY = Math.min(minY, ey);
                    maxY = Math.max(maxY, ey);
                }
                g.fillRoundRect((int)(nl.x() - 12), (int)(minY - 10), 24,
                        (int)(maxY - minY + 20), 6, 6);
            }
            // Re-draw in selected color
            noteRenderer.drawTabNote(g, tabNote, nl.x(), staffTop, ctx, RenderContext.SELECTED_COLOR);
            // Draw string cursor indicator showing which string is active
            if (editingTabString > 0) {
                double cursorY = staffTop + (editingTabString - 1) * RenderContext.STAFF_SPACING;
                g.setColor(RenderContext.SELECTED_COLOR);
                g.setStroke(new BasicStroke(2.0f));
                g.drawRoundRect((int)(nl.x() - 9), (int)(cursorY - 9), 18, 18, 4, 4);
                g.setStroke(new BasicStroke(1.0f));
            }
        } else if (element instanceof Rest && selectedStaffIndex >= 0
                && selectedStaffIndex < score.staffCount()
                && score.getStaff(selectedStaffIndex).isTablature()) {
            // Rest on tab staff — highlight the rest and show string indicator
            g.setColor(new Color(0, 102, 204, 40));
            double halfW = RenderContext.NOTEHEAD_WIDTH * 1.5;
            double halfH = RenderContext.STAFF_SPACING * 1.2;
            g.fillRoundRect(
                    (int) (nl.x() - halfW / 2),
                    (int) (nl.y() - halfH),
                    (int) (halfW * 1.2),
                    (int) (halfH * 2),
                    8, 8
            );
            // Draw string highlight indicator
            if (editingTabString > 0) {
                ScoreLayout layout2 = renderer.getLayout();
                double staffTop2 = layout2.getStaffTop(nl.staffIndex());
                double stringY = staffTop2 + (editingTabString - 1) * RenderContext.STAFF_SPACING;
                g.setColor(RenderContext.SELECTED_COLOR);
                g.setStroke(new BasicStroke(2.0f));
                g.drawLine((int) (nl.x() - 8), (int) stringY, (int) (nl.x() + 8), (int) stringY);
                g.setStroke(new BasicStroke(1.0f));
            }
        } else {
            g.setColor(new Color(0, 102, 204, 40));
            double halfW = RenderContext.NOTEHEAD_WIDTH * 1.2;
            double halfH = RenderContext.STAFF_SPACING * 1.2;
            g.fillRoundRect(
                    (int) (nl.x() - halfW / 2 + RenderContext.NOTEHEAD_STEM_OFFSET),
                    (int) (nl.y() - halfH),
                    (int) (halfW * 1.2),
                    (int) (halfH * 2),
                    8, 8
            );
            // Re-draw the note in selected color
            if (element instanceof Note note) {
                boolean isPerc = selectedStaffIndex >= 0 && selectedStaffIndex < score.staffCount()
                        && score.getStaff(selectedStaffIndex).getClef() == Staff.ClefType.PERCUSSION;
                if (isPerc) {
                    noteRenderer.drawPercussionNote(g, note, nl.x(), nl.y(), ctx, false, RenderContext.SELECTED_COLOR);
                } else {
                    noteRenderer.drawNote(g, note, nl.x(), nl.y(), ctx, false, RenderContext.SELECTED_COLOR);
                }
            }
        }
    }

    private void drawPlaybackBar(Graphics2D g) {
        ScoreLayout layout = renderer.getLayout();
        List<ScoreLayout.MeasureLayout> measures = layout.getMeasureLayouts();
        if (playbackMeasureIndex < 0 || playbackMeasureIndex >= measures.size()) return;

        ScoreLayout.MeasureLayout ml = measures.get(playbackMeasureIndex);
        double totalBeats = score.getPrimaryStaff().getTimeSignature().totalBeats();
        double fraction = playbackBeatPosition / totalBeats;

        // Interpolate X position within the measure
        double noteStartX = ml.x() + 20;
        double noteAreaWidth = ml.width() - 30;
        double barX = noteStartX + fraction * noteAreaWidth;

        // Draw vertical bar spanning all staves
        List<ScoreLayout.StaffLayout> staffLayouts = layout.getStaffLayouts();
        if (staffLayouts.isEmpty()) return;

        double topY = staffLayouts.get(0).staffTop() - 10;
        double bottomY = staffLayouts.get(staffLayouts.size() - 1).staffTop() + RenderContext.STAFF_HEIGHT + 10;

        // Draw glow effect
        g.setColor(new Color(30, 120, 255, 40));
        g.fillRoundRect((int) barX - 4, (int) topY, 8, (int) (bottomY - topY), 4, 4);

        // Draw main bar
        g.setColor(RenderContext.PLAYBACK_BAR_COLOR);
        g.setStroke(new BasicStroke(2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.drawLine((int) barX, (int) topY, (int) barX, (int) bottomY);

        // Reset stroke
        g.setStroke(new BasicStroke(1.0f));
    }

    @Override
    public Dimension getPreferredSize() {
        ScoreLayout layout = renderer.getLayout();
        int w = Math.max(layout.getTotalWidth(), 800);
        int h = Math.max(layout.getTotalHeight(), 300);
        return new Dimension(w, h);
    }

    // State setters
    public void setSelectedDuration(Duration duration) {
        this.selectedDuration = duration;
    }

    public Duration getSelectedDuration() {
        return selectedDuration;
    }

    public void setSelectedAccidental(Accidental accidental) {
        this.selectedAccidental = accidental;
    }

    public Accidental getSelectedAccidental() {
        return selectedAccidental;
    }

    public void setTieMode(boolean tieMode) {
        this.tieMode = tieMode;
    }

    public boolean isTieMode() {
        return tieMode;
    }

    /**
     * Applies or removes a tie from the selected note to the next note.
     * Returns null on success, or an error message string.
     */
    public String applyTieToSelected() {
        if (!hasRealSelection()) return "No note selected";
        if (selectedStaffIndex >= score.staffCount()) return "Invalid selection";
        Staff staff = score.getStaff(selectedStaffIndex);
        if (selectedMeasureIndex >= staff.measureCount()) return "Invalid selection";
        Measure measure = staff.getMeasure(selectedMeasureIndex);
        if (selectedElementIndex >= measure.elementCount()) return "Invalid selection";

        NoteOrRest selected = measure.getElements().get(selectedElementIndex);

        if (selected instanceof Rest) {
            return "Cannot tie a rest — select a note first";
        }

        // Find the next non-rest element (may cross measures)
        NoteOrRest nextElement = null;
        // First check remaining elements in current measure
        for (int i = selectedElementIndex + 1; i < measure.elementCount(); i++) {
            NoteOrRest candidate = measure.getElements().get(i);
            if (!(candidate instanceof Rest)) {
                nextElement = candidate;
                break;
            } else {
                // Hit a rest before finding a note
                return "There must be a note after the selected one to create a tie";
            }
        }
        // If nothing found in current measure, check next measures
        if (nextElement == null) {
            outer:
            for (int mi = selectedMeasureIndex + 1; mi < staff.measureCount(); mi++) {
                Measure nextMeasure = staff.getMeasure(mi);
                for (int i = 0; i < nextMeasure.elementCount(); i++) {
                    NoteOrRest candidate = nextMeasure.getElements().get(i);
                    if (!(candidate instanceof Rest)) {
                        nextElement = candidate;
                        break outer;
                    } else {
                        return "There must be a note after the selected one to create a tie";
                    }
                }
            }
        }

        if (nextElement == null) {
            return "There must be a note after the selected one to create a tie";
        }

        // Apply or toggle the tie
        if (selected instanceof Note note) {
            int staffPos = note.getPitch().staffPosition();
            if (nextElement instanceof Note nextNote
                    && nextNote.getPitch().staffPosition() == staffPos) {
                boolean newTied = !note.isTiedToNext();
                note.setTiedToNext(newTied);
                nextNote.setTiedFromPrevious(newTied);
                notifyChanged();
                return null;
            } else if (nextElement instanceof Chord nextChord
                    && nextChord.containsPitch(staffPos)) {
                boolean newTied = !note.isTiedToNext();
                note.setTiedToNext(newTied);
                nextChord.setTiedFromPreviousForPitch(staffPos, newTied);
                notifyChanged();
                return null;
            }
            return "The next note must be on the same line/space to create a tie";
        } else if (selected instanceof Chord chord) {
            // Determine which pitch to tie
            if (selectedPitchIndex < 0 || selectedPitchIndex >= chord.pitchCount()) {
                return "Select an individual pitch in the chord first (use up/down arrows)";
            }
            Pitch selectedPitch = chord.getPitches().get(selectedPitchIndex);
            int staffPos = selectedPitch.staffPosition();

            if (nextElement instanceof Chord nextChord) {
                // Check if next chord has a pitch at the same staff position
                if (!nextChord.containsPitch(staffPos)) {
                    return "The next chord must have a note on the same line/space to create a tie";
                }
                boolean newTied = !chord.isPitchTiedToNext(staffPos);
                chord.setTiedToNextForPitch(staffPos, newTied);
                nextChord.setTiedFromPreviousForPitch(staffPos, newTied);
                notifyChanged();
                return null;
            } else if (nextElement instanceof Note nextNote
                    && nextNote.getPitch().staffPosition() == staffPos) {
                boolean newTied = !chord.isPitchTiedToNext(staffPos);
                chord.setTiedToNextForPitch(staffPos, newTied);
                nextNote.setTiedFromPrevious(newTied);
                notifyChanged();
                return null;
            }
            return "The next note must be on the same line/space to create a tie";
        } else if (selected instanceof TabNote tabNote) {
            if (nextElement instanceof TabNote nextTab) {
                // For tab notes, check that the next tab note has at least one common string
                boolean hasCommonString = false;
                for (TabNote.StringFret e : tabNote.getEntries()) {
                    if (nextTab.hasString(e.string())) {
                        hasCommonString = true;
                        break;
                    }
                }
                if (!hasCommonString) {
                    return "The next tab note must share a string to create a tie";
                }
                boolean newTied = !tabNote.isTiedToNext();
                tabNote.setTiedToNext(newTied);
                nextTab.setTiedFromPrevious(newTied);
                notifyChanged();
                return null;
            }
            return "The next element must be a tab note to create a tie";
        }

        return "Cannot tie this element";
    }

    public void setRestMode(boolean restMode) {
        this.restMode = restMode;
    }

    public boolean isRestMode() {
        return restMode;
    }

    public void deleteSelectedElement() {
        if (!hasRealSelection() && !hasRangeSelection()) return;
        commitTabFretEdit();
        if (selectedStaffIndex >= score.staffCount()) return;
        Staff staff = score.getStaff(selectedStaffIndex);

        if (hasRangeSelection()) {
            deleteSelectedRange(staff);
            return;
        }

        if (selectedMeasureIndex >= staff.measureCount()) return;
        Measure measure = staff.getMeasure(selectedMeasureIndex);
        if (selectedElementIndex >= measure.elementCount()) return;

        // Save position info before delete
        int savedStaff = selectedStaffIndex;
        int savedMeasure = selectedMeasureIndex;
        int savedElement = selectedElementIndex;
        int savedString = editingTabString;

        deleteSingleElement(measure, selectedElementIndex);

        // Keep cursor at the same position (on the rest that replaced the note, or same index)
        if (savedElement < measure.elementCount()) {
            selectElement(savedStaff, savedMeasure, savedElement);
            editingTabString = savedString;
        } else if (measure.elementCount() > 0) {
            selectElement(savedStaff, savedMeasure, measure.elementCount() - 1);
            editingTabString = savedString;
        } else {
            clearSelection();
        }
        notifyChanged();
    }

    private void deleteSingleElement(Measure measure, int elementIndex) {
        if (elementIndex < 0 || elementIndex >= measure.elementCount()) return;
        NoteOrRest element = measure.getElements().get(elementIndex);

        // Clean up ties from/to adjacent elements before deleting
        cleanupTiesOnDelete(measure, elementIndex, element);

        if (element instanceof Note note && note.isTriplet()) {
            Rest replacement = new Rest(note.getDuration());
            replacement.setTriplet(true);
            measure.replaceElementAt(elementIndex, replacement);
            removeAllRestTripletGroup(measure, elementIndex);
        } else if (element instanceof Chord chord && chord.isTriplet()) {
            Rest replacement = new Rest(chord.getDuration());
            replacement.setTriplet(true);
            measure.replaceElementAt(elementIndex, replacement);
            removeAllRestTripletGroup(measure, elementIndex);
        } else if (element instanceof Rest rest && rest.isTriplet()) {
            // Don't delete triplet rests — they are structural
        } else if (element instanceof Rest) {
            // Deleting a rest removes it entirely
            measure.removeElementAt(elementIndex);
        } else {
            // Replace note/chord/tabnote with a rest of the same duration (in-place)
            Rest replacement = new Rest(element.getDuration());
            measure.replaceElementAt(elementIndex, replacement);
        }
    }

    /**
     * Removes tie references from adjacent elements when an element is deleted.
     */
    private void cleanupTiesOnDelete(Measure measure, int elementIndex, NoteOrRest element) {
        List<NoteOrRest> elements = measure.getElements();

        if (element instanceof Note note) {
            // If this note is tied from previous, clear the previous element's tiedToNext
            if (note.isTiedFromPrevious()) {
                for (int i = elementIndex - 1; i >= 0; i--) {
                    NoteOrRest prev = elements.get(i);
                    if (prev instanceof Note prevNote) {
                        prevNote.setTiedToNext(false);
                        break;
                    } else if (prev instanceof Chord prevChord) {
                        prevChord.setTiedToNextForPitch(note.getPitch().staffPosition(), false);
                        break;
                    } else if (!(prev instanceof Rest)) break;
                }
            }
            // If this note is tied to next, clear the next element's tiedFromPrevious
            if (note.isTiedToNext()) {
                for (int i = elementIndex + 1; i < elements.size(); i++) {
                    NoteOrRest next = elements.get(i);
                    if (next instanceof Note nextNote) {
                        nextNote.setTiedFromPrevious(false);
                        break;
                    } else if (next instanceof Chord nextChord) {
                        nextChord.setTiedFromPreviousForPitch(note.getPitch().staffPosition(), false);
                        break;
                    } else if (!(next instanceof Rest)) break;
                }
            }
        } else if (element instanceof Chord chord) {
            // Clear ties from previous elements for each tied pitch
            if (chord.isTiedFromPrevious()) {
                for (int i = elementIndex - 1; i >= 0; i--) {
                    NoteOrRest prev = elements.get(i);
                    if (prev instanceof Note prevNote) {
                        int sp = prevNote.getPitch().staffPosition();
                        if (chord.isPitchTiedFromPrevious(sp)) {
                            prevNote.setTiedToNext(false);
                        }
                        break;
                    } else if (prev instanceof Chord prevChord) {
                        for (int sp : chord.getTiedFromPreviousPitches()) {
                            prevChord.setTiedToNextForPitch(sp, false);
                        }
                        break;
                    } else if (!(prev instanceof Rest)) break;
                }
            }
            // Clear ties to next elements for each tied pitch
            if (chord.isTiedToNext()) {
                for (int i = elementIndex + 1; i < elements.size(); i++) {
                    NoteOrRest next = elements.get(i);
                    if (next instanceof Note nextNote) {
                        int sp = nextNote.getPitch().staffPosition();
                        if (chord.isPitchTiedToNext(sp)) {
                            nextNote.setTiedFromPrevious(false);
                        }
                        break;
                    } else if (next instanceof Chord nextChord) {
                        for (int sp : chord.getTiedToNextPitches()) {
                            nextChord.setTiedFromPreviousForPitch(sp, false);
                        }
                        break;
                    } else if (!(next instanceof Rest)) break;
                }
            }
        } else if (element instanceof TabNote tabNote) {
            if (tabNote.isTiedFromPrevious()) {
                for (int i = elementIndex - 1; i >= 0; i--) {
                    NoteOrRest prev = elements.get(i);
                    if (prev instanceof TabNote prevTab) {
                        prevTab.setTiedToNext(false);
                        break;
                    } else if (!(prev instanceof Rest)) break;
                }
            }
            if (tabNote.isTiedToNext()) {
                for (int i = elementIndex + 1; i < elements.size(); i++) {
                    NoteOrRest next = elements.get(i);
                    if (next instanceof TabNote nextTab) {
                        nextTab.setTiedFromPrevious(false);
                        break;
                    } else if (!(next instanceof Rest)) break;
                }
            }
        }
    }

    private void deleteSelectedRange(Staff staff) {
        int[] range = getSelectionRange();
        int startM = range[0], startE = range[1], endM = range[2], endE = range[3];

        // Replace/delete in reverse order to preserve indices
        for (int mi = endM; mi >= startM && mi < staff.measureCount(); mi--) {
            Measure measure = staff.getMeasure(mi);
            int fromE = (mi == startM) ? startE : 0;
            int toE = (mi == endM) ? Math.min(endE, measure.elementCount() - 1) : measure.elementCount() - 1;
            for (int ei = toE; ei >= fromE; ei--) {
                deleteSingleElement(measure, ei);
            }
        }
        clearSelection();
        notifyChanged();
    }

    /**
     * Checks if the triplet group containing the element at the given index
     * is entirely rests. If so, removes the entire group from the measure.
     */
    private void removeAllRestTripletGroup(Measure measure, int indexInGroup) {
        // Find the start of the triplet group
        int groupStart = indexInGroup;
        while (groupStart > 0) {
            NoteOrRest prev = measure.getElements().get(groupStart - 1);
            if ((prev instanceof Note n && n.isTriplet()) || (prev instanceof Rest r && r.isTriplet())) {
                groupStart--;
            } else {
                break;
            }
        }

        // Find the end of the triplet group
        int groupEnd = indexInGroup;
        while (groupEnd < measure.elementCount() - 1) {
            NoteOrRest next = measure.getElements().get(groupEnd + 1);
            if ((next instanceof Note n && n.isTriplet()) || (next instanceof Rest r && r.isTriplet())) {
                groupEnd++;
            } else {
                break;
            }
        }

        // Check if all elements in the group are rests
        boolean allRests = true;
        for (int i = groupStart; i <= groupEnd; i++) {
            if (measure.getElements().get(i) instanceof Note) {
                allRests = false;
                break;
            }
        }

        // If all rests, remove the entire group
        if (allRests) {
            for (int i = groupEnd; i >= groupStart; i--) {
                measure.removeElementAt(i);
            }
        }
    }

    // ─────────────────────────────────────────────────────────
    // Arrow key navigation
    // ─────────────────────────────────────────────────────────

    public void navigateLeft() {
        // Collapse range selection to start
        if (hasRangeSelection()) {
            int[] range = getSelectionRange();
            clearRangeSelection();
            selectElement(selectedStaffIndex, range[0], range[1]);
            return;
        }
        int prevString = editingTabString; // preserve string across navigation
        commitTabFretEdit();
        editingTabString = prevString; // restore for selectElement
        Staff staff = score.getStaff(activeStaffIndex);
        ScoreLayout layout = renderer.getLayout();

        if (!hasSelection()) {
            // Select last element of last measure (including auto-rests)
            for (int mi = staff.measureCount() - 1; mi >= 0; mi--) {
                List<ScoreLayout.NoteLayout> layouts = layout.getNoteLayoutsForStaffMeasure(activeStaffIndex, mi);
                if (!layouts.isEmpty()) {
                    ScoreLayout.NoteLayout last = layouts.get(layouts.size() - 1);
                    selectElement(activeStaffIndex, mi, last.elementIndex());
                    return;
                }
            }
            return;
        }

        // Find current position in display list and move to previous
        List<ScoreLayout.NoteLayout> layouts = layout.getNoteLayoutsForStaffMeasure(selectedStaffIndex, selectedMeasureIndex);
        int currentDisplayIdx = findDisplayIndex(layouts, selectedElementIndex);
        if (currentDisplayIdx > 0) {
            selectElement(selectedStaffIndex, selectedMeasureIndex, layouts.get(currentDisplayIdx - 1).elementIndex());
        } else if (selectedMeasureIndex > 0) {
            // Go to last element of previous measure (including auto-rests)
            List<ScoreLayout.NoteLayout> prevLayouts = layout.getNoteLayoutsForStaffMeasure(selectedStaffIndex, selectedMeasureIndex - 1);
            if (!prevLayouts.isEmpty()) {
                selectElement(selectedStaffIndex, selectedMeasureIndex - 1, prevLayouts.get(prevLayouts.size() - 1).elementIndex());
            }
        }
    }

    public void navigateRight() {
        // Collapse range selection to end
        if (hasRangeSelection()) {
            int[] range = getSelectionRange();
            clearRangeSelection();
            selectElement(selectedStaffIndex, range[2], range[3]);
            return;
        }
        int prevString = editingTabString; // preserve string across navigation
        commitTabFretEdit();
        editingTabString = prevString; // restore for selectElement
        Staff staff = score.getStaff(activeStaffIndex);
        ScoreLayout layout = renderer.getLayout();

        if (!hasSelection()) {
            // Select first element of first measure (including auto-rests)
            for (int mi = 0; mi < staff.measureCount(); mi++) {
                List<ScoreLayout.NoteLayout> layouts = layout.getNoteLayoutsForStaffMeasure(activeStaffIndex, mi);
                if (!layouts.isEmpty()) {
                    selectElement(activeStaffIndex, mi, layouts.get(0).elementIndex());
                    return;
                }
            }
            return;
        }

        // Find current position in display list and move to next
        List<ScoreLayout.NoteLayout> layouts = layout.getNoteLayoutsForStaffMeasure(selectedStaffIndex, selectedMeasureIndex);
        int currentDisplayIdx = findDisplayIndex(layouts, selectedElementIndex);
        if (currentDisplayIdx >= 0 && currentDisplayIdx < layouts.size() - 1) {
            selectElement(selectedStaffIndex, selectedMeasureIndex, layouts.get(currentDisplayIdx + 1).elementIndex());
        } else if (selectedMeasureIndex < score.getStaff(selectedStaffIndex).measureCount() - 1) {
            // Go to first element of next measure (including auto-rests)
            List<ScoreLayout.NoteLayout> nextLayouts = layout.getNoteLayoutsForStaffMeasure(selectedStaffIndex, selectedMeasureIndex + 1);
            if (!nextLayouts.isEmpty()) {
                selectElement(selectedStaffIndex, selectedMeasureIndex + 1, nextLayouts.get(0).elementIndex());
            }
        }
    }

    /** Find the display index of an element in the NoteLayout list by its elementIndex. */
    private int findDisplayIndex(List<ScoreLayout.NoteLayout> layouts, int elementIndex) {
        for (int i = 0; i < layouts.size(); i++) {
            if (layouts.get(i).elementIndex() == elementIndex) return i;
        }
        return -1;
    }

    public void navigateUp() {
        if (!hasSelection()) return;
        Staff staff = score.getStaff(selectedStaffIndex);

        if (staff.isTablature()) {
            if (editingTabString > 1) {
                // Reset fret buffer when changing strings so digits don't carry over
                editingTabFret = false;
                tabFretBuffer = "";
                editingTabString--;
                repaint();
            }
        } else {
            // Standard staff: cycle through pitches in a chord (up = higher pitch)
            NoteOrRest sel = getSelectedElement();
            if (sel instanceof Chord chord && selectedPitchIndex < chord.pitchCount() - 1) {
                selectedPitchIndex++;
                repaint();
            }
        }
    }

    public void navigateDown() {
        if (!hasSelection()) return;
        Staff staff = score.getStaff(selectedStaffIndex);

        if (staff.isTablature()) {
            int maxString = staff.getStringCount();
            if (editingTabString < maxString) {
                // Reset fret buffer when changing strings so digits don't carry over
                editingTabFret = false;
                tabFretBuffer = "";
                editingTabString++;
                repaint();
            }
        } else {
            // Standard staff: cycle through pitches in a chord (down = lower pitch)
            NoteOrRest sel = getSelectedElement();
            if (sel instanceof Chord chord && selectedPitchIndex > 0) {
                selectedPitchIndex--;
                repaint();
            }
        }
    }

    public void selectElementPublic(int staffIndex, int measureIndex, int elementIndex) {
        selectElement(staffIndex, measureIndex, elementIndex);
    }

    private void selectElement(int staffIndex, int measureIndex, int elementIndex) {
        selectedStaffIndex = staffIndex;
        selectedMeasureIndex = measureIndex;
        selectedElementIndex = elementIndex;

        // Get the element — either from measure (real) or from layout (auto-rest)
        NoteOrRest element = getSelectedElement();
        if (element == null && elementIndex < 0) {
            element = getAutoRestElement();
        }

        if (element instanceof TabNote tabNote) {
            editingTabFret = true;
            tabFretBuffer = "";
            // Keep current string if valid, otherwise default to first entry's string
            int maxStr = score.getStaff(staffIndex).getStringCount();
            if (editingTabString < 1 || editingTabString > maxStr) {
                editingTabString = tabNote.getEntries().get(0).string();
            }
        } else if (element instanceof Rest && score.getStaff(staffIndex).isTablature()) {
            // Rest selected on tab staff — keep current string if valid, else default to 1
            editingTabFret = false;
            tabFretBuffer = "";
            int maxStr = score.getStaff(staffIndex).getStringCount();
            if (editingTabString < 1 || editingTabString > maxStr) editingTabString = 1;
        } else if (element instanceof Rest) {
            // Rest selected on standard staff
            editingTabFret = false;
            editingTabString = -1;
        } else {
            editingTabFret = false;
            editingTabString = -1;
        }

        if (onSelectionChanged != null) onSelectionChanged.run();
        repaint();
    }

    /**
     * Look up an auto-rest element from the ScoreLayout by its negative elementIndex.
     */
    public NoteOrRest getAutoRestElement() {
        ScoreLayout layout = renderer.getLayout();
        List<ScoreLayout.NoteLayout> layouts = layout.getNoteLayoutsForStaffMeasure(selectedStaffIndex, selectedMeasureIndex);
        for (ScoreLayout.NoteLayout nl : layouts) {
            if (nl.elementIndex() == selectedElementIndex) {
                return nl.element();
            }
        }
        return null;
    }

    public void deleteLastNote() {
        // Delete the last note from the active staff
        Staff staff = score.getStaff(activeStaffIndex);
        for (int i = staff.measureCount() - 1; i >= 0; i--) {
            Measure measure = staff.getMeasure(i);
            if (measure.elementCount() > 0) {
                for (int j = measure.elementCount() - 1; j >= 0; j--) {
                    NoteOrRest elem = measure.getElements().get(j);
                    if (elem instanceof Note note && note.isTriplet()) {
                        Rest replacement = new Rest(note.getDuration());
                        replacement.setTriplet(true);
                        measure.replaceElementAt(j, replacement);
                        removeAllRestTripletGroup(measure, j);
                        clearSelection();
                        notifyChanged();
                        return;
                    } else if (elem instanceof Rest rest && rest.isTriplet()) {
                        continue;
                    } else {
                        measure.removeElementAt(j);
                        clearSelection();
                        notifyChanged();
                        return;
                    }
                }
            }
        }
    }
}
