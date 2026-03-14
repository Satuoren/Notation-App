package com.notation.input;

import com.notation.model.*;
import com.notation.rendering.RenderContext;
import com.notation.rendering.ScoreLayout;

public class ClickHandler {

    public record ClickResult(int measureIndex, Pitch pitch) {}

    /**
     * Maps a mouse click to a musical position (single-staff backward compat).
     */
    public ClickResult resolve(int mouseX, int mouseY, ScoreLayout layout, Accidental accidental) {
        return resolveForStaff(mouseX, mouseY, layout, accidental, layout.getStaffTop());
    }

    /**
     * Maps a mouse click to a musical position for a specific staff.
     */
    public ClickResult resolveForStaff(int mouseX, int mouseY, ScoreLayout layout,
                                        Accidental accidental, double staffTop) {
        double staffBottom = staffTop + RenderContext.STAFF_HEIGHT;
        double margin = RenderContext.STAFF_SPACING * 5;
        if (mouseY < staffTop - margin || mouseY > staffBottom + margin) {
            return null;
        }

        int measureIndex = layout.findMeasureAtX(mouseX);
        if (measureIndex < 0) return null;

        int staffPosition = RenderContext.yToStaffPosition(mouseY, staffTop);
        staffPosition = Math.max(-7, Math.min(21, staffPosition));
        Pitch pitch = Pitch.fromHalfSpacesFromTop(10 - staffPosition, accidental);

        return new ClickResult(measureIndex, pitch);
    }

    /**
     * Maps a mouse Y position to the nearest staff position for ghost note preview.
     */
    public Pitch resolveGhostPitch(int mouseY, ScoreLayout layout, Accidental accidental) {
        return resolveGhostPitchForStaff(mouseY, layout.getStaffTop(), accidental);
    }

    /**
     * Maps a mouse Y position to the nearest staff position for a specific staff.
     */
    public Pitch resolveGhostPitchForStaff(int mouseY, double staffTop, Accidental accidental) {
        int staffPosition = RenderContext.yToStaffPosition(mouseY, staffTop);
        staffPosition = Math.max(-7, Math.min(21, staffPosition));
        return Pitch.fromHalfSpacesFromTop(10 - staffPosition, accidental);
    }
}
