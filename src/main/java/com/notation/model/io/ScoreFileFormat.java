package com.notation.model.io;

import com.notation.model.*;

import java.io.*;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Binary file format for saving and loading Score compositions.
 * File extension: .nota
 *
 * Version 3 additions: Chord (type 2), TabNote (type 3), Staff tablature flag
 * Version 4 additions: Multi-entry TabNote (tab chords), per-staff tuning
 * Version 5 additions: Capo
 * Version 6 additions: String count per staff, drum voice index per note
 * Version 7 additions: TabNote ties
 * Version 8 additions: Per-pitch chord ties (Set<Integer> staff positions)
 * Version 9 additions: Per-pitch drum voice indices for chords
 * Version 10 additions: Dotted flag for all element types
 */
public class ScoreFileFormat {

    private static final byte[] MAGIC = {'N', 'O', 'T', 'A'};
    private static final short VERSION = 10;
    public static final String FILE_EXTENSION = ".nota";

    public static void write(Score score, OutputStream out) throws IOException {
        DataOutputStream dos = new DataOutputStream(new BufferedOutputStream(out));

        dos.write(MAGIC);
        dos.writeShort(VERSION);
        dos.writeShort(score.getTempo());

        List<Staff> staves = score.getStaves();
        dos.writeShort(staves.size());

        for (Staff staff : staves) {
            dos.writeByte(staff.getClef().ordinal());
            dos.writeShort(staff.getTimeSignature().numerator());
            dos.writeShort(staff.getTimeSignature().denominator());
            dos.writeByte(staff.getKeySignature().ordinal());
            dos.writeUTF(staff.getInstrumentName() != null ? staff.getInstrumentName() : "");
            dos.writeByte(staff.isTablature() ? 1 : 0); // v3: tablature flag

            // v4: tuning (6 bytes, one per string — pad if fewer)
            int[] tuning = staff.getTuning();
            for (int i = 0; i < 6; i++) {
                dos.writeByte(i < tuning.length ? tuning[i] : 0);
            }

            // v5: capo
            dos.writeByte(staff.getCapo());

            // v6: string count
            dos.writeByte(staff.getStringCount());

            List<Measure> measures = staff.getMeasures();
            dos.writeShort(measures.size());

            for (Measure measure : measures) {
                dos.writeByte(measure.getEndBarline().ordinal());

                List<NoteOrRest> elements = measure.getElements();
                dos.writeShort(elements.size());

                for (NoteOrRest element : elements) {
                    if (element instanceof Note note) {
                        dos.writeByte(0);
                        dos.writeByte(note.getDuration().ordinal());
                        dos.writeByte(note.isTriplet() ? 1 : 0);
                        dos.writeByte(note.getPitch().getName().ordinal());
                        dos.writeByte(note.getPitch().getOctave());
                        dos.writeByte(note.getPitch().getAccidental().ordinal());
                        dos.writeByte(note.isTiedToNext() ? 1 : 0);
                        dos.writeByte(note.isTiedFromPrevious() ? 1 : 0);
                        // v6: drum voice index
                        dos.writeByte(note.getDrumVoiceIndex());
                        // v10: dotted
                        dos.writeByte(note.isDotted() ? 1 : 0);
                    } else if (element instanceof Rest rest) {
                        dos.writeByte(1);
                        dos.writeByte(rest.getDuration().ordinal());
                        dos.writeByte(rest.isTriplet() ? 1 : 0);
                        // v10: dotted
                        dos.writeByte(rest.isDotted() ? 1 : 0);
                    } else if (element instanceof Chord chord) {
                        dos.writeByte(2);
                        dos.writeByte(chord.getDuration().ordinal());
                        dos.writeByte(chord.isTriplet() ? 1 : 0);
                        dos.writeByte(chord.pitchCount());
                        for (Pitch pitch : chord.getPitches()) {
                            dos.writeByte(pitch.getName().ordinal());
                            dos.writeByte(pitch.getOctave());
                            dos.writeByte(pitch.getAccidental().ordinal());
                        }
                        // v8: per-pitch ties (count + staff positions)
                        java.util.Set<Integer> tiedToNext = chord.getTiedToNextPitches();
                        dos.writeByte(tiedToNext.size());
                        for (int sp : tiedToNext) {
                            dos.writeByte(sp);
                        }
                        java.util.Set<Integer> tiedFromPrev = chord.getTiedFromPreviousPitches();
                        dos.writeByte(tiedFromPrev.size());
                        for (int sp : tiedFromPrev) {
                            dos.writeByte(sp);
                        }
                        // v9: per-pitch drum voice indices (count + pairs of staffPos, voiceIdx)
                        java.util.Map<Integer, Integer> drumVoices = chord.getDrumVoiceIndices();
                        dos.writeByte(drumVoices.size());
                        for (var entry : drumVoices.entrySet()) {
                            dos.writeByte(entry.getKey());
                            dos.writeByte(entry.getValue());
                        }
                        // v10: dotted
                        dos.writeByte(chord.isDotted() ? 1 : 0);
                    } else if (element instanceof TabNote tabNote) {
                        dos.writeByte(3);
                        dos.writeByte(tabNote.getDuration().ordinal());
                        dos.writeByte(tabNote.isTriplet() ? 1 : 0);
                        // v4: write entry count then each entry
                        dos.writeByte(tabNote.entryCount());
                        for (TabNote.StringFret entry : tabNote.getEntries()) {
                            dos.writeByte(entry.string());
                            dos.writeByte(entry.fret());
                        }
                        // v7: write ties
                        dos.writeByte(tabNote.isTiedToNext() ? 1 : 0);
                        dos.writeByte(tabNote.isTiedFromPrevious() ? 1 : 0);
                        // v10: dotted
                        dos.writeByte(tabNote.isDotted() ? 1 : 0);
                    }
                }
            }
        }

        dos.flush();
    }

