package com.notation.ui;

import com.notation.model.*;
import com.notation.rendering.RenderContext;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;

/**
 * An expandable vertical panel on the right side of the screen.
 * Shows instrument settings when a staff is selected.
 */
public class SidePanel extends JPanel {

    private static final int COLLAPSED_WIDTH = 24;
    private static final int EXPANDED_WIDTH = 260;
    private static final int TAB_HEIGHT = 60;

    private boolean expanded = false;
    private final JPanel contentPanel;
    private final JPanel tabPanel;

    // Callbacks
    private BiConsumer<Integer, String> onInstrumentNameChanged;
    private BiConsumer<Integer, KeySignature> onKeySignatureChanged;
    private BiConsumer<Integer, Boolean> onTablatureChanged;
    private BiConsumer<Integer, int[]> onTuningChanged;
    private BiConsumer<Integer, Integer> onCapoChanged;
    private IntConsumer onRemoveInstrument;

    // Current staff being displayed
    private int currentStaffIndex = -1;

    // Note names for tuning display
    private static final String[] ALL_NOTES = {
            "C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"
    };

    public SidePanel() {
        setLayout(new BorderLayout());
        setBackground(RenderContext.TOOLBAR_BG);
        setBorder(BorderFactory.createMatteBorder(0, 1, 0, 0, RenderContext.TOOLBAR_BORDER));

        tabPanel = createTabPanel();

        contentPanel = new JPanel(new BorderLayout());
        contentPanel.setBackground(RenderContext.TOOLBAR_BG);
        contentPanel.setVisible(false);

        add(tabPanel, BorderLayout.WEST);
        add(contentPanel, BorderLayout.CENTER);

        updateSize();
    }

    public void setOnInstrumentNameChanged(BiConsumer<Integer, String> callback) {
        this.onInstrumentNameChanged = callback;
    }

    public void setOnKeySignatureChanged(BiConsumer<Integer, KeySignature> callback) {
        this.onKeySignatureChanged = callback;
    }

    public void setOnTablatureChanged(BiConsumer<Integer, Boolean> callback) {
        this.onTablatureChanged = callback;
    }

    public void setOnTuningChanged(BiConsumer<Integer, int[]> callback) {
        this.onTuningChanged = callback;
    }

    public void setOnCapoChanged(BiConsumer<Integer, Integer> callback) {
        this.onCapoChanged = callback;
    }

    public void setOnRemoveInstrument(IntConsumer callback) {
        this.onRemoveInstrument = callback;
    }

