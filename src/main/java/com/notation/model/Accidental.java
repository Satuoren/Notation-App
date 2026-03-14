package com.notation.model;

public enum Accidental {
    NONE('\0', ""),
    SHARP('\uE262', "\u266F"),
    FLAT('\uE260', "\u266D"),
    NATURAL('\uE261', "\u266E");

    private final char smuflGlyph;
    private final String unicodeSymbol;

    Accidental(char smuflGlyph, String unicodeSymbol) {
        this.smuflGlyph = smuflGlyph;
        this.unicodeSymbol = unicodeSymbol;
    }

    public char getSmuflGlyph() {
        return smuflGlyph;
    }

    public String getUnicodeSymbol() {
        return unicodeSymbol;
    }
}
