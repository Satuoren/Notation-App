package com.notation.playback;

import com.notation.model.*;
import com.notation.model.Pitch.NoteName;

import javax.sound.midi.*;
import javax.swing.*;
import java.io.File;
import java.util.*;

/**
 * MIDI playback engine that plays the score on a background thread
 * and reports position updates for the UI playback bar.
 *
 * Handles clef transposition, key signature accidentals, and
 * per-instrument MIDI program mapping.
 */
public class PlaybackEngine {

    public interface PlaybackListener {
        void onPositionChanged(int measureIndex, double beatPosition);
        void onPlaybackFinished();
    }

    private volatile boolean playing;
    private Synthesizer synthesizer;
    private Thread playbackThread;

    private Set<Integer> mutedStaves = Collections.emptySet();
    private boolean metronomeEnabled = false;

    /**
     * Start playback from the given measure.
     */
    public void start(Score score, int startMeasure, PlaybackListener listener) {
        start(score, startMeasure, listener, Collections.emptySet(), false);
    }

    /**
     * Start playback from the given measure, with specified staves muted.
     */
    public void start(Score score, int startMeasure, PlaybackListener listener, Set<Integer> mutedStaves) {
        start(score, startMeasure, listener, mutedStaves, false);
    }

    /**
     * Start playback with muted staves and metronome option.
     */
    public void start(Score score, int startMeasure, PlaybackListener listener,
                      Set<Integer> mutedStaves, boolean metronomeEnabled) {
        if (playing) return;

        this.mutedStaves = mutedStaves != null ? mutedStaves : Collections.emptySet();
        this.metronomeEnabled = metronomeEnabled;
        playing = true;
        playbackThread = new Thread(() -> playbackLoop(score, startMeasure, listener), "PlaybackEngine");
        playbackThread.setDaemon(true);
        playbackThread.start();
    }

    /**
     * Stop playback.
     */
    public void stop() {
        playing = false;
    }

    public boolean isPlaying() {
        return playing;
    }

