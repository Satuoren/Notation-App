package com.notation.rendering;

import com.notation.model.Note;
import com.notation.model.Note.StemDirection;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.List;

public class BeamRenderer {

    /**
     * Draw beams for a group of notes.
     */
    public void drawBeamGroup(Graphics2D g, BeamGrouper.BeamGroup group,
                              List<ScoreLayout.NoteLayout> noteLayouts, RenderContext ctx) {
        List<Note> notes = group.notes();
        if (notes.size() < 2) return;

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(RenderContext.NOTE_COLOR);

        // Determine common stem direction: majority vote
        StemDirection commonDir = determineStemDirection(notes);

        // Get positions from note layouts
        List<ScoreLayout.NoteLayout> layouts = group.elementIndices().stream()
                .map(idx -> findNoteLayout(noteLayouts, group.staffIndex(), group.measureIndex(), idx))
                .filter(nl -> nl != null)
                .toList();

        if (layouts.size() < 2) return;

        // Calculate beam endpoints
        double[] stemXs = new double[layouts.size()];
        double[] stemTipYs = new double[layouts.size()];

        for (int i = 0; i < layouts.size(); i++) {
            ScoreLayout.NoteLayout nl = layouts.get(i);
            Note note = notes.get(i);
            stemXs[i] = getStemXForDirection(note, nl.x(), commonDir);
            stemTipYs[i] = getStemTipYForDirection(note, nl.y(), commonDir);
        }

        // Adjust stems to reach the beam line
        // For a flat beam, use the outermost stem tip
        double beamY;
        if (commonDir == StemDirection.UP) {
            beamY = Double.MAX_VALUE;
            for (double y : stemTipYs) beamY = Math.min(beamY, y);
        } else {
            beamY = Double.MIN_VALUE;
            for (double y : stemTipYs) beamY = Math.max(beamY, y);
        }

        // Calculate beam slope (from first to last note)
        double firstX = stemXs[0];
        double lastX = stemXs[stemXs.length - 1];
        double firstNoteY = layouts.get(0).y();
        double lastNoteY = layouts.get(layouts.size() - 1).y();

        double slope = 0;
        if (Math.abs(lastX - firstX) > 1) {
            slope = (lastNoteY - firstNoteY) / (lastX - firstX);
            // Clamp slope
            double maxSlope = 0.3;
            slope = Math.max(-maxSlope, Math.min(maxSlope, slope));
        }

        // Base Y for beam at first note position
        double beamBaseY = beamY;

        // Redraw stems to reach the beam
        g.setStroke(RenderContext.STEM_STROKE);
        for (int i = 0; i < layouts.size(); i++) {
            ScoreLayout.NoteLayout nl = layouts.get(i);
            double stemX = stemXs[i];
            double beamYAtNote = beamBaseY + slope * (stemX - firstX);

            // Draw stem from notehead to beam
            g.drawLine((int) stemX, (int) nl.y(), (int) stemX, (int) beamYAtNote);
        }

        // Draw primary beam
        drawBeamLine(g, firstX, beamBaseY, lastX,
                beamBaseY + slope * (lastX - firstX), commonDir);

        // Draw secondary beams for 16th notes and shorter
        drawSecondaryBeams(g, notes, stemXs, beamBaseY, slope, firstX, commonDir, 2);
        drawSecondaryBeams(g, notes, stemXs, beamBaseY, slope, firstX, commonDir, 3);
        drawSecondaryBeams(g, notes, stemXs, beamBaseY, slope, firstX, commonDir, 4);
    }

