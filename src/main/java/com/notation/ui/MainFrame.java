package com.notation.ui;

import com.notation.input.KeyboardHandler;
import com.notation.model.*;
import com.notation.model.io.ScoreFileFormat;
import com.notation.rendering.RenderContext;

import javax.swing.*;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.*;
import java.util.HashSet;
import java.util.Set;

public class MainFrame extends JFrame {

    private final Score score;
    private final Toolbar toolbar;
    private final ScorePanel scorePanel;
    private final StatusBar statusBar;
    private final SidePanel sidePanel;
    private final File compositionsDir;
    private final UndoManager undoManager = new UndoManager();
    private final Clipboard clipboard = new Clipboard();
    private final Set<Integer> mutedStaves = new HashSet<>();
    private JMenu tracksMenu;
    private File currentFile;
    private String currentFilename;
    private boolean dirty = false;

    public MainFrame(Score score) {
        super("Notation");
        this.score = score;

        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                if (confirmDiscardChanges()) {
                    dispose();
                    System.exit(0);
                }
            }
        });
        setMinimumSize(new Dimension(900, 500));
        setPreferredSize(new Dimension(1200, 700));
        setLayout(new BorderLayout());

        // Create components
        toolbar = new Toolbar();
        scorePanel = new ScorePanel(score);
        statusBar = new StatusBar();
        sidePanel = new SidePanel();

        // Scroll pane for the score
        JScrollPane scrollPane = new JScrollPane(scorePanel);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        scrollPane.getViewport().setBackground(new Color(255, 255, 253));
        scrollPane.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        scrollPane.setVerticalScrollBarPolicy(JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED);

        // Compositions directory
        compositionsDir = new File(System.getProperty("user.dir"), "compositions");
        compositionsDir.mkdirs();

        // Menu bar
        setJMenuBar(createMenuBar());

        // Layout
        add(toolbar, BorderLayout.NORTH);
        add(scrollPane, BorderLayout.CENTER);
        add(sidePanel, BorderLayout.EAST);
        add(statusBar, BorderLayout.SOUTH);

        // Wire up callbacks
        wireCallbacks();

        // Share muted staves set with score panel for playback
        scorePanel.setMutedStaves(mutedStaves);

        // Save initial undo state
        undoManager.saveState(score);

        // Initial status
        statusBar.updateMode(Duration.QUARTER, false, false, Accidental.NONE);

        pack();
        setLocationRelativeTo(null);
    }

    // ─────────────────────────────────────────────────────────
    // Menu Bar
    // ─────────────────────────────────────────────────────────

    private JMenuBar createMenuBar() {
        JMenuBar menuBar = new JMenuBar();
        menuBar.setBackground(new Color(240, 240, 242));
        menuBar.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, RenderContext.TOOLBAR_BORDER));

        // File menu
        JMenu fileMenu = new JMenu("File");
        fileMenu.setFont(new Font("SF Pro Text", Font.PLAIN, 13));
        fileMenu.setMnemonic(KeyEvent.VK_F);

        JMenuItem newItem = createMenuItem("New", KeyEvent.VK_N, InputEvent.META_DOWN_MASK);
        newItem.addActionListener(e -> newComposition());

        JMenuItem openItem = createMenuItem("Open...", KeyEvent.VK_O, InputEvent.META_DOWN_MASK);
        openItem.addActionListener(e -> openFile());

        JMenuItem saveItem = createMenuItem("Save", KeyEvent.VK_S, InputEvent.META_DOWN_MASK);
        saveItem.addActionListener(e -> saveFile());

        JMenuItem saveAsItem = createMenuItem("Save As...", KeyEvent.VK_S,
                InputEvent.META_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK);
        saveAsItem.addActionListener(e -> saveFileAs());

        JMenuItem exitItem = createMenuItem("Exit", KeyEvent.VK_Q, InputEvent.META_DOWN_MASK);
        exitItem.addActionListener(e -> {
            if (confirmDiscardChanges()) {
                dispose();
                System.exit(0);
            }
        });

        fileMenu.add(newItem);
        fileMenu.add(openItem);
        fileMenu.addSeparator();
        fileMenu.add(saveItem);
        fileMenu.add(saveAsItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        // Edit menu
        JMenu editMenu = new JMenu("Edit");
        editMenu.setFont(new Font("SF Pro Text", Font.PLAIN, 13));

        JMenuItem undoItem = createMenuItem("Undo", KeyEvent.VK_Z, InputEvent.META_DOWN_MASK);
        undoItem.addActionListener(e -> undo());

        JMenuItem redoItem = createMenuItem("Redo", KeyEvent.VK_Z, InputEvent.META_DOWN_MASK | InputEvent.SHIFT_DOWN_MASK);
        redoItem.addActionListener(e -> redo());

        JMenuItem cutItem = createMenuItem("Cut", KeyEvent.VK_X, InputEvent.META_DOWN_MASK);
        cutItem.addActionListener(e -> cut());

        JMenuItem copyItem = createMenuItem("Copy", KeyEvent.VK_C, InputEvent.META_DOWN_MASK);
        copyItem.addActionListener(e -> copy());

        JMenuItem pasteItem = createMenuItem("Paste", KeyEvent.VK_V, InputEvent.META_DOWN_MASK);
        pasteItem.addActionListener(e -> paste());

        editMenu.add(undoItem);
        editMenu.add(redoItem);
        editMenu.addSeparator();
        editMenu.add(cutItem);
        editMenu.add(copyItem);
        editMenu.add(pasteItem);

        // Settings menu
        JMenu settingsMenu = new JMenu("Settings");
        settingsMenu.setFont(new Font("SF Pro Text", Font.PLAIN, 13));

        JMenuItem preferencesItem = createMenuItem("Preferences...", KeyEvent.VK_COMMA, InputEvent.META_DOWN_MASK);
        preferencesItem.addActionListener(e -> showSettingsDialog());

        settingsMenu.add(preferencesItem);

        // Tracks menu (audio enable/disable per staff)
        tracksMenu = new JMenu("Tracks");
        tracksMenu.setFont(new Font("SF Pro Text", Font.PLAIN, 13));
        rebuildTracksMenu();

        menuBar.add(fileMenu);
        menuBar.add(editMenu);
        menuBar.add(tracksMenu);
        menuBar.add(settingsMenu);

        return menuBar;
    }

    /**
     * Rebuilds the Tracks menu with a checkbox item for each staff.
     * Called when staves are added/removed or a file is loaded.
     */
    private void rebuildTracksMenu() {
        tracksMenu.removeAll();
        // Remove muted indices that are out of range
        mutedStaves.removeIf(idx -> idx >= score.staffCount());

        for (int i = 0; i < score.staffCount(); i++) {
            Staff staff = score.getStaff(i);
            String label = getStaffDisplayName(staff, i);
            JCheckBoxMenuItem item = new JCheckBoxMenuItem(label, !mutedStaves.contains(i));
            item.setFont(new Font("SF Pro Text", Font.PLAIN, 13));
            final int staffIndex = i;
            item.addActionListener(e -> {
                if (item.isSelected()) {
                    mutedStaves.remove(staffIndex);
                } else {
                    mutedStaves.add(staffIndex);
                }
            });
            tracksMenu.add(item);
        }

        if (score.staffCount() > 1) {
            tracksMenu.addSeparator();

            JMenuItem enableAll = new JMenuItem("Enable All");
            enableAll.setFont(new Font("SF Pro Text", Font.PLAIN, 13));
            enableAll.addActionListener(e -> {
                mutedStaves.clear();
                rebuildTracksMenu();
            });
            tracksMenu.add(enableAll);

            JMenuItem muteAll = new JMenuItem("Mute All");
            muteAll.setFont(new Font("SF Pro Text", Font.PLAIN, 13));
            muteAll.addActionListener(e -> {
                for (int i = 0; i < score.staffCount(); i++) {
                    mutedStaves.add(i);
                }
                rebuildTracksMenu();
            });
            tracksMenu.add(muteAll);
        }
    }

    private String getStaffDisplayName(Staff staff, int index) {
        String name = staff.getInstrumentName();
        if (name != null && !name.isEmpty()) {
            return (index + 1) + ". " + name;
        }
        if (staff.getClef() == Staff.ClefType.PERCUSSION) {
            return (index + 1) + ". Drums";
        }
        if (staff.isTablature()) {
            return (index + 1) + ". Tab";
        }
        return (index + 1) + ". Staff " + (index + 1);
    }

    private JMenuItem createMenuItem(String text, int keyCode, int modifiers) {
        JMenuItem item = new JMenuItem(text);
        item.setFont(new Font("SF Pro Text", Font.PLAIN, 13));
        item.setAccelerator(KeyStroke.getKeyStroke(keyCode, modifiers));
        return item;
    }

    // ─────────────────────────────────────────────────────────
    // File Operations
    // ─────────────────────────────────────────────────────────

    private void openFile() {
        if (!confirmDiscardChanges()) return;

        JFileChooser chooser = new JFileChooser(compositionsDir);
        chooser.setDialogTitle("Open Composition");
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                "Notation Files (*" + ScoreFileFormat.FILE_EXTENSION + ")", "nota"));

        if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            loadFile(file);
        }
        scorePanel.requestFocusInWindow();
    }

    private void loadFile(File file) {
        try (FileInputStream fis = new FileInputStream(file)) {
            Score loaded = ScoreFileFormat.read(fis);
            score.replaceFrom(loaded);
            currentFile = file;
            String name = file.getName();
            if (name.endsWith(ScoreFileFormat.FILE_EXTENSION)) {
                name = name.substring(0, name.length() - ScoreFileFormat.FILE_EXTENSION.length());
            }
            currentFilename = name;
            setTitle("Notation — " + name);
            dirty = false;
            undoManager.clear();
            undoManager.saveState(score);
            mutedStaves.clear();
            rebuildTracksMenu();
            toolbar.setKeySignature(score.getPrimaryStaff().getKeySignature());
            toolbar.setTimeSignature(score.getPrimaryStaff().getTimeSignature());
            scorePanel.clearSelection();
            scorePanel.revalidate();
            scorePanel.repaint();
            updateStatus();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Error loading: " + ex.getMessage(),
                    "Open Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void saveFile() {
        if (currentFile != null && currentFilename != null) {
            // Save to existing file
            writeFile(currentFile);
        } else {
            // No current file, do Save As
            saveFileAs();
        }
        scorePanel.requestFocusInWindow();
    }

    private void saveFileAs() {
        JFileChooser chooser = new JFileChooser(compositionsDir);
        chooser.setDialogTitle("Save Composition");
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
                "Notation Files (*" + ScoreFileFormat.FILE_EXTENSION + ")", "nota"));

        if (currentFilename != null) {
            chooser.setSelectedFile(new File(compositionsDir, currentFilename + ScoreFileFormat.FILE_EXTENSION));
        }

        if (chooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File file = chooser.getSelectedFile();
            // Ensure .nota extension
            if (!file.getName().endsWith(ScoreFileFormat.FILE_EXTENSION)) {
                file = new File(file.getParentFile(), file.getName() + ScoreFileFormat.FILE_EXTENSION);
            }
            writeFile(file);
        }
        scorePanel.requestFocusInWindow();
    }

    private void writeFile(File file) {
        try (FileOutputStream fos = new FileOutputStream(file)) {
            ScoreFileFormat.write(score, fos);
            currentFile = file;
            String name = file.getName();
            if (name.endsWith(ScoreFileFormat.FILE_EXTENSION)) {
                name = name.substring(0, name.length() - ScoreFileFormat.FILE_EXTENSION.length());
            }
            currentFilename = name;
            setTitle("Notation — " + name);
            dirty = false;
            statusBar.updateInfo("Saved: " + name);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Error saving: " + ex.getMessage(),
                    "Save Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    // ─────────────────────────────────────────────────────────
    // New Composition
    // ─────────────────────────────────────────────────────────

    private void newComposition() {
        if (!confirmDiscardChanges()) return;

        String[] presets = {"Blank", "Piano", "String Quartet", "Band", "Guitar Tab"};
        String choice = (String) JOptionPane.showInputDialog(this,
                "Select a preset:", "New Composition",
                JOptionPane.PLAIN_MESSAGE, null, presets, "Blank");

        if (choice == null) {
            scorePanel.requestFocusInWindow();
            return;
        }

        Score newScore = new Score();
        TimeSignature ts = new TimeSignature(4, 4);

        switch (choice) {
            case "Blank" -> {
                Staff staff = new Staff(Staff.ClefType.TREBLE, ts, KeySignature.C_MAJOR);
                staff.setInstrumentName("Piano R.H.");
                staff.addMeasure();
                newScore.addStaffDirect(staff);
            }
            case "Piano" -> {
                Staff rh = new Staff(Staff.ClefType.TREBLE, ts, KeySignature.C_MAJOR);
                rh.setInstrumentName("Piano R.H.");
                rh.addMeasure();
                newScore.addStaffDirect(rh);
                Staff lh = new Staff(Staff.ClefType.BASS, ts, KeySignature.C_MAJOR);
                lh.setInstrumentName("Piano L.H.");
                lh.addMeasure();
                newScore.addStaffDirect(lh);
            }
            case "String Quartet" -> {
                for (String[] info : new String[][]{
                        {"Violin 1", "TREBLE"}, {"Violin 2", "TREBLE"},
                        {"Viola", "ALTO"}, {"Cello", "BASS"}}) {
                    Staff staff = new Staff(Staff.ClefType.valueOf(info[1]), ts, KeySignature.C_MAJOR);
                    staff.setInstrumentName(info[0]);
                    staff.addMeasure();
                    newScore.addStaffDirect(staff);
                }
            }
            case "Band" -> {
                Staff guitar1 = new Staff(Staff.ClefType.TREBLE, ts, KeySignature.C_MAJOR);
                guitar1.setInstrumentName("Guitar 1");
                guitar1.addMeasure();
                newScore.addStaffDirect(guitar1);
                Staff guitar2 = new Staff(Staff.ClefType.TREBLE, ts, KeySignature.C_MAJOR);
                guitar2.setInstrumentName("Guitar 2");
                guitar2.addMeasure();
                newScore.addStaffDirect(guitar2);
                Staff bassGuitar = new Staff(Staff.ClefType.BASS, ts, KeySignature.C_MAJOR);
                bassGuitar.setInstrumentName("Bass Guitar");
                bassGuitar.setTablature(true);
                bassGuitar.setStringCount(4);
                bassGuitar.setTuning(new int[]{43, 38, 33, 28});
                bassGuitar.addMeasure();
                newScore.addStaffDirect(bassGuitar);
                Staff drums = new Staff(Staff.ClefType.PERCUSSION, ts, KeySignature.C_MAJOR);
                drums.setInstrumentName("Drums");
                drums.addMeasure();
                newScore.addStaffDirect(drums);
                Staff vocal = new Staff(Staff.ClefType.TREBLE, ts, KeySignature.C_MAJOR);
                vocal.setInstrumentName("Voice");
                vocal.addMeasure();
                newScore.addStaffDirect(vocal);
            }
            case "Guitar Tab" -> {
                Staff guitar = new Staff(Staff.ClefType.TREBLE, ts, KeySignature.C_MAJOR);
                guitar.setInstrumentName("Guitar");
                guitar.setTablature(true);
                guitar.addMeasure();
                newScore.addStaffDirect(guitar);
            }
        }

        score.replaceFrom(newScore);
        currentFile = null;
        currentFilename = null;
        dirty = false;
        undoManager.clear();
        undoManager.saveState(score);
        mutedStaves.clear();
        rebuildTracksMenu();
        toolbar.setKeySignature(score.getPrimaryStaff().getKeySignature());
        toolbar.setTimeSignature(score.getPrimaryStaff().getTimeSignature());
        setTitle("Notation");
        sidePanel.clearContent();
        scorePanel.clearSelection();
        scorePanel.revalidate();
        scorePanel.repaint();
        updateStatus();
        scorePanel.requestFocusInWindow();
    }

    /**
     * If there are unsaved changes, asks the user whether to save.
     * Returns true if it's OK to proceed (user saved or chose not to save),
     * false if the user cancelled.
     */
    private boolean confirmDiscardChanges() {
        if (!dirty) return true;

        int result = JOptionPane.showConfirmDialog(this,
                "You have unsaved changes. Save before continuing?",
                "Unsaved Changes", JOptionPane.YES_NO_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);

        if (result == JOptionPane.YES_OPTION) {
            saveFile();
            return true;
        } else if (result == JOptionPane.NO_OPTION) {
            return true;
        } else {
            return false; // Cancel
        }
    }

    // ─────────────────────────────────────────────────────────
    // Settings Dialog
    // ─────────────────────────────────────────────────────────

    private void showSettingsDialog() {
        JDialog dialog = new JDialog(this, "Settings", true);
        dialog.setSize(500, 400);
        dialog.setLocationRelativeTo(this);
        dialog.setLayout(new BorderLayout());

        JPanel contentPanel = new JPanel(new BorderLayout());
        contentPanel.setBackground(RenderContext.BACKGROUND_COLOR);
        contentPanel.setBorder(BorderFactory.createEmptyBorder(30, 30, 30, 30));

        JLabel placeholderLabel = new JLabel("Settings will appear here.", SwingConstants.CENTER);
        placeholderLabel.setFont(new Font("SF Pro Text", Font.PLAIN, 14));
        placeholderLabel.setForeground(new Color(140, 140, 145));
        contentPanel.add(placeholderLabel, BorderLayout.CENTER);

        // Close button at bottom
        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonPanel.setBackground(RenderContext.TOOLBAR_BG);
        buttonPanel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, RenderContext.TOOLBAR_BORDER),
                BorderFactory.createEmptyBorder(8, 12, 8, 12)
        ));

        JButton closeButton = new JButton("Close");
        closeButton.setFont(new Font("SF Pro Text", Font.PLAIN, 12));
        closeButton.addActionListener(e -> dialog.dispose());
        buttonPanel.add(closeButton);

        dialog.add(contentPanel, BorderLayout.CENTER);
        dialog.add(buttonPanel, BorderLayout.SOUTH);

        dialog.setVisible(true);
        scorePanel.requestFocusInWindow();
    }

    // ─────────────────────────────────────────────────────────
    // Callbacks
    // ─────────────────────────────────────────────────────────

    private void wireCallbacks() {
        // Duration changed
        toolbar.setOnDurationChanged(duration -> {
            scorePanel.setSelectedDuration(duration);
            changeSelectedElementDuration(duration);
            updateStatus();
            scorePanel.requestFocusInWindow();
        });

        // Tie action — apply tie to selected note
        toolbar.setOnTieToggled(() -> {
            String error = scorePanel.applyTieToSelected();
            if (error != null) {
                statusBar.updateInfo(error);
            }
            // Deselect the toggle since it's now an action, not a mode
            toolbar.setTieMode(false);
            scorePanel.setTieMode(false);
            scorePanel.requestFocusInWindow();
        });

        // Rest toggle
        toolbar.setOnRestToggled(() -> {
            scorePanel.setRestMode(toolbar.isRestMode());
            updateStatus();
            scorePanel.requestFocusInWindow();
        });

        // Accidental changed
        toolbar.setOnAccidentalChanged(acc -> {
            scorePanel.setSelectedAccidental(acc);
            updateStatus();
            scorePanel.requestFocusInWindow();
        });

        // Add measure (add to ALL staves)
        toolbar.setOnAddMeasure(() -> {
            score.addMeasureToAll();
            scorePanel.revalidate();
            scorePanel.repaint();
            updateStatus();
            scorePanel.requestFocusInWindow();
        });

        // Triplet action — creates a complete triplet group (note + 2 fill rests)
        toolbar.setOnTripletToggled(() -> {
            NoteOrRest selected = scorePanel.getSelectedElement();
            int si = scorePanel.getSelectedStaffIndex();
            int mi = scorePanel.getSelectedMeasureIndex();
            int ei = scorePanel.getSelectedElementIndex();
            if (selected != null && si >= 0 && mi >= 0 && ei >= 0) {
                Staff staff = score.getStaff(si);
                Measure measure = staff.getMeasure(mi);
                boolean isTriplet = false;
                Duration d = selected.getDuration();

                if (selected instanceof Note note) {
                    isTriplet = note.isTriplet();
                } else if (selected instanceof Chord chord) {
                    isTriplet = chord.isTriplet();
                } else if (selected instanceof TabNote tabNote) {
                    isTriplet = tabNote.isTriplet();
                } else {
                    scorePanel.requestFocusInWindow();
                    return; // Don't apply triplets to rests directly
                }

                if (isTriplet) {
                    // Untoggle: remove the triplet flag and adjacent triplet rests
                    if (selected instanceof Note note) note.setTriplet(false);
                    else if (selected instanceof Chord chord) chord.setTriplet(false);
                    else if (selected instanceof TabNote tabNote) tabNote.setTriplet(false);
                    removeTripletFillRests(measure, ei, d);
                } else {
                    // Toggle on: mark as triplet and insert 2 triplet rests after it
                    if (selected instanceof Note note) note.setTriplet(true);
                    else if (selected instanceof Chord chord) chord.setTriplet(true);
                    else if (selected instanceof TabNote tabNote) tabNote.setTriplet(true);
                    for (int r = 0; r < 2; r++) {
                        Rest tripletRest = new Rest(d);
                        tripletRest.setTriplet(true);
                        measure.insertElementAt(ei + 1 + r, tripletRest);
                    }
                }
                scorePanel.clearSelection();
                scorePanel.repaint();
                updateStatus();
            }
            scorePanel.requestFocusInWindow();
        });

        // Key signature changed
        toolbar.setOnKeySignatureChanged(keySig -> {
            // Apply to all staves
            for (Staff staff : score.getStaves()) {
                staff.setKeySignature(keySig);
            }
            scorePanel.revalidate();
            scorePanel.repaint();
            updateStatus();
            scorePanel.requestFocusInWindow();
        });

        // Time signature changed
        toolbar.setOnTimeSignatureChanged(ts -> {
            for (Staff staff : score.getStaves()) {
                staff.setTimeSignature(ts);
            }
            scorePanel.revalidate();
            scorePanel.repaint();
            updateStatus();
            scorePanel.requestFocusInWindow();
        });

        // Dotted toggle
        toolbar.setOnDottedToggled(() -> {
            toggleDottedOnSelected();
            scorePanel.requestFocusInWindow();
        });

        // Metronome toggle
        toolbar.setOnMetronomeToggled(() -> {
            scorePanel.setMetronomeEnabled(toolbar.isMetronomeEnabled());
            scorePanel.requestFocusInWindow();
        });

        // Delete
        toolbar.setOnDelete(() -> {
            if (scorePanel.hasSelection()) {
                scorePanel.deleteSelectedElement();
            } else {
                scorePanel.deleteLastNote();
            }
            scorePanel.requestFocusInWindow();
        });

        // Add Instrument
        toolbar.setOnAddInstrument(() -> {
            showAddInstrumentDialog();
            scorePanel.requestFocusInWindow();
        });

        // Staff selected (clicking a note or instrument label) — show settings in side panel
        scorePanel.setOnStaffSelected(staffIndex -> {
            if (staffIndex >= 0 && staffIndex < score.staffCount()) {
                sidePanel.showInstrumentSettings(score.getStaff(staffIndex), staffIndex);
            }
        });

        // Side panel: instrument name changed
        sidePanel.setOnInstrumentNameChanged((staffIndex, newName) -> {
            if (staffIndex >= 0 && staffIndex < score.staffCount()) {
                score.getStaff(staffIndex).setInstrumentName(newName);
                scorePanel.repaint();
                updateStatus();
            }
        });

        // Side panel: per-staff key signature changed
        sidePanel.setOnKeySignatureChanged((staffIndex, keySig) -> {
            if (staffIndex >= 0 && staffIndex < score.staffCount()) {
                score.getStaff(staffIndex).setKeySignature(keySig);
                scorePanel.repaint();
                updateStatus();
            }
        });

        // Side panel: tablature mode toggled
        sidePanel.setOnTablatureChanged((staffIndex, tablature) -> {
            if (staffIndex >= 0 && staffIndex < score.staffCount()) {
                Staff staff = score.getStaff(staffIndex);
                if (tablature != staff.isTablature()) {
                    // Clear existing notes when switching modes
                    for (int i = 0; i < staff.measureCount(); i++) {
                        Measure m = staff.getMeasure(i);
                        while (m.elementCount() > 0) {
                            m.removeElementAt(0);
                        }
                    }
                    staff.setTablature(tablature);
                    scorePanel.clearSelection();
                    scorePanel.revalidate();
                    scorePanel.repaint();
                    updateStatus();
                }
            }
        });

        // Side panel: tuning changed
        sidePanel.setOnTuningChanged((staffIndex, tuning) -> {
            if (staffIndex >= 0 && staffIndex < score.staffCount()) {
                score.getStaff(staffIndex).setTuning(tuning);
            }
        });

        // Side panel: remove instrument
        sidePanel.setOnRemoveInstrument(staffIndex -> {
            if (staffIndex >= 0 && staffIndex < score.staffCount() && score.staffCount() > 1) {
                String name = score.getStaff(staffIndex).getInstrumentName();
                int confirm = JOptionPane.showConfirmDialog(this,
                        "Remove \"" + (name != null && !name.isEmpty() ? name : "Staff " + (staffIndex + 1)) + "\"?",
                        "Remove Instrument", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
                if (confirm == JOptionPane.YES_OPTION) {
                    score.removeStaff(staffIndex);
                    rebuildTracksMenu();
                    sidePanel.clearContent();
                    scorePanel.clearSelection();
                    scorePanel.revalidate();
                    scorePanel.repaint();
                    updateStatus();
                }
            } else if (score.staffCount() <= 1) {
                JOptionPane.showMessageDialog(this,
                        "Cannot remove the last staff.",
                        "Remove Instrument", JOptionPane.WARNING_MESSAGE);
            }
        });

        // Add Piano L.H. (from the clickable button on the score)
        scorePanel.setOnAddPianoLH(staffIndex -> {
            TimeSignature ts = score.getPrimaryStaff().getTimeSignature();
            score.addPianoLeftHand(staffIndex, ts);
            rebuildTracksMenu();
            scorePanel.revalidate();
            scorePanel.repaint();
            updateStatus();
        });

        // Tempo marker clicked
        scorePanel.setOnTempoClicked(() -> {
            String input = JOptionPane.showInputDialog(this,
                    "Enter tempo (BPM):", String.valueOf(score.getTempo()));
            if (input != null) {
                try {
                    int newTempo = Integer.parseInt(input.trim());
                    if (newTempo >= 20 && newTempo <= 400) {
                        score.setTempo(newTempo);
                        scorePanel.repaint();
                        updateStatus();
                    } else {
                        JOptionPane.showMessageDialog(this,
                                "Tempo must be between 20 and 400 BPM.",
                                "Invalid Tempo", JOptionPane.WARNING_MESSAGE);
                    }
                } catch (NumberFormatException ex) {
                    JOptionPane.showMessageDialog(this,
                            "Please enter a valid number.",
                            "Invalid Input", JOptionPane.WARNING_MESSAGE);
                }
            }
            scorePanel.requestFocusInWindow();
        });

        // Selection changed — sync toolbar to selected element's duration
        scorePanel.setOnSelectionChanged(() -> {
            NoteOrRest sel = scorePanel.getSelectedElement();
            if (sel == null && scorePanel.getSelectedElementIndex() < 0
                    && scorePanel.getSelectedElementIndex() != Integer.MIN_VALUE) {
                sel = scorePanel.getAutoRestElement();
            }
            if (sel != null) {
                toolbar.selectDuration(sel.getDuration());
                scorePanel.setSelectedDuration(sel.getDuration());
            }
            updateStatus();
        });

        // Score changed
        scorePanel.setOnScoreChanged(() -> {
            undoManager.saveState(score);
            dirty = true;
            updateStatus();
        });

        // Keyboard handler
        KeyboardHandler keyHandler = new KeyboardHandler(new KeyboardHandler.KeyActions() {
            @Override
            public void setDuration(Duration duration) {
                scorePanel.setSelectedDuration(duration);
                toolbar.selectDuration(duration);
                changeSelectedElementDuration(duration);
                updateStatus();
            }

            @Override
            public void toggleTieMode() {
                String error = scorePanel.applyTieToSelected();
                if (error != null) {
                    statusBar.updateInfo(error);
                }
                toolbar.setTieMode(false);
                scorePanel.setTieMode(false);
            }

            @Override
            public void toggleRestMode() {
                toolbar.setRestMode(!toolbar.isRestMode());
                scorePanel.setRestMode(toolbar.isRestMode());
                updateStatus();
            }

            @Override
            public void deleteLastNote() {
                if (scorePanel.hasSelection()) {
                    scorePanel.deleteSelectedElement();
                } else {
                    scorePanel.deleteLastNote();
                }
            }

            @Override
            public void setAccidental(Accidental accidental) {
                scorePanel.setSelectedAccidental(accidental);
                toolbar.setAccidental(accidental);
                updateStatus();
            }

            @Override
            public void togglePlayback() {
                scorePanel.togglePlayback();
            }

            @Override
            public boolean handleTabFretKey(int keyCode, char keyChar) {
                return scorePanel.handleTabFretKey(keyCode, keyChar);
            }

            @Override
            public void navigateLeft() { scorePanel.navigateLeft(); }

            @Override
            public void navigateRight() { scorePanel.navigateRight(); }

            @Override
            public void navigateUp() { scorePanel.navigateUp(); }

            @Override
            public void navigateDown() { scorePanel.navigateDown(); }

            @Override
            public void undo() { MainFrame.this.undo(); }

            @Override
            public void redo() { MainFrame.this.redo(); }

            @Override
            public void cut() { MainFrame.this.cut(); }

            @Override
            public void copy() { MainFrame.this.copy(); }

            @Override
            public void paste() { MainFrame.this.paste(); }

            @Override
            public void toggleDotted() { toggleDottedOnSelected(); }

            @Override
            public void toggleMetronome() {
                toolbar.setMetronomeEnabled(!toolbar.isMetronomeEnabled());
                scorePanel.setMetronomeEnabled(toolbar.isMetronomeEnabled());
            }
        });
        scorePanel.addKeyListener(keyHandler);

        // Side panel: capo changed
        sidePanel.setOnCapoChanged((staffIndex, capo) -> {
            if (staffIndex >= 0 && staffIndex < score.staffCount()) {
                score.getStaff(staffIndex).setCapo(capo);
                dirty = true;
                scorePanel.repaint();
            }
        });
    }

    private void showAddInstrumentDialog() {
        String[] instruments = {
                "Piano", "Violin", "Viola", "Cello", "Double Bass",
                "Flute", "Oboe", "Clarinet", "Bassoon",
                "Trumpet", "French Horn", "Trombone", "Tuba",
                "Guitar", "Bass Guitar", "Harp", "Voice", "Drums"
        };

        JPopupMenu popup = new JPopupMenu();
        popup.setBackground(new Color(245, 245, 247));

        for (String instrument : instruments) {
            JMenuItem item = new JMenuItem(instrument);
            item.setFont(new Font("SF Pro Text", Font.PLAIN, 12));
            item.addActionListener(e -> {
                addInstrument(instrument);
            });
            popup.add(item);
        }

        // Show popup near the add instrument button
        Component addBtn = toolbar.getAddInstrumentButton();
        if (addBtn != null) {
            popup.show(addBtn, 0, addBtn.getHeight());
        }
    }

    private void addInstrument(String instrumentName) {
        TimeSignature ts = score.getPrimaryStaff().getTimeSignature();

        // Determine clef based on instrument
        Staff.ClefType clef = Staff.ClefType.TREBLE;
        switch (instrumentName) {
            case "Cello", "Double Bass", "Bassoon", "Trombone", "Tuba", "Bass Guitar" -> clef = Staff.ClefType.BASS;
            case "Viola" -> clef = Staff.ClefType.ALTO;
            case "Drums" -> clef = Staff.ClefType.PERCUSSION;
        }

        String label = instrumentName;
        if (instrumentName.equals("Piano")) {
            label = "Piano R.H.";
        }

        score.addInstrumentStaff(clef, ts, label);

        // Set up bass guitar as 4-string tablature
        if (instrumentName.equals("Bass Guitar")) {
            Staff newStaff = score.getStaff(score.staffCount() - 1);
            newStaff.setTablature(true);
            newStaff.setStringCount(4);
            newStaff.setTuning(new int[]{43, 38, 33, 28}); // G2, D2, A1, E1
        }

        dirty = true;
        rebuildTracksMenu();
        scorePanel.revalidate();
        scorePanel.repaint();
        updateStatus();
    }

    /**
     * Changes the duration of the currently selected element, replacing it in the measure.
     */
    private void changeSelectedElementDuration(Duration newDuration) {
        if (!scorePanel.hasSelection()) return;
        int si = scorePanel.getSelectedStaffIndex();
        int mi = scorePanel.getSelectedMeasureIndex();
        int ei = scorePanel.getSelectedElementIndex();
        if (si >= score.staffCount()) return;
        Staff staff = score.getStaff(si);
        if (mi >= staff.measureCount()) return;
        Measure measure = staff.getMeasure(mi);

        NoteOrRest element;
        if (ei >= 0) {
            if (ei >= measure.elementCount()) return;
            element = measure.getElements().get(ei);
        } else {
            // Auto-rest selected — look up from layout
            element = scorePanel.getAutoRestElement();
            if (element == null) return;
        }

        if (element.getDuration() == newDuration) return;

        // Check if the new duration fits (accounting for the current element's beats)
        double availableBeats = ei >= 0 ? measure.remainingBeats() + element.getBeats() : measure.remainingBeats();
        double newBeats = newDuration.getBeats();
        if (element instanceof Note n && n.isTriplet()) newBeats = newBeats * 2.0 / 3.0;
        if (element instanceof Rest r && r.isTriplet()) newBeats = newBeats * 2.0 / 3.0;
        if (newBeats > availableBeats + 0.001) return;

        // Create replacement with same properties but new duration
        NoteOrRest replacement;
        if (element instanceof Note note) {
            Note newNote = new Note(note.getPitch(), newDuration);
            newNote.setTriplet(note.isTriplet());
            newNote.setTiedToNext(note.isTiedToNext());
            newNote.setTiedFromPrevious(note.isTiedFromPrevious());
            newNote.setDrumVoiceIndex(note.getDrumVoiceIndex());
            replacement = newNote;
        } else if (element instanceof Rest rest) {
            Rest newRest = new Rest(newDuration);
            newRest.setTriplet(rest.isTriplet());
            replacement = newRest;
        } else if (element instanceof Chord chord) {
            Chord newChord = new Chord(chord.getPitches(), newDuration);
            newChord.setTriplet(chord.isTriplet());
            newChord.setTiedToNext(chord.isTiedToNext());
            newChord.setTiedFromPrevious(chord.isTiedFromPrevious());
            replacement = newChord;
        } else if (element instanceof TabNote tabNote) {
            TabNote newTab = new TabNote(tabNote.getEntries(), newDuration);
            newTab.setTriplet(tabNote.isTriplet());
            replacement = newTab;
        } else {
            return;
        }

        undoManager.saveState(score);
        if (ei >= 0) {
            measure.replaceElementAt(ei, replacement);
        } else {
            // Auto-rest — add a real element to the measure
            measure.addElement(replacement);
            // Update selection to point to the new real element
            scorePanel.selectElementPublic(si, mi, measure.elementCount() - 1);
        }
        dirty = true;
        scorePanel.repaint();
        updateStatus();
    }

    // ─────────────────────────────────────────────────────────
    // Undo / Redo / Clipboard
    // ─────────────────────────────────────────────────────────

    private void undo() {
        if (!undoManager.canUndo()) return;
        undoManager.undo(score);
        scorePanel.clearSelection();
        dirty = true;
        scorePanel.revalidate();
        scorePanel.repaint();
        updateStatus();
    }

    private void redo() {
        if (!undoManager.canRedo()) return;
        undoManager.redo(score);
        scorePanel.clearSelection();
        dirty = true;
        scorePanel.revalidate();
        scorePanel.repaint();
        updateStatus();
    }

    private void copy() {
        java.util.List<NoteOrRest> elements = scorePanel.getSelectedElements();
        if (elements.isEmpty()) return;
        clipboard.set(elements);
    }

    private void cut() {
        java.util.List<NoteOrRest> elements = scorePanel.getSelectedElements();
        if (elements.isEmpty()) return;
        clipboard.set(elements);
        scorePanel.deleteSelectedElement();
    }

    private void paste() {
        if (clipboard.isEmpty()) return;
        java.util.List<NoteOrRest> elements = clipboard.get();

        int staffIdx = scorePanel.hasSelection()
                ? scorePanel.getSelectedStaffIndex()
                : scorePanel.getActiveStaffIndex();
        if (staffIdx < 0 || staffIdx >= score.staffCount()) return;
        Staff staff = score.getStaff(staffIdx);

        // Find insertion measure: after current selection, or last non-full measure
        int measureIdx;
        int insertAfter; // element index to insert after (-1 = append)
        if (scorePanel.hasSelection()) {
            if (scorePanel.hasRangeSelection()) {
                int[] range = scorePanel.getSelectionRange();
                measureIdx = range[2]; // end measure
                insertAfter = range[3]; // end element
            } else {
                measureIdx = scorePanel.getSelectedMeasureIndex();
                insertAfter = scorePanel.getSelectedElementIndex();
            }
        } else {
            measureIdx = staff.measureCount() - 1;
            insertAfter = staff.getMeasure(measureIdx).elementCount() - 1;
        }

        if (measureIdx < 0 || measureIdx >= staff.measureCount()) return;

        undoManager.saveState(score);
        Measure measure = staff.getMeasure(measureIdx);
        int insertIdx = (insertAfter >= 0) ? insertAfter + 1 : measure.elementCount();
        int firstPastedMeasure = measureIdx;
        int firstPastedElement = insertIdx;

        for (NoteOrRest element : elements) {
            if (!measure.canAdd(element.getDuration())) {
                // Try next measure
                measureIdx++;
                if (measureIdx >= staff.measureCount()) break;
                measure = staff.getMeasure(measureIdx);
                insertIdx = 0;
                if (!measure.canAdd(element.getDuration())) break;
            }
            measure.insertElementAt(insertIdx, element);
            insertIdx++;
        }

        scorePanel.clearSelection();
        // Select the first pasted element
        if (firstPastedElement < staff.getMeasure(firstPastedMeasure).elementCount()) {
            scorePanel.selectElementPublic(staffIdx, firstPastedMeasure, firstPastedElement);
        }
        dirty = true;
        scorePanel.repaint();
        updateStatus();
    }

    /**
     * Toggles the dotted flag on the currently selected element.
     */
    private void toggleDottedOnSelected() {
        NoteOrRest selected = scorePanel.getSelectedElement();
        if (selected == null) return;

        if (selected instanceof Note note) {
            note.setDotted(!note.isDotted());
        } else if (selected instanceof Rest rest) {
            rest.setDotted(!rest.isDotted());
        } else if (selected instanceof Chord chord) {
            chord.setDotted(!chord.isDotted());
        } else if (selected instanceof TabNote tabNote) {
            tabNote.setDotted(!tabNote.isDotted());
        }
        undoManager.saveState(score);
        dirty = true;
        scorePanel.repaint();
        updateStatus();
    }

    /**
     * Removes triplet fill rests adjacent to the note at the given index.
     */
    private void removeTripletFillRests(Measure measure, int noteIndex, Duration duration) {
        int removed = 0;
        int checkIdx = noteIndex + 1;
        while (removed < 2 && checkIdx < measure.elementCount()) {
            NoteOrRest elem = measure.getElements().get(checkIdx);
            if (elem instanceof Rest rest && rest.isTriplet() && rest.getDuration() == duration) {
                measure.removeElementAt(checkIdx);
                removed++;
            } else {
                break;
            }
        }
    }

    private void updateStatus() {
        int totalMeasures = 0;
        int totalNotes = 0;
        for (Staff staff : score.getStaves()) {
            totalMeasures = Math.max(totalMeasures, staff.measureCount());
            for (int i = 0; i < staff.measureCount(); i++) {
                totalNotes += staff.getMeasure(i).elementCount();
            }
        }

        String keySigName = score.getPrimaryStaff().getKeySignature().getDisplayName();
        String selInfo = scorePanel.hasSelection() ? " | Selected" : "";
        String staffInfo = score.staffCount() > 1 ? " | Staves: " + score.staffCount() : "";
        String info = String.format("Measures: %d | Notes: %d | %s%s%s",
                totalMeasures, totalNotes, keySigName, staffInfo, selInfo);
        statusBar.updateInfo(info);
        statusBar.updateMode(
                scorePanel.getSelectedDuration(),
                scorePanel.isTieMode(),
                scorePanel.isRestMode(),
                scorePanel.getSelectedAccidental()
        );
    }
}