    private void playbackLoop(Score score, int startMeasure, PlaybackListener listener) {
        try {
            // Open MIDI synthesizer
            synthesizer = MidiSystem.getSynthesizer();
            synthesizer.open();

            // Try to load a higher-quality soundbank
            loadBestSoundbank();

            MidiChannel[] channels = synthesizer.getChannels();
            int staffCount = score.staffCount();

            // Map each staff to a MIDI channel. Percussion staves use channel 10 (index 9).
            int[] staffChannelMap = new int[staffCount];
            int nextChannel = 0;
            for (int i = 0; i < staffCount; i++) {
                Staff staff = score.getStaff(i);
                if (staff.getClef() == Staff.ClefType.PERCUSSION) {
                    staffChannelMap[i] = 9; // MIDI channel 10
                } else {
                    if (nextChannel == 9) nextChannel++; // skip channel 10
                    staffChannelMap[i] = nextChannel % channels.length;
                    int program = midiProgramForInstrument(staff.getInstrumentName());
                    channels[staffChannelMap[i]].programChange(program);
                    nextChannel++;
                }
            }

            // Warm up the synthesizer to avoid sluggish first notes.
            // Play a silent note and wait for the audio pipeline to stabilize.
            channels[0].noteOn(60, 1);
            Thread.sleep(50);
            channels[0].noteOff(60);
            Thread.sleep(250);

            int bpm = score.getTempo();
            double msPerBeat = 60000.0 / bpm;
            int totalMeasures = score.getPrimaryStaff().measureCount();

            // Track sustained notes across measure boundaries (for ties)
            Map<Integer, Set<Integer>> sustainedNotes = new HashMap<>();
            for (int i = 0; i < staffCount; i++) {
                sustainedNotes.put(i, new HashSet<>());
            }

            // Metronome state
            TimeSignature timeSig = score.getPrimaryStaff().getTimeSignature();
            MidiChannel percChannel = channels[9]; // channel 10 for percussion
            // Metronome click MIDI notes (General MIDI percussion)
            int metroAccent = 76;  // high wood block (beat 1)
            int metroClick = 77;   // low wood block (other beats)

            for (int mi = startMeasure; mi < totalMeasures && playing; mi++) {
                double totalBeats = score.getPrimaryStaff().getTimeSignature().totalBeats();

                // Compute metronome beat positions for this measure
                List<Double> metroBeatPositions = new ArrayList<>();
                Set<Integer> metroFiredBeats = new HashSet<>();
                if (metronomeEnabled) {
                    double beatGroupSize = timeSig.beatGroupSize();
                    // For compound meters (6/8, 9/8, 12/8), group by dotted-quarter (1.5 beats)
                    // For simple meters, use quarter-note beats
                    if (timeSig.denominator() == 8 && timeSig.numerator() % 3 == 0 && timeSig.numerator() > 3) {
                        // Compound: clicks on each dotted-quarter
                        for (double b = 0; b < totalBeats; b += 1.5) {
                            metroBeatPositions.add(b);
                        }
                    } else {
                        // Simple: clicks on each denominator beat
                        double beatUnit = 4.0 / timeSig.denominator();
                        for (double b = 0; b < totalBeats; b += beatUnit) {
                            metroBeatPositions.add(b);
                        }
                    }
                }

                // Build note events for each staff in this measure
                List<List<NoteEvent>> staffEvents = new ArrayList<>();
                for (int si = 0; si < staffCount; si++) {
                    Staff staff = score.getStaff(si);
                    if (mi >= staff.measureCount()) {
                        staffEvents.add(Collections.emptyList());
                        continue;
                    }
                    Measure measure = staff.getMeasure(mi);
                    staffEvents.add(buildNoteEvents(measure, staff));
                }

                // Step through this measure in small time increments
                double beatPosition = 0;
                double stepMs = 8.0;
                double beatIncrement = stepMs / msPerBeat;

                long measureStartNanos = System.nanoTime();

                while (beatPosition < totalBeats && playing) {
                    final int currentMeasure = mi;
                    final double currentBeat = beatPosition;

                    // Process note events at this beat position (state-tracking approach)
                    for (int si = 0; si < staffCount; si++) {
                        if (mutedStaves.contains(si)) continue;
                        int channelIdx = staffChannelMap[si];
                        MidiChannel channel = channels[channelIdx];
                        Set<Integer> sustained = sustainedNotes.get(si);

                        for (NoteEvent event : staffEvents.get(si)) {
                            // Note on: trigger once when we reach the start beat
                            if (!event.firedOn && beatPosition >= event.beatStart) {
                                event.firedOn = true;
                                if (event.midiNumber >= 0) {
                                    if (event.tiedFromPrevious && sustained.contains(event.midiNumber)) {
                                        // Don't re-attack — note is sustained from tie
                                    } else {
                                        channel.noteOn(event.midiNumber, 90);
                                        sustained.add(event.midiNumber);
                                    }
                                }
                            }

                            // Note off: trigger once when we reach the end beat
                            if (!event.firedOff && beatPosition >= event.beatEnd) {
                                event.firedOff = true;
                                if (event.midiNumber >= 0 && !event.tiedToNext) {
                                    channel.noteOff(event.midiNumber);
                                    sustained.remove(event.midiNumber);
                                }
                            }
                        }
                    }

                    // Fire metronome clicks
                    if (metronomeEnabled) {
                        for (int bi = 0; bi < metroBeatPositions.size(); bi++) {
                            if (!metroFiredBeats.contains(bi) && beatPosition >= metroBeatPositions.get(bi)) {
                                metroFiredBeats.add(bi);
                                int note = (bi == 0) ? metroAccent : metroClick;
                                int velocity = (bi == 0) ? 100 : 70;
                                percChannel.noteOn(note, velocity);
                            }
                        }
                    }

                    // Report position to UI
                    SwingUtilities.invokeLater(() -> listener.onPositionChanged(currentMeasure, currentBeat));

                    // Advance time with drift correction
                    beatPosition += beatIncrement;
                    double expectedElapsedMs = beatPosition * msPerBeat;
                    double actualElapsedMs = (System.nanoTime() - measureStartNanos) / 1_000_000.0;
                    long sleepMs = Math.max(1, (long) (expectedElapsedMs - actualElapsedMs));

                    try {
                        Thread.sleep(sleepMs);
                    } catch (InterruptedException e) {
                        playing = false;
                        break;
                    }
                }

                // At measure boundary: turn off notes that aren't tied to next measure
                for (int si = 0; si < staffCount; si++) {
                    if (mutedStaves.contains(si)) continue;
                    int channelIdx = staffChannelMap[si];
                    MidiChannel channel = channels[channelIdx];
                    Set<Integer> sustained = sustainedNotes.get(si);

                    Set<Integer> tiedForward = new HashSet<>();
                    for (NoteEvent event : staffEvents.get(si)) {
                        if (event.tiedToNext && event.midiNumber >= 0) {
                            tiedForward.add(event.midiNumber);
                        }
                    }

                    Iterator<Integer> it = sustained.iterator();
                    while (it.hasNext()) {
                        int midi = it.next();
                        if (!tiedForward.contains(midi)) {
                            channel.noteOff(midi);
                            it.remove();
                        }
                    }
                }
            }

            // Let the last notes ring out briefly before cleanup
            if (playing) {
                try { Thread.sleep(200); } catch (InterruptedException ignored) {}
            }

        } catch (MidiUnavailableException e) {
            System.err.println("MIDI unavailable: " + e.getMessage());
        } catch (InterruptedException e) {
            // Warm-up sleep interrupted, exit gracefully
        } finally {
            if (synthesizer != null && synthesizer.isOpen()) {
                for (MidiChannel ch : synthesizer.getChannels()) {
                    if (ch != null) ch.allNotesOff();
                }
                synthesizer.close();
            }
            playing = false;
            SwingUtilities.invokeLater(listener::onPlaybackFinished);
        }
    }