    public static Score read(InputStream in) throws IOException {
        DataInputStream dis = new DataInputStream(new BufferedInputStream(in));

        byte[] magic = new byte[4];
        dis.readFully(magic);
        if (magic[0] != MAGIC[0] || magic[1] != MAGIC[1] || magic[2] != MAGIC[2] || magic[3] != MAGIC[3]) {
            throw new IOException("Invalid file format: not a .nota file");
        }

        short version = dis.readShort();
        if (version > VERSION) {
            throw new IOException("Unsupported file version: " + version);
        }

        Score score = new Score();
        if (version >= 2) {
            score.setTempo(dis.readShort());
        }
        int staffCount = dis.readShort();

        for (int si = 0; si < staffCount; si++) {
            Staff.ClefType clef = Staff.ClefType.values()[dis.readByte()];
            int tsNum = dis.readShort();
            int tsDen = dis.readShort();
            TimeSignature timeSig = new TimeSignature(tsNum, tsDen);
            KeySignature keySig = KeySignature.values()[dis.readByte()];
            String instrumentName = dis.readUTF();

            Staff staff = new Staff(clef, timeSig, keySig);
            staff.setInstrumentName(instrumentName);

            if (version >= 3) {
                staff.setTablature(dis.readByte() != 0);
            }

            if (version >= 4) {
                // Read tuning (6 bytes)
                int[] tuning = new int[6];
                for (int i = 0; i < 6; i++) {
                    tuning[i] = dis.readByte() & 0xFF;
                }
                staff.setTuning(tuning);
            }

            if (version >= 5) {
                staff.setCapo(dis.readByte() & 0xFF);
            }

            if (version >= 6) {
                int stringCount = dis.readByte() & 0xFF;
                staff.setStringCount(stringCount);
                // Trim tuning array to match string count if needed
                if (stringCount < 6) {
                    int[] fullTuning = staff.getTuning();
                    int[] trimmed = new int[stringCount];
                    System.arraycopy(fullTuning, 0, trimmed, 0, Math.min(stringCount, fullTuning.length));
                    staff.setTuning(trimmed);
                }
            }

            int measureCount = dis.readShort();
            for (int mi = 0; mi < measureCount; mi++) {
                staff.addMeasure();
                Measure measure = staff.getMeasure(mi);

                Measure.BarlineType barline = Measure.BarlineType.values()[dis.readByte()];
                measure.setEndBarline(barline);

                int elementCount = dis.readShort();
                for (int ei = 0; ei < elementCount; ei++) {
                    int typeTag = dis.readByte();
                    Duration duration = Duration.values()[dis.readByte()];
                    boolean triplet = dis.readByte() != 0;

                    if (typeTag == 0) { // Note
                        Pitch.NoteName noteName = Pitch.NoteName.values()[dis.readByte()];
                        int octave = dis.readByte();
                        Accidental accidental = Accidental.values()[dis.readByte()];
                        boolean tiedToNext = dis.readByte() != 0;
                        boolean tiedFromPrevious = dis.readByte() != 0;

                        Pitch pitch = new Pitch(noteName, octave, accidental);
                        Note note = new Note(pitch, duration);
                        note.setTriplet(triplet);
                        note.setTiedToNext(tiedToNext);
                        note.setTiedFromPrevious(tiedFromPrevious);
                        if (version >= 6) {
                            note.setDrumVoiceIndex(dis.readByte() & 0xFF);
                        }
                        if (version >= 10) {
                            note.setDotted(dis.readByte() != 0);
                        }
                        measure.insertElementAt(measure.elementCount(), note);
                    } else if (typeTag == 1) { // Rest
                        Rest rest = new Rest(duration);
                        rest.setTriplet(triplet);
                        if (version >= 10) {
                            rest.setDotted(dis.readByte() != 0);
                        }
                        measure.insertElementAt(measure.elementCount(), rest);
                    } else if (typeTag == 2 && version >= 3) { // Chord
                        int pitchCount = dis.readByte();
                        List<Pitch> pitches = new ArrayList<>();
                        for (int pi = 0; pi < pitchCount; pi++) {
                            Pitch.NoteName noteName = Pitch.NoteName.values()[dis.readByte()];
                            int octave = dis.readByte();
                            Accidental accidental = Accidental.values()[dis.readByte()];
                            pitches.add(new Pitch(noteName, octave, accidental));
                        }

                        Chord chord = new Chord(pitches, duration);
                        chord.setTriplet(triplet);

                        if (version >= 8) {
                            // v8: per-pitch ties
                            int tiedToNextCount = dis.readByte() & 0xFF;
                            for (int ti = 0; ti < tiedToNextCount; ti++) {
                                chord.setTiedToNextForPitch(dis.readByte(), true);
                            }
                            int tiedFromPrevCount = dis.readByte() & 0xFF;
                            for (int ti = 0; ti < tiedFromPrevCount; ti++) {
                                chord.setTiedFromPreviousForPitch(dis.readByte(), true);
                            }
                        } else {
                            // v3-7: boolean ties (all-or-nothing)
                            boolean tiedToNext = dis.readByte() != 0;
                            boolean tiedFromPrevious = dis.readByte() != 0;
                            chord.setTiedToNext(tiedToNext);
                            chord.setTiedFromPrevious(tiedFromPrevious);
                        }
                        if (version >= 9) {
                            // v9: per-pitch drum voice indices
                            int drumVoiceCount = dis.readByte() & 0xFF;
                            for (int di = 0; di < drumVoiceCount; di++) {
                                int staffPos = dis.readByte();
                                int voiceIdx = dis.readByte();
                                chord.setDrumVoiceIndex(staffPos, voiceIdx);
                            }
                        }
                        if (version >= 10) {
                            chord.setDotted(dis.readByte() != 0);
                        }
                        measure.insertElementAt(measure.elementCount(), chord);
                    } else if (typeTag == 3 && version >= 3) { // TabNote
                        if (version >= 4) {
                            // v4: multi-entry TabNote
                            int entryCount = dis.readByte();
                            List<TabNote.StringFret> entries = new ArrayList<>();
                            for (int pi = 0; pi < entryCount; pi++) {
                                int string = dis.readByte();
                                int fret = dis.readByte();
                                entries.add(new TabNote.StringFret(string, fret));
                            }
                            TabNote tabNote = new TabNote(entries, duration);
                            tabNote.setTriplet(triplet);
                            // v7: read ties
                            if (version >= 7) {
                                tabNote.setTiedToNext(dis.readByte() != 0);
                                tabNote.setTiedFromPrevious(dis.readByte() != 0);
                            }
                            if (version >= 10) {
                                tabNote.setDotted(dis.readByte() != 0);
                            }
                            measure.insertElementAt(measure.elementCount(), tabNote);
                        } else {
                            // v3: single entry TabNote
                            int string = dis.readByte();
                            int fret = dis.readByte();
                            TabNote tabNote = new TabNote(string, fret, duration);
                            tabNote.setTriplet(triplet);
                            measure.insertElementAt(measure.elementCount(), tabNote);
                        }
                    }
                }
            }

            score.addStaffDirect(staff);
        }

        return score;
    }

