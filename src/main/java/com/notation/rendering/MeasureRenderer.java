package com.notation.rendering;

import com.notation.model.*;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.HashSet;

public class MeasureRenderer {

    private final NoteRenderer noteRenderer = new NoteRenderer();
    private final RestRenderer restRenderer = new RestRenderer();
    private final BeamGrouper beamGrouper = new BeamGrouper();
    private final BeamRenderer beamRenderer = new BeamRenderer();
    private final TieRenderer tieRenderer = new TieRenderer();

    public void render(Graphics2D g, Measure measure, int staffIndex, int measureIndex,
                       ScoreLayout layout, RenderContext ctx) {
        render(g, measure, staffIndex, measureIndex, layout, ctx, false);
    }

    public void render(Graphics2D g, Measure measure, int staffIndex, int measureIndex,
                       ScoreLayout layout, RenderContext ctx, boolean isPercussion) {
        double staffTop = layout.getStaffTop(staffIndex);
        List<ScoreLayout.NoteLayout> noteLayouts = layout.getNoteLayoutsForStaffMeasure(staffIndex, measureIndex);

        // Determine beam groups (only for user-placed notes)
        List<BeamGrouper.BeamGroup> beamGroups = beamGrouper.groupNotes(measure, staffIndex, measureIndex);

        // Collect indices of beamed notes
        Set<Integer> beamedIndices = new HashSet<>();
        for (BeamGrouper.BeamGroup group : beamGroups) {
            beamedIndices.addAll(group.elementIndices());
        }

        // Draw each element (including auto-fill rests)
        for (ScoreLayout.NoteLayout nl : noteLayouts) {
            NoteOrRest element = nl.element();

            if (element instanceof Note note) {
                boolean isBeamed = beamedIndices.contains(nl.elementIndex());
                if (isPercussion) {
                    noteRenderer.drawPercussionNote(g, note, nl.x(), nl.y(), ctx, isBeamed);
                } else {
                    noteRenderer.drawNote(g, note, nl.x(), nl.y(), ctx, isBeamed);
                }
            } else if (element instanceof Chord chord) {
                boolean isBeamed = beamedIndices.contains(nl.elementIndex());
                noteRenderer.drawChord(g, chord, nl.x(), staffTop, ctx, isBeamed, isPercussion);
            } else if (element instanceof TabNote tabNote) {
                noteRenderer.drawTabNote(g, tabNote, nl.x(), staffTop, ctx);
            } else if (element instanceof Rest rest) {
                restRenderer.drawRest(g, rest, nl.x(), staffTop, ctx);
            }
        }

        // Draw beams (only for user-placed notes)
        for (BeamGrouper.BeamGroup group : beamGroups) {
            beamRenderer.drawBeamGroup(g, group, layout.getNoteLayouts(), ctx);
        }

        // Draw ties within this measure (only for user-placed notes)
        drawIntraMeasureTies(g, measure, noteLayouts, staffTop);

        // Draw triplet brackets
        drawTripletBrackets(g, measure, noteLayouts, staffTop);
    }

