package com.notation.ui;

import com.notation.model.Accidental;
import com.notation.model.Duration;
import com.notation.model.KeySignature;
import com.notation.model.TimeSignature;
import com.notation.rendering.RenderContext;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

public class Toolbar extends JPanel {

    private final ButtonGroup durationGroup = new ButtonGroup();
    private final DurationButton[] durationButtons;
    private final StyledToggleButton tieButton;
    private final StyledToggleButton restButton;
    private final JButton tripletButton;
    private final StyledToggleButton sharpButton;
    private final StyledToggleButton flatButton;
    private final StyledToggleButton naturalButton;
    private final JComboBox<KeySignature> keySignatureCombo;
    private final JComboBox<TimeSignature> timeSignatureCombo;
    private final JButton dottedButton;
    private final StyledToggleButton metronomeButton;
    private final JButton addMeasureButton;
    private final JButton deleteButton;
    private final JButton addInstrumentButton;

    private Accidental currentAccidental = Accidental.NONE;

    private Consumer<Duration> onDurationChanged;
    private Runnable onTieToggled;
    private Runnable onRestToggled;
    private Runnable onTripletToggled;
    private Runnable onDottedToggled;
    private Consumer<Accidental> onAccidentalChanged;
    private Consumer<KeySignature> onKeySignatureChanged;
    private Consumer<TimeSignature> onTimeSignatureChanged;
    private Runnable onMetronomeToggled;
    private Runnable onAddMeasure;
    private Runnable onDelete;
    private Runnable onAddInstrument;