    // ─────────────────────────────────────────────────────────
    // Soundbank loading
    // ─────────────────────────────────────────────────────────

    /**
     * Attempts to load a higher-quality soundbank than the built-in default.
     * On macOS, the system DLS or SoundFont files provide much better instrument
     * samples than Java's emergency soundbank.
     */
    private void loadBestSoundbank() {
        // Try system soundfont paths (macOS)
        String[] soundfontPaths = {
                "/System/Library/Components/CoreAudio.component/Contents/Resources/gs_instruments.dls",
                "/Library/Audio/Sounds/Banks/gs_instruments.dls"
        };

        for (String path : soundfontPaths) {
            File sf = new File(path);
            if (sf.exists()) {
                try {
                    Soundbank sb = MidiSystem.getSoundbank(sf);
                    Soundbank defaultSb = synthesizer.getDefaultSoundbank();
                    if (defaultSb != null) {
                        synthesizer.unloadAllInstruments(defaultSb);
                    }
                    synthesizer.loadAllInstruments(sb);
                    return;
                } catch (Exception e) {
                    // Fall through to default
                }
            }
        }

        // Fall back to default soundbank
        Soundbank sb = synthesizer.getDefaultSoundbank();
        if (sb != null) {
            synthesizer.loadAllInstruments(sb);
        }
    }

    // ─────────────────────────────────────────────────────────
    // Instrument mapping
    // ─────────────────────────────────────────────────────────

    /**
     * Maps instrument names to General MIDI program numbers.
     */
    private int midiProgramForInstrument(String instrumentName) {
        if (instrumentName == null || instrumentName.isEmpty()) return 0;
        String name = instrumentName.toLowerCase();

        if (name.contains("piano"))     return 0;   // Acoustic Grand Piano
        if (name.contains("violin"))    return 40;  // Violin
        if (name.contains("viola"))     return 41;  // Viola
        if (name.contains("cello"))     return 42;  // Cello
        if (name.contains("double bass") || name.contains("contrabass")) return 43; // Contrabass
        if (name.contains("flute"))     return 73;  // Flute
        if (name.contains("oboe"))      return 68;  // Oboe
        if (name.contains("clarinet"))  return 71;  // Clarinet
        if (name.contains("bassoon"))   return 70;  // Bassoon
        if (name.contains("trumpet"))   return 56;  // Trumpet
        if (name.contains("french horn") || name.contains("horn")) return 60; // French Horn
        if (name.contains("trombone"))  return 57;  // Trombone
        if (name.contains("tuba"))      return 58;  // Tuba
        if (name.contains("guitar"))    return 24;  // Acoustic Guitar (Nylon)
        if (name.contains("harp"))      return 46;  // Harp
        if (name.contains("voice") || name.contains("vocal")) return 52; // Choir Aahs

        return 0; // Default to piano
    }

