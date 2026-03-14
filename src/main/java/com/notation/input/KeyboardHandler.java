package com.notation.input;

import com.notation.model.Accidental;
import com.notation.model.Duration;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.util.function.Consumer;

public class KeyboardHandler extends KeyAdapter {

    public interface KeyActions {
        void setDuration(Duration duration);
        void toggleTieMode();
        void toggleRestMode();
        void deleteLastNote();
        void setAccidental(Accidental accidental);
        void togglePlayback();
        /** Returns true if the key was consumed by tab fret editing. */
        default boolean handleTabFretKey(int keyCode, char keyChar) { return false; }
        default void navigateLeft() {}
        default void navigateRight() {}
        default void navigateUp() {}
        default void navigateDown() {}
        default void undo() {}
        default void redo() {}
        default void cut() {}
        default void copy() {}
        default void paste() {}
        default void toggleDotted() {}
        default void toggleMetronome() {}
    }

    private final KeyActions actions;

    public KeyboardHandler(KeyActions actions) {
        this.actions = actions;
    }

    @Override
    public void keyPressed(KeyEvent e) {
        // Meta-key shortcuts (Cmd on macOS)
        if (e.isMetaDown()) {
            switch (e.getKeyCode()) {
                case KeyEvent.VK_Z -> {
                    if (e.isShiftDown()) actions.redo();
                    else actions.undo();
                    e.consume();
                    return;
                }
                case KeyEvent.VK_X -> { actions.cut(); e.consume(); return; }
                case KeyEvent.VK_C -> { actions.copy(); e.consume(); return; }
                case KeyEvent.VK_V -> { actions.paste(); e.consume(); return; }
            }
        }

        // Tab fret editing intercepts number keys and Enter/Escape
        if (actions.handleTabFretKey(e.getKeyCode(), e.getKeyChar())) {
            e.consume();
            return;
        }

        boolean shift = e.isShiftDown();

        switch (e.getKeyCode()) {
            case KeyEvent.VK_1 -> { if (shift) actions.setDuration(Duration.WHOLE); }
            case KeyEvent.VK_2 -> { if (shift) actions.setDuration(Duration.HALF); }
            case KeyEvent.VK_3 -> { if (shift) actions.setDuration(Duration.QUARTER); }
            case KeyEvent.VK_4 -> { if (shift) actions.setDuration(Duration.EIGHTH); }
            case KeyEvent.VK_5 -> { if (shift) actions.setDuration(Duration.SIXTEENTH); }
            case KeyEvent.VK_6 -> { if (shift) actions.setDuration(Duration.THIRTY_SECOND); }
            case KeyEvent.VK_7 -> { if (shift) actions.setDuration(Duration.SIXTY_FOURTH); }
            case KeyEvent.VK_T -> actions.toggleTieMode();
            case KeyEvent.VK_R -> actions.toggleRestMode();
            case KeyEvent.VK_DELETE, KeyEvent.VK_BACK_SPACE -> actions.deleteLastNote();
            case KeyEvent.VK_EQUALS, KeyEvent.VK_PLUS -> actions.setAccidental(Accidental.SHARP);
            case KeyEvent.VK_MINUS -> actions.setAccidental(Accidental.FLAT);
            case KeyEvent.VK_0 -> actions.setAccidental(Accidental.NONE);
            case KeyEvent.VK_N -> actions.setAccidental(Accidental.NATURAL);
            case KeyEvent.VK_PERIOD -> actions.toggleDotted();
            case KeyEvent.VK_M -> actions.toggleMetronome();
            case KeyEvent.VK_SPACE -> { e.consume(); actions.togglePlayback(); }
            case KeyEvent.VK_LEFT -> { e.consume(); actions.navigateLeft(); }
            case KeyEvent.VK_RIGHT -> { e.consume(); actions.navigateRight(); }
            case KeyEvent.VK_UP -> { e.consume(); actions.navigateUp(); }
            case KeyEvent.VK_DOWN -> { e.consume(); actions.navigateDown(); }
        }
    }
}
