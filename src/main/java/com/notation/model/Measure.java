package com.notation.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Measure {

    public enum BarlineType { SINGLE, DOUBLE, FINAL }

    private TimeSignature timeSignature;
    private final List<NoteOrRest> elements;
    private BarlineType endBarline;

    public Measure(TimeSignature timeSignature) {
        this.timeSignature = timeSignature;
        this.elements = new ArrayList<>();
        this.endBarline = BarlineType.SINGLE;
    }

    public TimeSignature getTimeSignature() {
        return timeSignature;
    }

    public void setTimeSignature(TimeSignature timeSignature) {
        this.timeSignature = timeSignature;
    }

    public List<NoteOrRest> getElements() {
        return Collections.unmodifiableList(elements);
    }

    public BarlineType getEndBarline() {
        return endBarline;
    }

    public void setEndBarline(BarlineType endBarline) {
        this.endBarline = endBarline;
    }

    public double usedBeats() {
        return elements.stream().mapToDouble(NoteOrRest::getBeats).sum();
    }

    public double remainingBeats() {
        return timeSignature.totalBeats() - usedBeats();
    }

    public boolean isFull() {
        return remainingBeats() <= 0.001;
    }

    public boolean canAdd(Duration duration) {
        return duration.getBeats() <= remainingBeats() + 0.001;
    }

    public void addElement(NoteOrRest element) {
        if (canAdd(element.getDuration())) {
            elements.add(element);
        }
    }

    /**
     * Insert an element at a specific index without beat checking
     * (used for triplet rest insertion).
     */
    public void insertElementAt(int index, NoteOrRest element) {
        if (index < 0) index = 0;
        if (index > elements.size()) index = elements.size();
        elements.add(index, element);
    }

    /**
     * Replace the element at a specific index (used for triplet note/rest swapping).
     */
    public void replaceElementAt(int index, NoteOrRest element) {
        if (index < 0 || index >= elements.size()) return;
        elements.set(index, element);
    }

    public void removeElementAt(int index) {
        if (index < 0 || index >= elements.size()) return;
        NoteOrRest removed = elements.remove(index);
        if (removed instanceof Note note) {
            if (note.isTiedFromPrevious()) {
                for (int i = index - 1; i >= 0; i--) {
                    if (elements.get(i) instanceof Note prev && prev.isTiedToNext()) {
                        prev.setTiedToNext(false);
                        break;
                    }
                }
            }
            if (note.isTiedToNext() && index < elements.size()) {
                if (elements.get(index) instanceof Note next) {
                    next.setTiedFromPrevious(false);
                }
            }
        } else if (removed instanceof TabNote tabNote) {
            if (tabNote.isTiedFromPrevious()) {
                for (int i = index - 1; i >= 0; i--) {
                    if (elements.get(i) instanceof TabNote prev && prev.isTiedToNext()) {
                        prev.setTiedToNext(false);
                        break;
                    }
                }
            }
            if (tabNote.isTiedToNext() && index < elements.size()) {
                if (elements.get(index) instanceof TabNote next) {
                    next.setTiedFromPrevious(false);
                }
            }
        }
    }

    public void removeLastElement() {
        if (!elements.isEmpty()) {
            removeElementAt(elements.size() - 1);
        }
    }

    public int elementCount() {
        return elements.size();
    }

    /**
     * Returns the beat position of the element at the given index.
     */
    public double beatPositionOf(int index) {
        double pos = 0;
        for (int i = 0; i < index && i < elements.size(); i++) {
            pos += elements.get(i).getBeats();
        }
        return pos;
    }
}