    // ─────────────────────────────────────────────────────────
    // Clef + key signature aware MIDI number computation
    // ─────────────────────────────────────────────────────────

    /**
     * Computes the correct MIDI note number for a note, accounting for:
     * 1. Clef transposition (bass clef notes are stored as treble-clef display positions)
     * 2. Key signature accidentals (e.g., F# in G Major when note has no explicit accidental)
     */
    private int computeMidiNumber(Note note, Staff staff) {
        Pitch pitch = note.getPitch();
        Staff.ClefType clef = staff.getClef();
        KeySignature keySig = staff.getKeySignature();

        // Step 1: Adjust staff position for clef
        // Notes are stored with treble-clef-assumed staff positions.
        // Bass clef displays 12 diatonic steps lower; alto clef 6 steps lower.
        int clefOffset = clefOffset(clef);
        int displayStaffPos = pitch.staffPosition();
        int realStaffPos = displayStaffPos + clefOffset;

        // Convert real staff position back to note name + octave
        int octave = 4 + realStaffPos / 7;
        int noteIndex = realStaffPos % 7;
        if (noteIndex < 0) {
            noteIndex += 7;
            octave--;
        }
        NoteName realNoteName = NoteName.values()[noteIndex];

        // Step 2: Compute base MIDI number (no accidental)
        int[] semitones = {0, 2, 4, 5, 7, 9, 11}; // C, D, E, F, G, A, B
        int midi = (octave + 1) * 12 + semitones[noteIndex];

        // Step 3: Apply accidental (explicit or from key signature)
        Accidental acc = pitch.getAccidental();
        if (acc == Accidental.SHARP) {
            midi += 1;
        } else if (acc == Accidental.FLAT) {
            midi -= 1;
        } else if (acc == Accidental.NATURAL) {
            // Explicit natural — overrides key signature, no adjustment
        } else {
            // NONE — apply key signature
            midi += keySignatureAdjustment(keySig, realNoteName);
        }

        return midi;
    }

    /**
     * Returns the diatonic step offset for a clef relative to treble clef.
     * Treble: 0, Bass: -12, Alto: -6
     */
    private int clefOffset(Staff.ClefType clef) {
        return switch (clef) {
            case TREBLE, PERCUSSION -> 0;
            case BASS -> -12;
            case ALTO -> -6;
        };
    }

    /**
     * Returns the semitone adjustment for a note name based on the key signature.
     * For example, in G Major (1 sharp), F returns +1 (F#).
     */
    private int keySignatureAdjustment(KeySignature keySig, NoteName noteName) {
        if (keySig.getCount() == 0) return 0;

        // Order of sharps: F C G D A E B
        NoteName[] sharpOrder = {NoteName.F, NoteName.C, NoteName.G, NoteName.D, NoteName.A, NoteName.E, NoteName.B};
        // Order of flats:  B E A D G C F
        NoteName[] flatOrder = {NoteName.B, NoteName.E, NoteName.A, NoteName.D, NoteName.G, NoteName.C, NoteName.F};

        NoteName[] order = keySig.isSharps() ? sharpOrder : flatOrder;
        for (int i = 0; i < keySig.getCount(); i++) {
            if (order[i] == noteName) {
                return keySig.isSharps() ? 1 : -1;
            }
        }
        return 0;
    }

    // ─────────────────────────────────────────────────────────
    // Note event building
    // ─────────────────────────────────────────────────────────