    /**
     * Shows instrument settings for the given staff. Auto-expands the panel.
     */
    public void showInstrumentSettings(Staff staff, int staffIndex) {
        currentStaffIndex = staffIndex;
        contentPanel.removeAll();

        JPanel settings = new JPanel();
        settings.setLayout(new BoxLayout(settings, BoxLayout.Y_AXIS));
        settings.setBackground(RenderContext.TOOLBAR_BG);
        settings.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));

        // Title
        JLabel title = new JLabel("Instrument Settings");
        title.setFont(new Font("SF Pro Text", Font.BOLD, 13));
        title.setForeground(new Color(30, 30, 30));
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        settings.add(title);
        settings.add(Box.createVerticalStrut(16));

        // Instrument name
        settings.add(createFieldLabel("Name"));
        settings.add(Box.createVerticalStrut(4));

        JTextField nameField = new JTextField(staff.getInstrumentName() != null ? staff.getInstrumentName() : "");
        nameField.setFont(new Font("SF Pro Text", Font.PLAIN, 12));
        nameField.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        nameField.setAlignmentX(Component.LEFT_ALIGNMENT);

        Runnable commitName = () -> {
            String newName = nameField.getText().trim();
            if (!newName.isEmpty() && onInstrumentNameChanged != null) {
                onInstrumentNameChanged.accept(staffIndex, newName);
            }
        };
        nameField.addActionListener(e -> commitName.run());
        nameField.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                commitName.run();
            }
        });
        settings.add(nameField);
        settings.add(Box.createVerticalStrut(14));

        // Clef (read-only)
        settings.add(createFieldLabel("Clef"));
        settings.add(Box.createVerticalStrut(4));

        String clefName = switch (staff.getClef()) {
            case TREBLE -> "Treble";
            case BASS -> "Bass";
            case ALTO -> "Alto";
            case PERCUSSION -> "Percussion";
        };
        JLabel clefValue = new JLabel(clefName);
        clefValue.setFont(new Font("SF Pro Text", Font.PLAIN, 12));
        clefValue.setForeground(new Color(80, 80, 85));
        clefValue.setAlignmentX(Component.LEFT_ALIGNMENT);
        settings.add(clefValue);
        settings.add(Box.createVerticalStrut(14));

        // Key Signature (per-staff)
        settings.add(createFieldLabel("Key Signature"));
        settings.add(Box.createVerticalStrut(4));

        JComboBox<KeySignature> keySigCombo = new JComboBox<>(KeySignature.values());
        keySigCombo.setSelectedItem(staff.getKeySignature());
        keySigCombo.setFont(new Font("SF Pro Text", Font.PLAIN, 12));
        keySigCombo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        keySigCombo.setAlignmentX(Component.LEFT_ALIGNMENT);
        keySigCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                                                          int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof KeySignature ks) {
                    setText(ks.getDisplayName());
                }
                return this;
            }
        });
        keySigCombo.addActionListener(e -> {
            KeySignature selected = (KeySignature) keySigCombo.getSelectedItem();
            if (selected != null && onKeySignatureChanged != null) {
                onKeySignatureChanged.accept(staffIndex, selected);
            }
        });
        settings.add(keySigCombo);
        settings.add(Box.createVerticalStrut(14));

        // Tablature toggle (only for guitar-like instruments)
        String instrName = staff.getInstrumentName() != null ? staff.getInstrumentName().toLowerCase() : "";
        boolean isStringInstrument = instrName.contains("guitar") || instrName.contains("bass") || staff.isTablature();

        if (isStringInstrument) {
            settings.add(createFieldLabel("Display"));
            settings.add(Box.createVerticalStrut(4));

            JCheckBox tabCheckbox = new JCheckBox("Tablature Mode");
            tabCheckbox.setFont(new Font("SF Pro Text", Font.PLAIN, 12));
            tabCheckbox.setBackground(RenderContext.TOOLBAR_BG);
            tabCheckbox.setSelected(staff.isTablature());
            tabCheckbox.setAlignmentX(Component.LEFT_ALIGNMENT);

            // Tuning panel (shown only when tablature is active)
            JPanel tuningPanel = createTuningPanel(staff, staffIndex);
            tuningPanel.setVisible(staff.isTablature());

            // Capo panel (shown only when tablature is active)
            JPanel capoPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
            capoPanel.setBackground(RenderContext.TOOLBAR_BG);
            capoPanel.setAlignmentX(Component.LEFT_ALIGNMENT);
            capoPanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
            capoPanel.setVisible(staff.isTablature());

            JLabel capoLabel = createFieldLabel("Capo");
            SpinnerNumberModel capoModel = new SpinnerNumberModel(staff.getCapo(), 0, 12, 1);
            JSpinner capoSpinner = new JSpinner(capoModel);
            capoSpinner.setFont(new Font("SF Pro Text", Font.PLAIN, 12));
            capoSpinner.setPreferredSize(new Dimension(60, 24));
            capoSpinner.addChangeListener(e2 -> {
                int capoVal = (Integer) capoSpinner.getValue();
                if (onCapoChanged != null) {
                    onCapoChanged.accept(staffIndex, capoVal);
                }
            });
            capoPanel.add(capoLabel);
            capoPanel.add(capoSpinner);

            tabCheckbox.addActionListener(e -> {
                boolean isTablature = tabCheckbox.isSelected();
                tuningPanel.setVisible(isTablature);
                capoPanel.setVisible(isTablature);
                if (onTablatureChanged != null) {
                    onTablatureChanged.accept(staffIndex, isTablature);
                }
                settings.revalidate();
            });

            settings.add(tabCheckbox);
            settings.add(Box.createVerticalStrut(8));
            settings.add(tuningPanel);
            settings.add(Box.createVerticalStrut(6));
            settings.add(capoPanel);
            settings.add(Box.createVerticalStrut(14));
        }

        // Separator before remove button
        JSeparator sep = new JSeparator();
        sep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        sep.setAlignmentX(Component.LEFT_ALIGNMENT);
        settings.add(sep);
        settings.add(Box.createVerticalStrut(10));

        // Remove instrument button
        JButton removeBtn = new JButton("Remove Instrument");
        removeBtn.setFont(new Font("SF Pro Text", Font.PLAIN, 11));
        removeBtn.setForeground(new Color(200, 50, 50));
        removeBtn.setAlignmentX(Component.LEFT_ALIGNMENT);
        removeBtn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 28));
        removeBtn.addActionListener(e -> {
            if (onRemoveInstrument != null) {
                onRemoveInstrument.accept(staffIndex);
            }
        });
        settings.add(removeBtn);

        // Filler
        settings.add(Box.createVerticalGlue());

        JScrollPane scrollPane = new JScrollPane(settings,
                JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.setBorder(BorderFactory.createEmptyBorder());
        contentPanel.add(scrollPane, BorderLayout.CENTER);

        contentPanel.revalidate();
        contentPanel.repaint();
    }

    /**
     * Creates the tuning configuration panel with per-string note selectors.
     */
    private JPanel createTuningPanel(Staff staff, int staffIndex) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBackground(RenderContext.TOOLBAR_BG);
        panel.setAlignmentX(Component.LEFT_ALIGNMENT);

        panel.add(createFieldLabel("Tuning"));
        panel.add(Box.createVerticalStrut(4));

        int stringCount = staff.getStringCount();
        int[] tuning = staff.getTuning();

        // Build note options: MIDI 24 (C1) to MIDI 84 (C6)
        String[] noteOptions = new String[61];
        for (int midi = 24; midi <= 84; midi++) {
            noteOptions[midi - 24] = midiToNoteName(midi);
        }

        for (int s = 0; s < stringCount; s++) {
            final int stringNum = s + 1;

            JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 1));
            row.setBackground(RenderContext.TOOLBAR_BG);
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));

            String labelText = "String " + stringNum;
            if (s < tuning.length) {
                labelText = stringNum + " (" + midiToNoteName(tuning[s]) + ")";
            }
            JLabel strLabel = new JLabel(labelText);
            strLabel.setFont(new Font("SF Pro Text", Font.PLAIN, 10));
            strLabel.setPreferredSize(new Dimension(72, 20));

            JComboBox<String> noteCombo = new JComboBox<>(noteOptions);
            noteCombo.setFont(new Font("SF Pro Text", Font.PLAIN, 10));
            noteCombo.setPreferredSize(new Dimension(70, 22));

            // Select current tuning
            if (s < tuning.length) {
                int currentMidi = tuning[s];
                if (currentMidi >= 24 && currentMidi <= 84) {
                    noteCombo.setSelectedIndex(currentMidi - 24);
                }
            }

            noteCombo.addActionListener(e -> {
                int selectedIdx = noteCombo.getSelectedIndex();
                if (selectedIdx >= 0) {
                    int newMidi = selectedIdx + 24;
                    staff.setStringTuning(stringNum, newMidi);
                    if (onTuningChanged != null) {
                        onTuningChanged.accept(staffIndex, staff.getTuning());
                    }
                }
            });

            row.add(strLabel);
            row.add(noteCombo);
            panel.add(row);
        }

        return panel;
    }

    /** Converts a MIDI number to a note name like "E4" or "C#3". */
    private static String midiToNoteName(int midi) {
        int noteIndex = midi % 12;
        int octave = (midi / 12) - 1;
        return ALL_NOTES[noteIndex] + octave;
    }

    private JLabel createFieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(new Font("SF Pro Text", Font.BOLD, 11));
        label.setForeground(new Color(100, 100, 105));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    /** Clears the content panel (e.g., when the displayed staff is removed). */
    public void clearContent() {
        currentStaffIndex = -1;
        contentPanel.removeAll();
        contentPanel.revalidate();
        contentPanel.repaint();
    }

    private JPanel createTabPanel() {
        JPanel panel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g;
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                int w = getWidth();
                int h = getHeight();

                g2.setColor(getBackground());
                g2.fillRect(0, 0, w, h);

                g2.setColor(new Color(120, 120, 125));
                int arrowSize = 6;
                int cx = w / 2;
                int cy = h / 2;

                int[] xPoints, yPoints;
                if (expanded) {
                    xPoints = new int[]{cx - arrowSize / 2, cx + arrowSize / 2, cx - arrowSize / 2};
                    yPoints = new int[]{cy - arrowSize, cy, cy + arrowSize};
                } else {
                    xPoints = new int[]{cx + arrowSize / 2, cx - arrowSize / 2, cx + arrowSize / 2};
                    yPoints = new int[]{cy - arrowSize, cy, cy + arrowSize};
                }
                g2.fillPolygon(xPoints, yPoints, 3);
            }
        };
        panel.setPreferredSize(new Dimension(COLLAPSED_WIDTH, TAB_HEIGHT));
        panel.setBackground(RenderContext.TOOLBAR_BG);
        panel.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        panel.setToolTipText("Expand/Collapse Panel");

        panel.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                toggleExpanded();
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                panel.setBackground(RenderContext.BUTTON_HOVER);
                panel.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                panel.setBackground(RenderContext.TOOLBAR_BG);
                panel.repaint();
            }
        });

        return panel;
    }

    private void toggleExpanded() {
        expanded = !expanded;
        contentPanel.setVisible(expanded);
        updateSize();
        tabPanel.repaint();
        revalidate();

        Container parent = getParent();
        if (parent != null) {
            parent.revalidate();
            parent.repaint();
        }
    }

    private void updateSize() {
        int width = expanded ? EXPANDED_WIDTH : COLLAPSED_WIDTH;
        setPreferredSize(new Dimension(width, 0));
        setMinimumSize(new Dimension(width, 0));
        setMaximumSize(new Dimension(width, Integer.MAX_VALUE));
    }

    public boolean isExpanded() {
        return expanded;
    }

    public JPanel getContentPanel() {
        return contentPanel;
    }
}
