package com.notation.rendering;

import com.notation.model.Duration;
import com.notation.model.Rest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Computes the optimal rests to fill remaining beats in a measure.
 * Follows standard music notation conventions for rest placement.
 */
public final class RestFiller {

    private RestFiller() {}

    /**
     * Returns a list of Rests that fill the given number of beats.
     * Uses greedy decomposition, then reverses to produce smallest-to-largest
     * order (standard music notation: short rests first, then longer rests).
     */
    public static List<Rest> fillBeats(double remainingBeats) {
        List<Rest> rests = new ArrayList<>();
        double remaining = remainingBeats;

        // Use greedy approach: pick the largest duration that fits
        Duration[] durations = Duration.values();

        while (remaining > 0.001) {
            boolean found = false;
            for (Duration d : durations) {
                if (d.getBeats() <= remaining + 0.001) {
                    rests.add(new Rest(d));
                    remaining -= d.getBeats();
                    found = true;
                    break;
                }
            }
            if (!found) break; // safety: avoid infinite loop
        }

        // Reverse to get smallest-to-largest order
        Collections.reverse(rests);
        return rests;
    }

    /**
     * Returns true if the measure has no user-placed notes/rests and should
     * show a single whole rest (standard for empty measures in any time sig).
     */
    public static boolean isEmptyMeasureRest(double totalBeats, double usedBeats) {
        return usedBeats < 0.001;
    }
}
