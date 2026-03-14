package com.notation.model;

import com.notation.model.io.ScoreFileFormat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;

public class UndoManager {

    private static final int MAX_UNDO = 100;
    private final Deque<byte[]> undoStack = new ArrayDeque<>();
    private final Deque<byte[]> redoStack = new ArrayDeque<>();

    public void saveState(Score score) {
        byte[] snapshot = serialize(score);
        if (snapshot == null) return;
        undoStack.push(snapshot);
        if (undoStack.size() > MAX_UNDO) {
            // Remove oldest entry from bottom
            ((ArrayDeque<byte[]>) undoStack).removeLast();
        }
        redoStack.clear();
    }

    public void undo(Score score) {
        if (undoStack.isEmpty()) return;
        byte[] current = serialize(score);
        if (current != null) redoStack.push(current);
        byte[] previous = undoStack.pop();
        restore(score, previous);
    }

    public void redo(Score score) {
        if (redoStack.isEmpty()) return;
        byte[] current = serialize(score);
        if (current != null) undoStack.push(current);
        byte[] next = redoStack.pop();
        restore(score, next);
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    public void clear() {
        undoStack.clear();
        redoStack.clear();
    }

    private byte[] serialize(Score score) {
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            ScoreFileFormat.write(score, baos);
            return baos.toByteArray();
        } catch (IOException e) {
            return null;
        }
    }

    private void restore(Score score, byte[] data) {
        try {
            Score restored = ScoreFileFormat.read(new ByteArrayInputStream(data));
            score.replaceFrom(restored);
        } catch (IOException ignored) {
        }
    }
}