    public static ScorePreview readPreview(File file) {
        try (DataInputStream dis = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
            byte[] magic = new byte[4];
            dis.readFully(magic);
            if (magic[0] != MAGIC[0] || magic[1] != MAGIC[1] || magic[2] != MAGIC[2] || magic[3] != MAGIC[3]) {
                return null;
            }

            short previewVersion = dis.readShort();
            if (previewVersion >= 2) {
                dis.readShort(); // tempo
            }

            int staffCount = dis.readShort();
            List<String> instrumentNames = new ArrayList<>();
            int totalMeasures = 0;
            int totalNotes = 0;

            for (int si = 0; si < staffCount; si++) {
                dis.readByte(); // clef
                dis.readShort(); // ts num
                dis.readShort(); // ts den
                dis.readByte(); // key sig
                String name = dis.readUTF();
                if (!name.isEmpty()) {
                    instrumentNames.add(name);
                }
                if (previewVersion >= 3) {
                    dis.readByte(); // tablature flag
                }
                if (previewVersion >= 4) {
                    for (int i = 0; i < 6; i++) {
                        dis.readByte(); // tuning
                    }
                }
                if (previewVersion >= 5) {
                    dis.readByte(); // capo
                }
                if (previewVersion >= 6) {
                    dis.readByte(); // string count
                }

                int measureCount = dis.readShort();
                if (si == 0) totalMeasures = measureCount;

                for (int mi = 0; mi < measureCount; mi++) {
                    dis.readByte(); // barline

                    int elementCount = dis.readShort();
                    for (int ei = 0; ei < elementCount; ei++) {
                        int typeTag = dis.readByte();
                        dis.readByte(); // duration
                        dis.readByte(); // triplet

                        if (typeTag == 0) { // Note
                            totalNotes++;
                            dis.readByte(); dis.readByte(); dis.readByte(); // pitch
                            dis.readByte(); dis.readByte(); // ties
                            if (previewVersion >= 6) {
                                dis.readByte(); // drumVoiceIndex
                            }
                            if (previewVersion >= 10) {
                                dis.readByte(); // dotted
                            }
                        } else if (typeTag == 1) { // Rest
                            if (previewVersion >= 10) {
                                dis.readByte(); // dotted
                            }
                        } else if (typeTag == 2 && previewVersion >= 3) { // Chord
                            int pitchCount = dis.readByte();
                            totalNotes += pitchCount;
                            for (int pi = 0; pi < pitchCount; pi++) {
                                dis.readByte(); dis.readByte(); dis.readByte();
                            }
                            if (previewVersion >= 8) {
                                // v8: per-pitch ties (count + staff positions)
                                int tiedToNextCount = dis.readByte() & 0xFF;
                                for (int ti = 0; ti < tiedToNextCount; ti++) dis.readByte();
                                int tiedFromPrevCount = dis.readByte() & 0xFF;
                                for (int ti = 0; ti < tiedFromPrevCount; ti++) dis.readByte();
                            } else {
                                dis.readByte(); dis.readByte(); // boolean ties
                            }
                            if (previewVersion >= 9) {
                                // v9: per-pitch drum voice indices
                                int drumVoiceCount = dis.readByte() & 0xFF;
                                for (int di = 0; di < drumVoiceCount; di++) {
                                    dis.readByte(); dis.readByte(); // staffPos, voiceIdx
                                }
                            }
                            if (previewVersion >= 10) {
                                dis.readByte(); // dotted
                            }
                        } else if (typeTag == 3 && previewVersion >= 3) { // TabNote
                            if (previewVersion >= 4) {
                                int entryCount = dis.readByte();
                                totalNotes += entryCount;
                                for (int pi = 0; pi < entryCount; pi++) {
                                    dis.readByte(); dis.readByte(); // string, fret
                                }
                                if (previewVersion >= 7) {
                                    dis.readByte(); dis.readByte(); // ties
                                }
                                if (previewVersion >= 10) {
                                    dis.readByte(); // dotted
                                }
                            } else {
                                totalNotes++;
                                dis.readByte(); dis.readByte(); // string, fret
                            }
                        }
                    }
                }
            }

            String filename = file.getName();
            if (filename.endsWith(FILE_EXTENSION)) {
                filename = filename.substring(0, filename.length() - FILE_EXTENSION.length());
            }

            return new ScorePreview(filename, instrumentNames, totalMeasures, totalNotes,
                    file.lastModified(), file.length());

        } catch (IOException e) {
            return null;
        }
    }

    public record ScorePreview(
            String filename,
            List<String> instrumentNames,
            int measureCount,
            int noteCount,
            long lastModified,
            long fileSize
    ) {
        public String formattedDate() {
            return new SimpleDateFormat("MMM d, yyyy").format(new Date(lastModified));
        }

        public String instrumentSummary() {
            if (instrumentNames.isEmpty()) return "Empty";
            return String.join(", ", instrumentNames);
        }
    }
}
