package com.notation.rendering;

import com.notation.font.SMuFLGlyphs;
import com.notation.model.*;
import com.notation.model.DrumMap;
import com.notation.model.Note.StemDirection;

import java.awt.*;
import java.util.List;

public class NoteRenderer {

    /**
     * Draw a single note at the given position.
     *
     * @param beamed true if this note is part of a beam group (don't draw flag)
     */
    public void drawNote(Graphics2D g, Note note, double x, double y,
                         RenderContext ctx, boolean beamed, Color color) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Draw accidental
        if (note.getPitch().getAccidental() != Accidental.NONE) {
            drawAccidental(g, note.getPitch().getAccidental(), x, y, ctx, color);
        }

        // Draw notehead
        drawNotehead(g, note, x, y, ctx, color);

        // Draw stem (skip for beamed notes — BeamRenderer handles their stems)
        if (note.getDuration().hasStem() && !beamed) {
            drawStem(g, note, x, y, color);
        }

        // Draw flag (only if not beamed and duration requires it)
        if (!beamed && note.getDuration().hasFlag()) {
            drawFlag(g, note, x, y, ctx, color);
        }

        // Draw ledger lines
        if (note.getPitch().needsLedgerLines()) {
            drawLedgerLines(g, note, x, y, color);
        }

        // Draw augmentation dot
        if (note.isDotted()) {
            drawDot(g, x, y, note.getPitch().staffPosition(), ctx, color);
        }
    }

    public void drawNote(Graphics2D g, Note note, double x, double y,
                         RenderContext ctx, boolean beamed) {
        drawNote(g, note, x, y, ctx, beamed, RenderContext.NOTE_COLOR);
    }

    /**
     * Draw a note on a percussion staff with appropriate notehead type.
     */
    public void drawPercussionNote(Graphics2D g, Note note, double x, double y,
                                    RenderContext ctx, boolean beamed, Color color) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        // Draw percussion notehead based on DrumMap
        drawPercussionNotehead(g, note, x, y, ctx, color);

        if (note.getDuration().hasStem() && !beamed) {
            drawStem(g, note, x, y, color);
        }
        if (!beamed && note.getDuration().hasFlag()) {
            drawFlag(g, note, x, y, ctx, color);
        }
        if (note.getPitch().needsLedgerLines()) {
            drawLedgerLines(g, note, x, y, color);
        }
        if (note.isDotted()) {
            drawDot(g, x, y, note.getPitch().staffPosition(), ctx, color);
        }
    }

    public void drawPercussionNote(Graphics2D g, Note note, double x, double y,
                                    RenderContext ctx, boolean beamed) {
        drawPercussionNote(g, note, x, y, ctx, beamed, RenderContext.NOTE_COLOR);
    }

    private void drawNotehead(Graphics2D g, Note note, double x, double y,
                              RenderContext ctx, Color color) {
        g.setColor(color);
        g.setFont(ctx.getBravuraFont());
        char glyph = SMuFLGlyphs.noteheadGlyph(note.getDuration());
        double headX = x + RenderContext.NOTEHEAD_STEM_OFFSET;
        g.drawString(String.valueOf(glyph), (float) headX, (float) y);
    }

    private void drawPercussionNotehead(Graphics2D g, Note note, double x, double y,
                                         RenderContext ctx, Color color) {
        g.setColor(color);
        g.setFont(ctx.getBravuraFont());

        int staffPos = note.getPitch().staffPosition();
        DrumMap.DrumVoice voice = DrumMap.getVoiceAtIndex(staffPos, note.getDrumVoiceIndex());
        DrumMap.NoteheadType noteheadType = voice.notehead();

        char glyph = percussionGlyph(noteheadType, note.getDuration());

        double headX = x + RenderContext.NOTEHEAD_STEM_OFFSET;
        g.drawString(String.valueOf(glyph), (float) headX, (float) y);
    }

    /** Maps a DrumMap notehead type to the appropriate SMuFL glyph. */
    private static char percussionGlyph(DrumMap.NoteheadType type, Duration duration) {
        return switch (type) {
            case X -> SMuFLGlyphs.noteheadXGlyph(duration);
            case X_CIRCLE -> SMuFLGlyphs.NOTEHEAD_X_CIRCLE;
            case DIAMOND -> SMuFLGlyphs.NOTEHEAD_DIAMOND;
            case NORMAL -> SMuFLGlyphs.noteheadGlyph(duration);
        };
    }

    private void drawStem(Graphics2D g, Note note, double x, double y, Color color) {
        g.setColor(color);
        g.setStroke(RenderContext.STEM_STROKE);

        StemDirection dir = note.stemDirection();
        double headX = x + RenderContext.NOTEHEAD_STEM_OFFSET;
        double stemX;
        double stemStartY;
        double stemEndY;

        if (dir == StemDirection.UP) {
            // Stem on right side of notehead, going up
            stemX = headX + RenderContext.NOTEHEAD_WIDTH - 0.5;
            stemStartY = y;
            stemEndY = y - RenderContext.STEM_LENGTH;
        } else {
            // Stem on left side of notehead, going down
            stemX = headX + 1.0;
            stemStartY = y;
            stemEndY = y + RenderContext.STEM_LENGTH;
        }

        g.drawLine((int) stemX, (int) stemStartY, (int) stemX, (int) stemEndY);
    }

    /**
     * Returns the Y coordinate of the stem tip for this note.
     */
    public static double getStemTipY(Note note, double noteY) {
        if (note.stemDirection() == StemDirection.UP) {
            return noteY - RenderContext.STEM_LENGTH;
        } else {
            return noteY + RenderContext.STEM_LENGTH;
        }
    }

    /**
     * Returns the X coordinate of the stem for this note.
     */
    public static double getStemX(Note note, double noteX) {
        double headX = noteX + RenderContext.NOTEHEAD_STEM_OFFSET;
        if (note.stemDirection() == StemDirection.UP) {
            return headX + RenderContext.NOTEHEAD_WIDTH - 0.5;
        } else {
            return headX + 1.0;
        }
    }

    private void drawFlag(Graphics2D g, Note note, double x, double y,
                          RenderContext ctx, Color color) {
        g.setColor(color);
        g.setFont(ctx.getBravuraFont());

        StemDirection dir = note.stemDirection();
        char flagChar = SMuFLGlyphs.flagGlyph(note.getDuration(), dir);
        if (flagChar == '\0') return;

        double stemX = getStemX(note, x);
        double stemTipY = getStemTipY(note, y);

        // Flag is drawn at the stem tip
        g.drawString(String.valueOf(flagChar), (float) stemX, (float) stemTipY);
    }

    private void drawAccidental(Graphics2D g, Accidental accidental, double x, double y,
                                RenderContext ctx, Color color) {
        g.setColor(color);
        g.setFont(ctx.getBravuraFont());
        char glyph = accidental.getSmuflGlyph();
        // Draw accidental to the left of the notehead
        float accX = (float) (x - RenderContext.STAFF_SPACING * 1.2);
        g.drawString(String.valueOf(glyph), accX, (float) y);
    }

    private void drawLedgerLines(Graphics2D g, Note note, double x, double y, Color color) {
        g.setColor(color);
        g.setStroke(RenderContext.LEDGER_STROKE);

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        double lineWidth = RenderContext.NOTEHEAD_WIDTH * 1.4;
        double lineStartX = x - (lineWidth - RenderContext.NOTEHEAD_WIDTH) / 2;

        int staffPos = note.getPitch().staffPosition();

        if (note.getPitch().isBelowStaff()) {
            // Draw ledger lines below staff
            // Staff bottom line is E4 (staffPos=2). Ledger lines at C4(0), A3(-2), etc.
            // Lines are at even staff positions from 0 downward
            for (int pos = 0; pos >= staffPos; pos -= 2) {
                double ledgerY = RenderContext.staffPositionToY(pos, 0);
                // Adjust relative to actual staffTop - caller provides y relative to staffTop already
                // We need the absolute staffTop. Compute from note's y.
                double staffTop = y - (10 - staffPos) * (RenderContext.STAFF_SPACING / 2.0);
                ledgerY = staffTop + (10 - pos) * (RenderContext.STAFF_SPACING / 2.0);
                g.drawLine((int) lineStartX, (int) ledgerY,
                        (int) (lineStartX + lineWidth), (int) ledgerY);
            }
        } else if (note.getPitch().isAboveStaff()) {
            // Draw ledger lines above staff
            // Staff top line is F5 (staffPos=10). Ledger lines at A5(12), C6(14), etc.
            for (int pos = 12; pos <= staffPos; pos += 2) {
                double staffTop = y - (10 - staffPos) * (RenderContext.STAFF_SPACING / 2.0);
                double ledgerY = staffTop + (10 - pos) * (RenderContext.STAFF_SPACING / 2.0);
                g.drawLine((int) lineStartX, (int) ledgerY,
                        (int) (lineStartX + lineWidth), (int) ledgerY);
            }
        }

        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    // ─────────────────────────────────────────────────────────
    // Chord rendering
    // ─────────────────────────────────────────────────────────

    /**
     * Draw a chord (multiple noteheads with a single stem) at the given X position.
     * staffTop is needed to compute Y positions for each pitch.
     */
    public void drawChord(Graphics2D g, Chord chord, double x, double staffTop,
                          RenderContext ctx, boolean beamed, Color color) {
        drawChord(g, chord, x, staffTop, ctx, beamed, color, false);
    }

    public void drawChord(Graphics2D g, Chord chord, double x, double staffTop,
                          RenderContext ctx, boolean beamed, Color color, boolean isPercussion) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        List<Pitch> pitches = chord.getPitches();
        StemDirection dir = chord.stemDirection();

        // Draw each notehead
        for (Pitch pitch : pitches) {
            double noteY = RenderContext.staffPositionToY(pitch.staffPosition(), staffTop);

            // Draw accidental
            if (pitch.getAccidental() != Accidental.NONE) {
                drawAccidentalDirect(g, pitch.getAccidental(), x, noteY, ctx, color);
            }

            // Draw notehead glyph
            g.setColor(color);
            g.setFont(ctx.getBravuraFont());
            char glyph;
            if (isPercussion) {
                int staffPos = pitch.staffPosition();
                int voiceIdx = chord.getDrumVoiceIndex(staffPos);
                DrumMap.DrumVoice voice = DrumMap.getVoiceAtIndex(staffPos, voiceIdx);
                glyph = percussionGlyph(voice.notehead(), chord.getDuration());
            } else {
                glyph = SMuFLGlyphs.noteheadGlyph(chord.getDuration());
            }
            double headX = x + RenderContext.NOTEHEAD_STEM_OFFSET;
            g.drawString(String.valueOf(glyph), (float) headX, (float) noteY);

            // Draw ledger lines for this pitch
            if (pitch.needsLedgerLines()) {
                drawLedgerLinesForPitch(g, pitch, x, noteY, color);
            }
        }

        // Draw single stem spanning from outermost notehead + stem length
        if (chord.getDuration().hasStem() && !beamed) {
            drawChordStem(g, chord, x, staffTop, color);
        }

        // Draw flag
        if (!beamed && chord.getDuration().hasFlag()) {
            drawChordFlag(g, chord, x, staffTop, ctx, color);
        }

        // Draw augmentation dots for each pitch in chord
        if (chord.isDotted()) {
            for (Pitch pitch : pitches) {
                double noteY = RenderContext.staffPositionToY(pitch.staffPosition(), staffTop);
                drawDot(g, x, noteY, pitch.staffPosition(), ctx, color);
            }
        }
    }

    public void drawChord(Graphics2D g, Chord chord, double x, double staffTop,
                          RenderContext ctx, boolean beamed) {
        drawChord(g, chord, x, staffTop, ctx, beamed, RenderContext.NOTE_COLOR, false);
    }

    public void drawChord(Graphics2D g, Chord chord, double x, double staffTop,
                          RenderContext ctx, boolean beamed, boolean isPercussion) {
        drawChord(g, chord, x, staffTop, ctx, beamed, RenderContext.NOTE_COLOR, isPercussion);
    }

    private void drawChordStem(Graphics2D g, Chord chord, double x, double staffTop, Color color) {
        g.setColor(color);
        g.setStroke(RenderContext.STEM_STROKE);

        StemDirection dir = chord.stemDirection();
        double headX = x + RenderContext.NOTEHEAD_STEM_OFFSET;

        Pitch lowest = chord.getLowestPitch();
        Pitch highest = chord.getHighestPitch();
        double lowestY = RenderContext.staffPositionToY(lowest.staffPosition(), staffTop);
        double highestY = RenderContext.staffPositionToY(highest.staffPosition(), staffTop);

        double stemX;
        double stemStartY;
        double stemEndY;

        if (dir == StemDirection.UP) {
            stemX = headX + RenderContext.NOTEHEAD_WIDTH - 0.5;
            stemStartY = lowestY;  // bottom notehead
            stemEndY = highestY - RenderContext.STEM_LENGTH;  // extends above top notehead
        } else {
            stemX = headX + 1.0;
            stemStartY = highestY;  // top notehead
            stemEndY = lowestY + RenderContext.STEM_LENGTH;  // extends below bottom notehead
        }

        g.drawLine((int) stemX, (int) stemStartY, (int) stemX, (int) stemEndY);
    }

    private void drawChordFlag(Graphics2D g, Chord chord, double x, double staffTop,
                                RenderContext ctx, Color color) {
        g.setColor(color);
        g.setFont(ctx.getBravuraFont());

        StemDirection dir = chord.stemDirection();
        char flagChar = SMuFLGlyphs.flagGlyph(chord.getDuration(), dir);
        if (flagChar == '\0') return;

        double headX = x + RenderContext.NOTEHEAD_STEM_OFFSET;
        double stemX;
        double stemTipY;

        if (dir == StemDirection.UP) {
            stemX = headX + RenderContext.NOTEHEAD_WIDTH - 0.5;
            double highestY = RenderContext.staffPositionToY(chord.getHighestPitch().staffPosition(), staffTop);
            stemTipY = highestY - RenderContext.STEM_LENGTH;
        } else {
            stemX = headX + 1.0;
            double lowestY = RenderContext.staffPositionToY(chord.getLowestPitch().staffPosition(), staffTop);
            stemTipY = lowestY + RenderContext.STEM_LENGTH;
        }

        g.drawString(String.valueOf(flagChar), (float) stemX, (float) stemTipY);
    }

    /**
     * Returns the stem tip Y for a chord.
     */
    public static double getChordStemTipY(Chord chord, double staffTop) {
        StemDirection dir = chord.stemDirection();
        if (dir == StemDirection.UP) {
            double highestY = RenderContext.staffPositionToY(chord.getHighestPitch().staffPosition(), staffTop);
            return highestY - RenderContext.STEM_LENGTH;
        } else {
            double lowestY = RenderContext.staffPositionToY(chord.getLowestPitch().staffPosition(), staffTop);
            return lowestY + RenderContext.STEM_LENGTH;
        }
    }

    private void drawAccidentalDirect(Graphics2D g, Accidental accidental, double x, double y,
                                       RenderContext ctx, Color color) {
        g.setColor(color);
        g.setFont(ctx.getBravuraFont());
        char glyph = accidental.getSmuflGlyph();
        float accX = (float) (x - RenderContext.STAFF_SPACING * 1.2);
        g.drawString(String.valueOf(glyph), accX, (float) y);
    }

    private void drawLedgerLinesForPitch(Graphics2D g, Pitch pitch, double x, double y, Color color) {
        g.setColor(color);
        g.setStroke(RenderContext.LEDGER_STROKE);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);

        double lineWidth = RenderContext.NOTEHEAD_WIDTH * 1.4;
        double lineStartX = x - (lineWidth - RenderContext.NOTEHEAD_WIDTH) / 2;
        int staffPos = pitch.staffPosition();

        if (pitch.isBelowStaff()) {
            for (int pos = 0; pos >= staffPos; pos -= 2) {
                double staffTop = y - (10 - staffPos) * (RenderContext.STAFF_SPACING / 2.0);
                double ledgerY = staffTop + (10 - pos) * (RenderContext.STAFF_SPACING / 2.0);
                g.drawLine((int) lineStartX, (int) ledgerY, (int) (lineStartX + lineWidth), (int) ledgerY);
            }
        } else if (pitch.isAboveStaff()) {
            for (int pos = 12; pos <= staffPos; pos += 2) {
                double staffTop = y - (10 - staffPos) * (RenderContext.STAFF_SPACING / 2.0);
                double ledgerY = staffTop + (10 - pos) * (RenderContext.STAFF_SPACING / 2.0);
                g.drawLine((int) lineStartX, (int) ledgerY, (int) (lineStartX + lineWidth), (int) ledgerY);
            }
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
    }

    // ─────────────────────────────────────────────────────────
    // Tablature note rendering
    // ─────────────────────────────────────────────────────────

    /**
     * Draw a tablature note (fret number on a string line).
     */
    public void drawTabNote(Graphics2D g, TabNote tabNote, double x, double staffTop,
                            RenderContext ctx, Color color) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Font tabFont = new Font("SF Pro Text", Font.BOLD, 12);
        g.setFont(tabFont);
        FontMetrics fm = g.getFontMetrics();

        // Draw fret number for each string entry
        for (TabNote.StringFret entry : tabNote.getEntries()) {
            double entryY = staffTop + (entry.string() - 1) * RenderContext.STAFF_SPACING;
            String fretText = String.valueOf(entry.fret());
            int textWidth = fm.stringWidth(fretText);
            int textHeight = fm.getAscent();

            // Draw white background to clear the staff line behind the number
            g.setColor(RenderContext.BACKGROUND_COLOR);
            g.fillRect((int)(x - textWidth / 2.0 - 2), (int)(entryY - textHeight / 2.0 - 1),
                    textWidth + 4, textHeight + 2);

            // Draw fret number
            g.setColor(color);
            g.drawString(fretText, (float)(x - textWidth / 2.0), (float)(entryY + textHeight / 2.0 - 1));
        }
    }

    public void drawTabNote(Graphics2D g, TabNote tabNote, double x, double staffTop, RenderContext ctx) {
        drawTabNote(g, tabNote, x, staffTop, ctx, RenderContext.NOTE_COLOR);
    }

    /**
     * Draw an augmentation dot to the right of a notehead.
     * If the note sits on a line, nudge the dot up by half a space.
     */
    private void drawDot(Graphics2D g, double x, double y, int staffPosition,
                         RenderContext ctx, Color color) {
        g.setColor(color);
        double dotX = x + RenderContext.NOTEHEAD_STEM_OFFSET + RenderContext.NOTEHEAD_WIDTH + 4;
        double dotY = y;
        // If on a staff line (even staff position), nudge dot up
        if (staffPosition % 2 == 0) {
            dotY -= RenderContext.STAFF_SPACING / 4.0;
        }
        int dotSize = 4;
        g.fillOval((int) dotX, (int) (dotY - dotSize / 2.0), dotSize, dotSize);
    }
}
