package com.notation.rendering;

import com.notation.model.*;

import java.awt.*;
import java.awt.geom.CubicCurve2D;
import java.awt.geom.Path2D;
import java.util.List;

public class ScoreRenderer {

    private final StaffRenderer staffRenderer = new StaffRenderer();
    private final MeasureRenderer measureRenderer = new MeasureRenderer();
    private final TieRenderer tieRenderer = new TieRenderer();
    private final TempoRenderer tempoRenderer = new TempoRenderer();
    private final ScoreLayout layout = new ScoreLayout();

    public ScoreLayout getLayout() {
        return layout;
    }

    public void render(Graphics2D g, Score score, RenderContext ctx) {
        // Set up rendering hints
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

        // Compute layout
        layout.compute(score, ctx);

        List<ScoreLayout.MeasureLayout> measureLayouts = layout.getMeasureLayouts();

        // Render each staff
        for (int si = 0; si < score.staffCount(); si++) {
            Staff staff = score.getStaff(si);
            double localStaffTop = layout.getStaffTop(si);

            // Calculate total staff width
            double leftMargin = RenderContext.getStaffLeftMargin(staff.getKeySignature());
            double staffEndX = leftMargin;
            if (!measureLayouts.isEmpty()) {
                ScoreLayout.MeasureLayout lastML = measureLayouts.get(measureLayouts.size() - 1);
                staffEndX = lastML.x() + lastML.width();
            }

            // Draw staff lines spanning all measures
            double staffStartX = RenderContext.STAFF_START_X;

            if (staff.isTablature()) {
                int stringCount = staff.getStringCount();
                drawTabStaffLines(g, staffStartX, staffEndX - staffStartX, localStaffTop, stringCount);
                int tabHeight = RenderContext.STAFF_SPACING * (stringCount - 1);
                staffRenderer.drawBarlineCustomHeight(g, Measure.BarlineType.SINGLE, staffStartX, localStaffTop, tabHeight);
                drawTabClef(g, localStaffTop, ctx, stringCount);
            } else {
                staffRenderer.drawStaffLines(g, staffStartX, staffEndX - staffStartX, localStaffTop);
                staffRenderer.drawInitialBarline(g, staffStartX, localStaffTop);

                // Draw clef
                staffRenderer.drawClef(g, staff.getClef(), RenderContext.STAFF_START_X + 5, localStaffTop, ctx);

                // Draw key signature (not for percussion staves)
                if (staff.getClef() != Staff.ClefType.PERCUSSION) {
                    double keySigX = RenderContext.STAFF_LEFT_MARGIN_BASE - RenderContext.TIME_SIG_WIDTH - 10;
                    staffRenderer.drawKeySignature(g, staff.getKeySignature(), keySigX, localStaffTop, ctx);
                }

                // Draw time signature
                double timeSigX = leftMargin - RenderContext.TIME_SIG_WIDTH - 5;
                staffRenderer.drawTimeSignature(g, staff.getTimeSignature(), timeSigX, localStaffTop, ctx);
            }

            // Draw instrument name label to the left of staff
            if (staff.getInstrumentName() != null && !staff.getInstrumentName().isEmpty()) {
                int staffH = staff.isTablature() ? RenderContext.STAFF_SPACING * (staff.getStringCount() - 1) : RenderContext.STAFF_HEIGHT;
                drawInstrumentName(g, staff.getInstrumentName(), localStaffTop, staffH);
            }

            // Draw capo text above tablature staff
            if (staff.isTablature() && staff.getCapo() > 0) {
                g.setColor(new Color(140, 140, 145));
                g.setFont(new Font("SF Pro Text", Font.ITALIC, 11));
                String capoText = "Capo " + staff.getCapo();
                double capoX = RenderContext.getStaffLeftMargin(staff.getKeySignature()) + 5;
                double capoY = localStaffTop - 6;
                g.drawString(capoText, (float) capoX, (float) capoY);
            }

            // Draw each measure
            boolean isPercussion = staff.getClef() == Staff.ClefType.PERCUSSION;
            for (int mi = 0; mi < staff.measureCount(); mi++) {
                if (mi >= measureLayouts.size()) break;
                Measure measure = staff.getMeasure(mi);
                measureRenderer.render(g, measure, si, mi, layout, ctx, isPercussion);

                // Draw barline
                ScoreLayout.MeasureLayout ml = measureLayouts.get(mi);
                double barlineX = ml.x() + ml.width();

                if (staff.isTablature()) {
                    staffRenderer.drawBarlineCustomHeight(g,
                            mi == staff.measureCount() - 1 ? Measure.BarlineType.FINAL : measure.getEndBarline(),
                            barlineX, localStaffTop, RenderContext.STAFF_SPACING * (staff.getStringCount() - 1));
                } else {
                    if (mi == staff.measureCount() - 1) {
                        staffRenderer.drawBarline(g, Measure.BarlineType.FINAL, barlineX, localStaffTop);
                    } else {
                        staffRenderer.drawBarline(g, measure.getEndBarline(), barlineX, localStaffTop);
                    }
                }
            }

            // Draw cross-measure ties for this staff
            drawCrossMeasureTies(g, staff, si, layout);
        }

        // Draw piano braces and connected barlines
        for (ScoreLayout.BraceGroup brace : layout.getBraceGroups()) {
            drawBrace(g, brace);
            // Draw connecting initial barline spanning both staves
            g.setColor(RenderContext.STAFF_LINE_COLOR);
            g.setStroke(RenderContext.BARLINE_STROKE);
            g.drawLine(RenderContext.STAFF_START_X, (int) brace.topY(), RenderContext.STAFF_START_X, (int) brace.bottomY());
        }

        // Draw "+ L.H." buttons for piano staves
        for (ScoreLayout.AddLHButton btn : layout.getAddLHButtons()) {
            drawAddLHButton(g, btn);
        }

        // Draw tempo marking above first staff
        List<ScoreLayout.MeasureLayout> ml = layout.getMeasureLayouts();
        if (!ml.isEmpty()) {
            double tempoX = ml.get(0).x();
            double tempoY = RenderContext.STAFF_TOP_MARGIN - 20;
            tempoRenderer.drawTempoMarking(g, score.getTempo(), tempoX, tempoY, ctx);
        }
    }