    private void drawIntraMeasureTies(Graphics2D g, Measure measure,
                                       List<ScoreLayout.NoteLayout> noteLayouts, double staffTop) {
        List<NoteOrRest> elements = measure.getElements();

        for (int i = 0; i < elements.size(); i++) {
            NoteOrRest element = elements.get(i);

            if (element instanceof Note note && note.isTiedToNext()) {
                ScoreLayout.NoteLayout fromLayout = findLayout(noteLayouts, i);
                for (int j = i + 1; j < elements.size(); j++) {
                    if (elements.get(j) instanceof Note nextNote
                            && nextNote.getPitch().staffPosition() == note.getPitch().staffPosition()) {
                        ScoreLayout.NoteLayout toLayout = findLayout(noteLayouts, j);
                        if (fromLayout != null && toLayout != null) {
                            boolean above = TieRenderer.tieAbove(note.stemDirection());
                            tieRenderer.drawTie(g,
                                    fromLayout.x(), fromLayout.y(),
                                    toLayout.x(), toLayout.y(),
                                    above);
                        }
                        break;
                    } else if (elements.get(j) instanceof Chord nextChord
                            && nextChord.containsPitch(note.getPitch().staffPosition())) {
                        ScoreLayout.NoteLayout toLayout = findLayout(noteLayouts, j);
                        if (fromLayout != null && toLayout != null) {
                            double toY = RenderContext.staffPositionToY(note.getPitch().staffPosition(), staffTop);
                            boolean above = TieRenderer.tieAbove(note.stemDirection());
                            tieRenderer.drawTie(g, fromLayout.x(), fromLayout.y(),
                                    toLayout.x(), toY, above);
                        }
                        break;
                    }
                }
            } else if (element instanceof Chord chord && chord.isTiedToNext()) {
                ScoreLayout.NoteLayout fromLayout = findLayout(noteLayouts, i);
                if (fromLayout == null) continue;

                // Find next note/chord element
                for (int j = i + 1; j < elements.size(); j++) {
                    NoteOrRest nextElement = elements.get(j);
                    if (nextElement instanceof Rest) continue; // skip rests
                    ScoreLayout.NoteLayout toLayout = findLayout(noteLayouts, j);
                    if (toLayout == null) break;

                    // Draw a tie for each tied pitch
                    boolean above = TieRenderer.tieAbove(chord.stemDirection());
                    for (int sp : chord.getTiedToNextPitches()) {
                        double fromY = RenderContext.staffPositionToY(sp, staffTop);
                        double toY = fromY; // default same position

                        if (nextElement instanceof Chord nextChord && nextChord.containsPitch(sp)) {
                            toY = RenderContext.staffPositionToY(sp, staffTop);
                        } else if (nextElement instanceof Note nextNote
                                && nextNote.getPitch().staffPosition() == sp) {
                            toY = toLayout.y();
                        } else {
                            continue; // no matching pitch in next element
                        }
                        tieRenderer.drawTie(g, fromLayout.x(), fromY, toLayout.x(), toY, above);
                    }
                    break;
                }
            } else if (element instanceof TabNote tabNote && tabNote.isTiedToNext()) {
                ScoreLayout.NoteLayout fromLayout = findLayout(noteLayouts, i);
                for (int j = i + 1; j < elements.size(); j++) {
                    if (elements.get(j) instanceof TabNote nextTab) {
                        ScoreLayout.NoteLayout toLayout = findLayout(noteLayouts, j);
                        if (fromLayout != null && toLayout != null) {
                            // Draw ties for each common string
                            for (TabNote.StringFret entry : tabNote.getEntries()) {
                                if (nextTab.hasString(entry.string())) {
                                    double fromY = staffTop + (entry.string() - 1) * RenderContext.STAFF_SPACING;
                                    double toY = staffTop + (entry.string() - 1) * RenderContext.STAFF_SPACING;
                                    tieRenderer.drawTie(g, fromLayout.x(), fromY,
                                            toLayout.x(), toY, false);
                                }
                            }
                        }
                        break;
                    }
                }
            }
        }
    }

    /**
     * Draws triplet brackets ("3" with bracket lines) for groups of consecutive triplet notes/rests.
     */
    private void drawTripletBrackets(Graphics2D g, Measure measure,
                                      List<ScoreLayout.NoteLayout> noteLayouts, double staffTop) {
        List<NoteOrRest> elements = measure.getElements();
        if (elements.isEmpty()) return;

        // Find consecutive groups of triplet elements
        int i = 0;
        while (i < elements.size()) {
            if (isTriplet(elements.get(i))) {
                int start = i;
                while (i < elements.size() && isTriplet(elements.get(i))) {
                    i++;
                }
                // Found a triplet group from start to i-1
                drawTripletBracket(g, noteLayouts, start, i - 1, staffTop);
            } else {
                i++;
            }
        }
    }

    private boolean isTriplet(NoteOrRest element) {
        if (element instanceof Note note) return note.isTriplet();
        if (element instanceof Chord chord) return chord.isTriplet();
        if (element instanceof Rest rest) return rest.isTriplet();
        if (element instanceof TabNote tabNote) return tabNote.isTriplet();
        return false;
    }