    public Toolbar() {
        setLayout(new BorderLayout());
        setBackground(RenderContext.TOOLBAR_BG);
        setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, RenderContext.TOOLBAR_BORDER));
        setPreferredSize(new Dimension(0, 50));

        // Left panel holds all existing controls
        JPanel leftPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 6));
        leftPanel.setOpaque(false);

        // Right panel holds the Add Instrument button
        JPanel rightPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 6));
        rightPanel.setOpaque(false);

        // Duration buttons
        durationButtons = new DurationButton[Duration.values().length];
        for (int i = 0; i < Duration.values().length; i++) {
            Duration d = Duration.values()[i];
            DurationButton btn = new DurationButton(d);
            durationButtons[i] = btn;
            durationGroup.add(btn);
            leftPanel.add(btn);

            btn.addActionListener(e -> {
                if (onDurationChanged != null) onDurationChanged.accept(d);
            });
        }
        // Default: quarter note selected
        durationButtons[2].setSelected(true);

        leftPanel.add(createSeparator());

        // Rest button
        restButton = new StyledToggleButton("Rest", 48);
        leftPanel.add(restButton);
        restButton.setToolTipText("R - Toggle rest mode");
        restButton.addActionListener(e -> {
            if (onRestToggled != null) onRestToggled.run();
        });

        // Tie button
        tieButton = new StyledToggleButton("Tie", 40);
        leftPanel.add(tieButton);
        tieButton.setToolTipText("T - Tie selected note to next note");
        tieButton.addActionListener(e -> {
            if (onTieToggled != null) onTieToggled.run();
        });

        // Triplet button (regular button, not a toggle)
        tripletButton = createActionButton("Triplet", 60);
        leftPanel.add(tripletButton);
        tripletButton.setToolTipText("Apply triplet to selected note");
        tripletButton.addActionListener(e -> {
            if (onTripletToggled != null) onTripletToggled.run();
        });

        // Dotted button (regular button, not a toggle)
        dottedButton = createActionButton("Dot", 40);
        leftPanel.add(dottedButton);
        dottedButton.setToolTipText(". (Period) - Toggle dotted note");
        dottedButton.addActionListener(e -> {
            if (onDottedToggled != null) onDottedToggled.run();
        });

        leftPanel.add(createSeparator());

        // Accidental buttons — manual toggle (no ButtonGroup, allows deselect)
        sharpButton = new StyledToggleButton("\u266F", 32);
        flatButton = new StyledToggleButton("\u266D", 32);
        naturalButton = new StyledToggleButton("\u266E", 32);

        sharpButton.setToolTipText("+ - Apply sharp");
        flatButton.setToolTipText("- - Apply flat");
        naturalButton.setToolTipText("N - Apply natural");

        // Use a slightly larger font for the music symbols
        Font symbolFont = new Font("Lucida Grande", Font.PLAIN, 15);
        sharpButton.setSymbolFont(symbolFont);
        flatButton.setSymbolFont(symbolFont);
        naturalButton.setSymbolFont(symbolFont);

        leftPanel.add(sharpButton);
        leftPanel.add(flatButton);
        leftPanel.add(naturalButton);

        // Manual toggle behavior: click to select, click again to deselect,
        // clicking another deselects the previous one
        sharpButton.addActionListener(e -> handleAccidentalClick(sharpButton, Accidental.SHARP));
        flatButton.addActionListener(e -> handleAccidentalClick(flatButton, Accidental.FLAT));
        naturalButton.addActionListener(e -> handleAccidentalClick(naturalButton, Accidental.NATURAL));

        leftPanel.add(createSeparator());

        // Key signature dropdown
        JLabel keyLabel = new JLabel("Key:");
        keyLabel.setFont(new Font("SF Pro Text", Font.PLAIN, 11));
        leftPanel.add(keyLabel);

        keySignatureCombo = new JComboBox<>(KeySignature.values());
        keySignatureCombo.setSelectedItem(KeySignature.C_MAJOR);
        keySignatureCombo.setFont(new Font("SF Pro Text", Font.PLAIN, 11));
        keySignatureCombo.setPreferredSize(new Dimension(180, 30));
        keySignatureCombo.setRenderer(new DefaultListCellRenderer() {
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
        keySignatureCombo.addActionListener(e -> {
            if (onKeySignatureChanged != null) {
                onKeySignatureChanged.accept((KeySignature) keySignatureCombo.getSelectedItem());
            }
        });
        leftPanel.add(keySignatureCombo);

        // Time signature dropdown
        JLabel tsLabel = new JLabel("Time:");
        tsLabel.setFont(new Font("SF Pro Text", Font.PLAIN, 11));
        leftPanel.add(tsLabel);

        timeSignatureCombo = new JComboBox<>(TimeSignature.COMMON_TIME_SIGNATURES);
        timeSignatureCombo.setSelectedItem(TimeSignature.FOUR_FOUR);
        timeSignatureCombo.setFont(new Font("SF Pro Text", Font.PLAIN, 11));
        timeSignatureCombo.setPreferredSize(new Dimension(70, 30));
        timeSignatureCombo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                    int index, boolean isSelected, boolean cellHasFocus) {
                super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof TimeSignature ts) {
                    setText(ts.getDisplayName());
                }
                return this;
            }
        });
        timeSignatureCombo.addActionListener(e -> {
            if (onTimeSignatureChanged != null) {
                onTimeSignatureChanged.accept((TimeSignature) timeSignatureCombo.getSelectedItem());
            }
        });
        leftPanel.add(timeSignatureCombo);

        leftPanel.add(createSeparator());

        // Metronome toggle
        metronomeButton = new StyledToggleButton("Met.", 44);
        leftPanel.add(metronomeButton);
        metronomeButton.setToolTipText("M - Toggle metronome");
        metronomeButton.addActionListener(e -> {
            if (onMetronomeToggled != null) onMetronomeToggled.run();
        });

        leftPanel.add(createSeparator());

        // Add measure button
        addMeasureButton = createActionButton("+ Measure", 90);
        leftPanel.add(addMeasureButton);
        addMeasureButton.addActionListener(e -> {
            if (onAddMeasure != null) onAddMeasure.run();
        });

        // Delete button
        deleteButton = createActionButton("Delete", 60);
        leftPanel.add(deleteButton);
        deleteButton.addActionListener(e -> {
            if (onDelete != null) onDelete.run();
        });

        // Add Instrument button (top-right area)
        addInstrumentButton = createActionButton("+ Instrument", 100);
        rightPanel.add(addInstrumentButton);
        addInstrumentButton.setToolTipText("Add a new instrument staff");
        addInstrumentButton.addActionListener(e -> {
            if (onAddInstrument != null) onAddInstrument.run();
        });

        add(leftPanel, BorderLayout.CENTER);
        add(rightPanel, BorderLayout.EAST);
    }

    private void handleAccidentalClick(StyledToggleButton clicked, Accidental acc) {
        if (currentAccidental == acc) {
            // Clicking the already-selected accidental deselects it
            currentAccidental = Accidental.NONE;
            clicked.setSelected(false);
        } else {
            // Deselect all, select the clicked one
            currentAccidental = acc;
            sharpButton.setSelected(acc == Accidental.SHARP);
            flatButton.setSelected(acc == Accidental.FLAT);
            naturalButton.setSelected(acc == Accidental.NATURAL);
        }
        if (onAccidentalChanged != null) onAccidentalChanged.accept(currentAccidental);
    }

    private JButton createActionButton(String text, int width) {
        JButton btn = new JButton(text);
        btn.setFont(new Font("SF Pro Text", Font.PLAIN, 11));
        btn.setFocusPainted(false);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.setPreferredSize(new Dimension(width, 30));
        return btn;
    }

    private JSeparator createSeparator() {
        JSeparator sep = new JSeparator(SwingConstants.VERTICAL);
        sep.setPreferredSize(new Dimension(1, 30));
        sep.setForeground(RenderContext.TOOLBAR_BORDER);
        return sep;
    }

    // Callback setters
    public void setOnDurationChanged(Consumer<Duration> callback) {
        this.onDurationChanged = callback;
    }

    public void setOnTieToggled(Runnable callback) {
        this.onTieToggled = callback;
    }

    public void setOnRestToggled(Runnable callback) {
        this.onRestToggled = callback;
    }

    public void setOnTripletToggled(Runnable callback) {
        this.onTripletToggled = callback;
    }

    public void setOnDottedToggled(Runnable callback) {
        this.onDottedToggled = callback;
    }

    public void setOnAccidentalChanged(Consumer<Accidental> callback) {
        this.onAccidentalChanged = callback;
    }

    public void setOnKeySignatureChanged(Consumer<KeySignature> callback) {
        this.onKeySignatureChanged = callback;
    }

    public void setOnTimeSignatureChanged(Consumer<TimeSignature> callback) {
        this.onTimeSignatureChanged = callback;
    }

    public void setOnMetronomeToggled(Runnable callback) {
        this.onMetronomeToggled = callback;
    }

    public void setOnAddMeasure(Runnable callback) {
        this.onAddMeasure = callback;
    }

    public void setOnDelete(Runnable callback) {
        this.onDelete = callback;
    }

    public void setOnAddInstrument(Runnable callback) {
        this.onAddInstrument = callback;
    }

    public Component getAddInstrumentButton() {
        return addInstrumentButton;
    }

    // State accessors
    public boolean isTieMode() {
        return tieButton.isSelected();
    }

    public void setTieMode(boolean selected) {
        tieButton.setSelected(selected);
    }

    public boolean isRestMode() {
        return restButton.isSelected();
    }

    public void setRestMode(boolean selected) {
        restButton.setSelected(selected);
    }

    public void selectDuration(Duration d) {
        for (DurationButton btn : durationButtons) {
            if (btn.getDuration() == d) {
                btn.setSelected(true);
                break;
            }
        }
    }

    public void setAccidental(Accidental acc) {
        currentAccidental = acc;
        sharpButton.setSelected(acc == Accidental.SHARP);
        flatButton.setSelected(acc == Accidental.FLAT);
        naturalButton.setSelected(acc == Accidental.NATURAL);
    }

    public void setKeySignature(KeySignature keySig) {
        keySignatureCombo.setSelectedItem(keySig);
    }

    public void setTimeSignature(TimeSignature ts) {
        timeSignatureCombo.setSelectedItem(ts);
    }

    public boolean isMetronomeEnabled() {
        return metronomeButton.isSelected();
    }

    public void setMetronomeEnabled(boolean enabled) {
        metronomeButton.setSelected(enabled);
    }

    /**
     * Custom-painted toggle button with hover/selected states.
     * Uses the same visual style as DurationButton.
     */
    private static class StyledToggleButton extends JToggleButton {
        private boolean hovered = false;
        private Font symbolFont = null;

        StyledToggleButton(String text, int width) {
            super(text);
            setFont(new Font("SF Pro Text", Font.PLAIN, 11));
            setFocusPainted(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setOpaque(false);
            setPreferredSize(new Dimension(width, 36));
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));

            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseEntered(MouseEvent e) {
                    hovered = true;
                    repaint();
                }

                @Override
                public void mouseExited(MouseEvent e) {
                    hovered = false;
                    repaint();
                }
            });
        }

        void setSymbolFont(Font font) {
            this.symbolFont = font;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int w = getWidth();
            int h = getHeight();
            int arc = 8;

            if (isSelected()) {
                g2.setColor(RenderContext.BUTTON_SELECTED_BG);
                g2.fillRoundRect(2, 2, w - 4, h - 4, arc, arc);
                g2.setColor(RenderContext.BUTTON_SELECTED);
            } else if (hovered) {
                g2.setColor(RenderContext.BUTTON_HOVER);
                g2.fillRoundRect(2, 2, w - 4, h - 4, arc, arc);
                g2.setColor(RenderContext.NOTE_COLOR);
            } else {
                g2.setColor(RenderContext.NOTE_COLOR);
            }

            Font drawFont = symbolFont != null ? symbolFont : getFont();
            g2.setFont(drawFont);
            FontMetrics fm = g2.getFontMetrics();
            String text = getText();
            int textX = (w - fm.stringWidth(text)) / 2;
            int textY = (h + fm.getAscent() - fm.getDescent()) / 2;
            g2.drawString(text, textX, textY);

            g2.dispose();
        }
    }
}