    /**
     * Draws a curly brace connecting two piano staves.
     */
    private void drawBrace(Graphics2D g, ScoreLayout.BraceGroup brace) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(RenderContext.NOTE_COLOR);

        double x = brace.x();
        double topY = brace.topY();
        double bottomY = brace.bottomY();
        double midY = (topY + bottomY) / 2.0;
        double height = bottomY - topY;

        // Draw curly brace using cubic Bezier curves
        // The brace has a tip pointing left at the midpoint
        double tipX = x - 8;        // How far left the tip extends
        double curveDepth = 6;      // How far the outer curves bow

        Path2D.Double bracePath = new Path2D.Double();

        // Top half: from topY down to midY
        // Outer curve (left side of brace)
        bracePath.moveTo(x + 2, topY);
        bracePath.curveTo(
                x - curveDepth, topY + height * 0.15,  // control point 1
                tipX + 6, midY - height * 0.1,          // control point 2
                tipX, midY                                // end at tip
        );
        // Inner curve (right side of top half)
        bracePath.curveTo(
                tipX + 6, midY + height * 0.1,          // control point 1
                x - curveDepth, bottomY - height * 0.15, // control point 2
                x + 2, bottomY                            // end at bottom
        );
        // Right side (thinner return path)
        bracePath.curveTo(
                x - curveDepth + 3, bottomY - height * 0.15,
                tipX + 8, midY + height * 0.08,
                tipX + 2, midY
        );
        bracePath.curveTo(
                tipX + 8, midY - height * 0.08,
                x - curveDepth + 3, topY + height * 0.15,
                x + 2, topY
        );
        bracePath.closePath();

