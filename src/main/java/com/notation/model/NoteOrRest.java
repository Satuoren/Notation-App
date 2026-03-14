package com.notation.model;

public sealed interface NoteOrRest permits Note, Rest, Chord, TabNote {
    Duration getDuration();

    default double getBeats() {
        return getDuration().getBeats();
    }
}