    private void drawTripletBracket(Graphics2D g, List<ScoreLayout.NoteLayout> noteLayouts,
                                     int startIdx, int endIdx, double staffTop) {
        ScoreLayout.NoteLayout startLayout = findLayout(noteLayouts, startIdx);
        ScoreLayout.NoteLayout endLayout = findLayout(noteLayouts, endIdx);
        if (startLayout == null || endLayout == null) return;

        // Determine bracket position (above or below based on stem direction)
        boolean above = true;
        if (startLayout.element() instanceof Note note) {
            above = note.stemDirection() == Note.StemDirection.UP;
        }

        double bracketY;
        double textOffset;
        if (above) {
            // Find the highest point (lowest Y) among the group
            double minY = Double.MAX_VALUE;
            for (ScoreLayout.NoteLayout nl : noteLayouts) {
                if (nl.elementIndex() >= startIdx && nl.elementIndex() <= endIdx && !nl.isAutoRest()) {
                    double tipY = nl.y();
                    if (nl.element() instanceof Note note && note.getDuration().hasStem()) {
                        tipY = NoteRenderer.getStemTipY(note, nl.y());
                    }
                    minY = Math.min(minY, tipY);
                }
            }
            bracketY = minY - RenderContext.STAFF_SPACING * 1.2;
            textOffset = -3;
        } else {
            // Find the lowest point (highest Y) among the group
            double maxY = Double.MIN_VALUE;
            for (ScoreLayout.NoteLayout nl : noteLayouts) {
                if (nl.elementIndex() >= startIdx && nl.elementIndex() <= endIdx && !nl.isAutoRest()) {
                    double tipY = nl.y();
                    if (nl.element() instanceof Note note && note.getDuration().hasStem()) {
                        tipY = NoteRenderer.getStemTipY(note, nl.y());
                    }
                    maxY = Math.max(maxY, tipY);
                }
            }
            bracketY = maxY + RenderContext.STAFF_SPACING * 1.2;
            textOffset = RenderContext.STAFF_SPACING;
        }

        double startX = startLayout.x();
        double endX = endLayout.x() + RenderContext.NOTEHEAD_WIDTH;
        double midX = (startX + endX) / 2.0;

        // Draw the "3" label
        g.setColor(RenderContext.NOTE_COLOR);
        Font tripletFont = new Font("SF Pro Text", Font.BOLD, 13);
        g.setFont(tripletFont);
        FontMetrics fm = g.getFontMetrics();
        int textWidth = fm.stringWidth("3");
        g.drawString("3", (float) (midX - textWidth / 2.0), (float) (bracketY + textOffset));

        // Draw bracket lines (with gap for the "3")
        g.setStroke(new BasicStroke(1.2f));
        double gapHalf = textWidth / 2.0 + 3;
        double hookLen = RenderContext.STAFF_SPACING * 0.5;

        // Left bracket segment + hook
        g.drawLine((int) startX, (int) bracketY, (int) (midX - gapHalf), (int) bracketY);
        if (above) {
            g.drawLine((int) startX, (int) bracketY, (int) startX, (int) (bracketY + hookLen));
        } else {
            g.drawLine((int) startX, (int) bracketY, (int) startX, (int) (bracketY - hookLen));
        }

        // Right bracket segment + hook
        g.drawLine((int) (midX + gapHalf), (int) bracketY, (int) endX, (int) bracketY);
        if (above) {
            g.drawLine((int) endX, (int) bracketY, (int) endX, (int) (bracketY + hookLen));
        } else {
            g.drawLine((int) endX, (int) bracketY, (int) endX, (int) (bracketY - hookLen));
        }
    }

    private ScoreLayout.NoteLayout findLayout(List<ScoreLayout.NoteLayout> layouts, int elementIndex) {
        for (ScoreLayout.NoteLayout nl : layouts) {
            if (nl.elementIndex() == elementIndex) return nl;
        }
        return null;
    }
}