    /**
     * Build a list of note events for a single measure on a single staff,
     * using clef- and key-signature-aware MIDI numbers.
     */
    private List<NoteEvent> buildNoteEvents(Measure measure, Staff staff) {
        List<NoteEvent> events = new ArrayList<>();
        List<NoteOrRest> elements = measure.getElements();
        double beatPos = 0;

        for (NoteOrRest element : elements) {
            double beats = element.getBeats();
            if (element instanceof Note note) {
                int midiNumber;
                if (staff.getClef() == Staff.ClefType.PERCUSSION) {
                    midiNumber = DrumMap.getMidiNote(note.getPitch().staffPosition(), note.getDrumVoiceIndex());
                } else {
                    midiNumber = computeMidiNumber(note, staff);
                }
                events.add(new NoteEvent(
                        midiNumber,
                        beatPos,
                        beatPos + beats,
                        note.isTiedFromPrevious(),
                        note.isTiedToNext()
                ));
            } else if (element instanceof Chord chord) {
                for (Pitch pitch : chord.getPitches()) {
                    int midiNumber;
                    if (staff.getClef() == Staff.ClefType.PERCUSSION) {
                        midiNumber = DrumMap.getMidiNote(pitch.staffPosition(), chord.getDrumVoiceIndex(pitch.staffPosition()));
                    } else {
                        midiNumber = computeMidiNumberForPitch(pitch, staff);
                    }
                    int sp = pitch.staffPosition();
                    events.add(new NoteEvent(
                            midiNumber,
                            beatPos,
                            beatPos + beats,
                            chord.isPitchTiedFromPrevious(sp),
                            chord.isPitchTiedToNext(sp)
                    ));
                }
            } else if (element instanceof TabNote tabNote) {
                int[] tuning = staff.getTuning();
                int capoOffset = staff.getCapo();
                for (int midiNum : tabNote.midiNumbers(tuning)) {
                    events.add(new NoteEvent(
                            midiNum + capoOffset,
                            beatPos,
                            beatPos + beats,
                            tabNote.isTiedFromPrevious(),
                            tabNote.isTiedToNext()
                    ));
                }
            }
            beatPos += beats;
        }

        return events;
    }

    /**
     * Computes MIDI number for a standalone Pitch (used by chords).
     */
    private int computeMidiNumberForPitch(Pitch pitch, Staff staff) {
        Staff.ClefType clef = staff.getClef();
        KeySignature keySig = staff.getKeySignature();

        int clefOff = clefOffset(clef);
        int displayStaffPos = pitch.staffPosition();
        int realStaffPos = displayStaffPos + clefOff;

        int octave = 4 + realStaffPos / 7;
        int noteIndex = realStaffPos % 7;
        if (noteIndex < 0) {
            noteIndex += 7;
            octave--;
        }
        NoteName realNoteName = NoteName.values()[noteIndex];

        int[] semitones = {0, 2, 4, 5, 7, 9, 11};
        int midi = (octave + 1) * 12 + semitones[noteIndex];

        Accidental acc = pitch.getAccidental();
        if (acc == Accidental.SHARP) {
            midi += 1;
        } else if (acc == Accidental.FLAT) {
            midi -= 1;
        } else if (acc == Accidental.NATURAL) {
            // Explicit natural
        } else {
            midi += keySignatureAdjustment(keySig, realNoteName);
        }

        return midi;
    }

    /**
     * Represents a single note event within a measure, with mutable state for tracking playback.
     */
    private static class NoteEvent {
        final int midiNumber;
        final double beatStart;
        final double beatEnd;
        final boolean tiedFromPrevious;
        final boolean tiedToNext;
        boolean firedOn;
        boolean firedOff;

        NoteEvent(int midiNumber, double beatStart, double beatEnd,
                  boolean tiedFromPrevious, boolean tiedToNext) {
            this.midiNumber = midiNumber;
            this.beatStart = beatStart;
            this.beatEnd = beatEnd;
            this.tiedFromPrevious = tiedFromPrevious;
            this.tiedToNext = tiedToNext;
        }
    }
}