    private void drawSecondaryBeams(Graphics2D g, List<Note> notes, double[] stemXs,
                                     double beamBaseY, double slope, double firstX,
                                     StemDirection dir, int beamLevel) {
        int beamOffset = (dir == StemDirection.UP ? 1 : -1) *
                (RenderContext.BEAM_THICKNESS + RenderContext.BEAM_GAP) * (beamLevel - 1);

        // Find consecutive runs of notes that need this beam level
        int runStart = -1;
        for (int i = 0; i <= notes.size(); i++) {
            boolean needsBeam = i < notes.size() && notes.get(i).getDuration().getBeamCount() >= beamLevel;

            if (needsBeam && runStart == -1) {
                runStart = i;
            } else if (!needsBeam && runStart != -1) {
                int runEnd = i - 1;
                if (runStart == runEnd) {
                    // Single note needing this beam level — draw a fractional beam
                    double x = stemXs[runStart];
                    double y1 = beamBaseY + slope * (x - firstX) + beamOffset;

                    // Point toward the nearest neighbor in the group
                    double stubLength = RenderContext.STAFF_SPACING * 0.8;
                    double x2;
                    if (runStart == 0) {
                        x2 = x + stubLength;
                    } else {
                        x2 = x - stubLength;
                    }
                    double y2 = beamBaseY + slope * (x2 - firstX) + beamOffset;
                    drawBeamLine(g, x, y1, x2, y2, dir);
                } else {
                    // Multi-note run
                    double x1 = stemXs[runStart];
                    double x2 = stemXs[runEnd];
                    double y1 = beamBaseY + slope * (x1 - firstX) + beamOffset;
                    double y2 = beamBaseY + slope * (x2 - firstX) + beamOffset;
                    drawBeamLine(g, x1, y1, x2, y2, dir);
                }
                runStart = -1;
            }
        }
    }

    private void drawBeamLine(Graphics2D g, double x1, double y1, double x2, double y2,
                               StemDirection dir) {
        int thickness = RenderContext.BEAM_THICKNESS;
        int[] xPoints, yPoints;

        if (dir == StemDirection.UP) {
            xPoints = new int[]{(int) x1, (int) x2, (int) x2, (int) x1};
            yPoints = new int[]{(int) y1, (int) y2, (int) (y2 + thickness), (int) (y1 + thickness)};
        } else {
            xPoints = new int[]{(int) x1, (int) x2, (int) x2, (int) x1};
            yPoints = new int[]{(int) (y1 - thickness), (int) (y2 - thickness), (int) y2, (int) y1};
        }

        g.fillPolygon(xPoints, yPoints, 4);
    }

    private StemDirection determineStemDirection(List<Note> notes) {
        int upCount = 0;
        int downCount = 0;
        int maxDistFromMiddle = 0;
        StemDirection farthestDir = StemDirection.UP;

        for (Note note : notes) {
            StemDirection dir = note.stemDirection();
            if (dir == StemDirection.UP) upCount++;
            else downCount++;

            int dist = Math.abs(note.getPitch().staffPosition() - 6);
            if (dist > maxDistFromMiddle) {
                maxDistFromMiddle = dist;
                farthestDir = dir;
            }
        }

        // Use the direction of the note farthest from middle line
        // Fallback to majority if tied
        if (maxDistFromMiddle > 0) return farthestDir;
        return upCount >= downCount ? StemDirection.UP : StemDirection.DOWN;
    }

    private double getStemXForDirection(Note note, double noteX, StemDirection dir) {
        // Must match NoteRenderer.getStemX calculations for visual consistency
        double headX = noteX + RenderContext.NOTEHEAD_STEM_OFFSET;
        if (dir == StemDirection.UP) {
            return headX + RenderContext.NOTEHEAD_WIDTH - 0.5;
        } else {
            return headX + 1.0;
        }
    }

    private double getStemTipYForDirection(Note note, double noteY, StemDirection dir) {
        if (dir == StemDirection.UP) {
            return noteY - RenderContext.STEM_LENGTH;
        } else {
            return noteY + RenderContext.STEM_LENGTH;
        }
    }

    private ScoreLayout.NoteLayout findNoteLayout(List<ScoreLayout.NoteLayout> layouts,
                                                   int staffIndex, int measureIndex, int elementIndex) {
        for (ScoreLayout.NoteLayout nl : layouts) {
            if (nl.staffIndex() == staffIndex && nl.measureIndex() == measureIndex && nl.elementIndex() == elementIndex) {
                return nl;
            }
        }
        return null;
    }
}
