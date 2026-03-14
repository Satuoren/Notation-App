package com.notation.rendering;

import com.notation.model.*;

import java.util.ArrayList;
import java.util.List;

public class BeamGrouper {

    public record BeamGroup(
            List<Note> notes,
            List<Integer> elementIndices,
            int staffIndex,
            int measureIndex
    ) {}

    /**
     * Groups beamable notes within a measure, breaking at beat boundaries.
     */
    public List<BeamGroup> groupNotes(Measure measure, int staffIndex, int measureIndex) {
        List<BeamGroup> groups = new ArrayList<>();
        TimeSignature ts = measure.getTimeSignature();
        double beatGroupSize = ts.beatGroupSize();

        List<Note> currentGroup = new ArrayList<>();
        List<Integer> currentIndices = new ArrayList<>();
        double currentBeatPos = 0;

        List<NoteOrRest> elements = measure.getElements();

        for (int i = 0; i < elements.size(); i++) {
            NoteOrRest element = elements.get(i);

            if (element instanceof Note note && note.getDuration().hasFlag()) {
                // Check if this note crosses a beat boundary
                double nextBeatBoundary = nextBeatBoundary(currentBeatPos, beatGroupSize);
                double noteEndBeat = currentBeatPos + note.getBeats();

                // If we cross a beat boundary, finalize current group first
                if (!currentGroup.isEmpty() && currentBeatPos < nextBeatBoundary
                        && noteEndBeat > nextBeatBoundary + 0.001) {
                    finalizeGroup(groups, currentGroup, currentIndices, staffIndex, measureIndex);
                    currentGroup = new ArrayList<>();
                    currentIndices = new ArrayList<>();
                }

                currentGroup.add(note);
                currentIndices.add(i);
                currentBeatPos += note.getBeats();

                // Check if we've hit a beat boundary exactly
                double nextBoundaryAfter = nextBeatBoundary(currentBeatPos - 0.001, beatGroupSize);
                if (Math.abs(currentBeatPos - nextBoundaryAfter) < 0.001) {
                    finalizeGroup(groups, currentGroup, currentIndices, staffIndex, measureIndex);
                    currentGroup = new ArrayList<>();
                    currentIndices = new ArrayList<>();
                }
            } else {
                // Not beamable — finalize any pending group
                if (!currentGroup.isEmpty()) {
                    finalizeGroup(groups, currentGroup, currentIndices, staffIndex, measureIndex);
                    currentGroup = new ArrayList<>();
                    currentIndices = new ArrayList<>();
                }
                currentBeatPos += element.getBeats();
            }
        }

        // Finalize trailing group
        if (!currentGroup.isEmpty()) {
            finalizeGroup(groups, currentGroup, currentIndices, staffIndex, measureIndex);
        }

        return groups;
    }

    private void finalizeGroup(List<BeamGroup> groups, List<Note> notes,
                               List<Integer> indices, int staffIndex, int measureIndex) {
        // Only create a beam group if there are 2+ notes
        if (notes.size() >= 2) {
            groups.add(new BeamGroup(new ArrayList<>(notes), new ArrayList<>(indices), staffIndex, measureIndex));
        }
    }

    private double nextBeatBoundary(double currentBeat, double beatGroupSize) {
        return (Math.floor(currentBeat / beatGroupSize) + 1) * beatGroupSize;
    }
}