        g.fill(bracePath);
    }

    private void drawAddLHButton(Graphics2D g, ScoreLayout.AddLHButton btn) {
        g.setColor(new Color(0, 102, 204, 40));
        g.fillRoundRect((int) btn.x(), (int) btn.y(), (int) btn.width(), (int) btn.height(), 6, 6);
        g.setColor(new Color(0, 102, 204));
        g.setStroke(new java.awt.BasicStroke(1.0f));
        g.drawRoundRect((int) btn.x(), (int) btn.y(), (int) btn.width(), (int) btn.height(), 6, 6);
        g.setFont(new Font("SF Pro Text", Font.PLAIN, 9));
        FontMetrics fm = g.getFontMetrics();
        String text = "+ L.H.";
        int textX = (int) (btn.x() + (btn.width() - fm.stringWidth(text)) / 2);
        int textY = (int) (btn.y() + (btn.height() + fm.getAscent() - fm.getDescent()) / 2);
        g.drawString(text, textX, textY);
    }

    private void drawInstrumentName(Graphics2D g, String name, double staffTop, int staffHeight) {
        g.setColor(new Color(30, 30, 30));
        g.setFont(new Font("SF Pro Text", Font.PLAIN, 11));
        FontMetrics fm = g.getFontMetrics();
        int textWidth = fm.stringWidth(name);
        double textX = RenderContext.STAFF_START_X - textWidth - 6;
        if (textX < 2) textX = 2;
        double textY = staffTop + staffHeight / 2.0 + fm.getAscent() / 2.0 - 2;
        g.drawString(name, (float) textX, (float) textY);
    }

    private void drawTabStaffLines(Graphics2D g, double x, double width, double staffTop, int stringCount) {
        g.setColor(RenderContext.STAFF_LINE_COLOR);
        g.setStroke(RenderContext.STAFF_LINE_STROKE);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        for (int i = 0; i < stringCount; i++) {
            int y = (int) (staffTop + i * RenderContext.STAFF_SPACING);
            g.drawLine((int) x, y, (int) (x + width), y);
        }

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    private void drawTabClef(Graphics2D g, double staffTop, RenderContext ctx, int stringCount) {
        g.setColor(RenderContext.NOTE_COLOR);
        Font tabFont = new Font("SF Pro Text", Font.BOLD, 14);
        g.setFont(tabFont);
        FontMetrics fm = g.getFontMetrics();

        double tabStaffHeight = RenderContext.STAFF_SPACING * (stringCount - 1);
        double centerY = staffTop + tabStaffHeight / 2.0;
        double clefAreaCenter = RenderContext.STAFF_START_X + 20;

        String[] letters = {"T", "A", "B"};
        double lineHeight = fm.getHeight() * 0.85;
        double totalTextHeight = lineHeight * 2 + fm.getAscent();
        double startY = centerY - totalTextHeight / 2.0 + fm.getAscent();

        for (int i = 0; i < 3; i++) {
            int tw = fm.stringWidth(letters[i]);
            g.drawString(letters[i], (float)(clefAreaCenter - tw / 2.0), (float)(startY + i * lineHeight));
        }
    }

    private void drawCrossMeasureTies(Graphics2D g, Staff staff, int staffIndex, ScoreLayout layout) {
        double staffTop = layout.getStaffTop(staffIndex);

        for (int mi = 0; mi < staff.measureCount() - 1; mi++) {
            Measure measure = staff.getMeasure(mi);
            Measure nextMeasure = staff.getMeasure(mi + 1);
            List<NoteOrRest> elements = measure.getElements();

            if (elements.isEmpty()) continue;

            NoteOrRest lastElement = elements.get(elements.size() - 1);

            if (lastElement instanceof Note note && note.isTiedToNext()) {
                int lastIdx = elements.size() - 1;
                ScoreLayout.NoteLayout fromNL = findLayoutByIndex(layout, staffIndex, mi, lastIdx);
                List<NoteOrRest> nextElements = nextMeasure.getElements();

                for (int j = 0; j < nextElements.size(); j++) {
                    NoteOrRest nextEl = nextElements.get(j);
                    if (nextEl instanceof Note nextNote
                            && nextNote.getPitch().staffPosition() == note.getPitch().staffPosition()) {
                        ScoreLayout.NoteLayout toNL = findLayoutByIndex(layout, staffIndex, mi + 1, j);
                        if (fromNL != null && toNL != null) {
                            boolean above = TieRenderer.tieAbove(note.stemDirection());
                            tieRenderer.drawTie(g, fromNL.x(), fromNL.y(), toNL.x(), toNL.y(), above);
                        }
                        break;
                    } else if (nextEl instanceof Chord nextChord
                            && nextChord.containsPitch(note.getPitch().staffPosition())) {
                        ScoreLayout.NoteLayout toNL = findLayoutByIndex(layout, staffIndex, mi + 1, j);
                        if (fromNL != null && toNL != null) {
                            double toY = RenderContext.staffPositionToY(note.getPitch().staffPosition(), staffTop);
                            boolean above = TieRenderer.tieAbove(note.stemDirection());
                            tieRenderer.drawTie(g, fromNL.x(), fromNL.y(), toNL.x(), toY, above);
                        }
                        break;
                    }
                }
            } else if (lastElement instanceof Chord chord && chord.isTiedToNext()) {
                int lastIdx = elements.size() - 1;
                ScoreLayout.NoteLayout fromNL = findLayoutByIndex(layout, staffIndex, mi, lastIdx);
                if (fromNL == null) continue;

                List<NoteOrRest> nextElements = nextMeasure.getElements();
                for (int j = 0; j < nextElements.size(); j++) {
                    NoteOrRest nextEl = nextElements.get(j);
                    if (nextEl instanceof Rest) continue;
                    ScoreLayout.NoteLayout toNL = findLayoutByIndex(layout, staffIndex, mi + 1, j);
                    if (toNL == null) break;

                    boolean above = TieRenderer.tieAbove(chord.stemDirection());
                    for (int sp : chord.getTiedToNextPitches()) {
                        double fromY = RenderContext.staffPositionToY(sp, staffTop);
                        double toY = fromY;

                        if (nextEl instanceof Chord nextChord && nextChord.containsPitch(sp)) {
                            toY = RenderContext.staffPositionToY(sp, staffTop);
                        } else if (nextEl instanceof Note nextNote
                                && nextNote.getPitch().staffPosition() == sp) {
                            toY = toNL.y();
                        } else {
                            continue;
                        }
                        tieRenderer.drawTie(g, fromNL.x(), fromY, toNL.x(), toY, above);
                    }
                    break;
                }
            } else if (lastElement instanceof TabNote tabNote && tabNote.isTiedToNext()) {
                int lastIdx = elements.size() - 1;
                ScoreLayout.NoteLayout fromNL = findLayoutByIndex(layout, staffIndex, mi, lastIdx);
                if (fromNL == null) continue;

                List<NoteOrRest> nextElements = nextMeasure.getElements();
                for (int j = 0; j < nextElements.size(); j++) {
                    if (nextElements.get(j) instanceof TabNote nextTab) {
                        ScoreLayout.NoteLayout toNL = findLayoutByIndex(layout, staffIndex, mi + 1, j);
                        if (toNL != null) {
                            for (TabNote.StringFret entry : tabNote.getEntries()) {
                                if (nextTab.hasString(entry.string())) {
                                    double fromY = staffTop + (entry.string() - 1) * RenderContext.STAFF_SPACING;
                                    double toY = staffTop + (entry.string() - 1) * RenderContext.STAFF_SPACING;
                                    tieRenderer.drawTie(g, fromNL.x(), fromY, toNL.x(), toY, false);
                                }
                            }
                        }
                        break;
                    }
                }
            }
        }
    }

    private ScoreLayout.NoteLayout findLayoutByIndex(ScoreLayout layout, int staffIndex,
                                                      int measureIndex, int elementIndex) {
        List<ScoreLayout.NoteLayout> layouts = layout.getNoteLayoutsForStaffMeasure(staffIndex, measureIndex);
        for (ScoreLayout.NoteLayout nl : layouts) {
            if (nl.elementIndex() == elementIndex) return nl;
        }
        return null;
    }
}
