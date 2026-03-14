# Implementation Plan: Chords, Instrument Panel, Guitar Tablature

## Feature 1: Chords (Multiple Notes at Same Beat Position)

### Model Changes

**1a. Create `Chord.java`** — new class implementing `NoteOrRest`
- Holds a `List<Pitch>` (all pitches share the same duration)
- Has `Duration`, `triplet`, `tiedToNext`, `tiedFromPrevious` fields
- `getBeats()` returns beats once (not per-pitch)
- `stemDirection()` based on average staff position of all pitches
- `addPitch(Pitch)` and `removePitch(Pitch)` methods
- `getPitches()` returns sorted list (low to high for rendering)
- `containsPitch(Pitch)` for hit testing
- Static factory `fromNote(Note)` to convert a Note to a single-pitch Chord

**1b. Update `NoteOrRest.java`** — add `Chord` to sealed permits list:
```java
public sealed interface NoteOrRest permits Note, Rest, Chord {}
```

### Click Handling Changes

**1c. Update `ScorePanel.handleClick()`**:
- After resolving pitch + measure, check if there's an existing Note/Chord at the same X position (within NOTEHEAD_WIDTH)
- If yes: convert Note to Chord (or add pitch to existing Chord)
- If no: place new Note as before
- Use the note layouts to find notes at similar X positions in the same staff+measure

### Rendering Changes

**1d. Update `NoteRenderer.java`** — add `drawChord()` method:
- Draw multiple noteheads at same X, different Y positions
- Single stem spanning from highest to lowest notehead
- Seconds (adjacent pitches) offset noteheads to opposite side of stem
- Accidentals for each pitch that has one
- Ledger lines for any pitch that needs them

**1e. Update `MeasureRenderer.java`**:
- Handle `Chord` in the element rendering loop (alongside Note and Rest)

**1f. Update `ScoreLayout.java`**:
- Chord's Y position: use the average or stem-side pitch for layout
- Need multiple Y positions for hit testing — may need a compound NoteLayout or store chord pitches

### Playback Changes

**1g. Update `PlaybackEngine.java`**:
- `buildNoteEvents()`: when element is Chord, create a NoteEvent for each pitch
- `computeMidiNumber()`: works per-pitch already, just call it for each

### File Format Changes

**1h. Update `ScoreFileFormat.java`**:
- Bump VERSION to 3
- New type tag: 2 = Chord
- Write: pitch count (byte), then each pitch (NoteName, Octave, Accidental), then tie flags
- Read: reconstruct Chord from pitch list

### Selection & Deletion

**1i. Update selection handling**:
- Clicking a chord selects the whole chord
- Delete removes the entire chord
- When converting triplet note to chord, maintain triplet flag

---

## Feature 2: Instrument Settings Panel (Side Panel)

### Model Changes

**2a. Per-staff key signatures already exist** — `Staff.keySignature` is per-staff. Currently the toolbar applies to all staves. The side panel will control individual staff key signatures.

### Side Panel Changes

**2b. Redesign `SidePanel.java`**:
- Add method `showInstrumentSettings(Staff staff, int staffIndex)`
- When called, populate content panel with:
  - Instrument name (editable text field)
  - Clef display (read-only for now)
  - Key Signature dropdown (per-staff, same KeySignature enum)
  - For Guitar: "Tablature Mode" toggle (see Feature 3)
- Add callback `onStaffSettingsChanged` to notify MainFrame of changes
- Clear panel when no instrument is selected

### Click Handling Changes

**2c. Update `ScorePanel.handleClick()`**:
- When clicking on a note in a staff → set active staff and fire `onStaffSelected(staffIndex)`
- When clicking an instrument name label → same behavior (already detects label clicks)
- New callback: `onStaffSelected(int staffIndex)`

**2d. Wire in `MainFrame.java`**:
- `scorePanel.setOnStaffSelected(idx -> sidePanel.showInstrumentSettings(score.getStaff(idx), idx))`
- Instrument name changes in side panel update the staff model and repaint
- Key signature changes in side panel update only that staff's key signature

---

## Feature 3: Guitar Tablature

### Model Changes

**3a. Add `tablature` boolean to `Staff.java`**:
- `private boolean tablature = false;` with getter/setter
- When true, rendering and click handling switch to tab mode

**3b. Create `TabNote.java`** — new class implementing `NoteOrRest`:
- `int string` (1-6, 1=high E, 6=low E)
- `int fret` (0-18, mutable for typing)
- `Duration duration`
- `boolean triplet`
- `midiNumber()`: maps string+fret to MIDI using standard tuning
- Add to sealed interface: `permits Note, Rest, Chord, TabNote`

### File Format Changes

**3c. Update `ScoreFileFormat.java`**:
- New type tag: 3 = TabNote
- Write: string (byte), fret (byte), duration, triplet
- Read: reconstruct TabNote
- Persist `Staff.tablature` flag (1 byte after instrumentName)

### Rendering Changes

**3d. Create `TabStaffRenderer.java`** — draws tablature staff:
- 6 horizontal lines (instead of 5)
- "TAB" label at start (instead of clef)
- No key signature or time signature symbols
- Staff height: `STAFF_SPACING * 5` (6 lines × spacing between them)

**3e. Create `TabNoteRenderer.java`** — draws fret numbers:
- Number drawn centered on the appropriate string line
- White background rectangle behind number to clear staff line
- Selected state: blue highlight
- "Ghost" preview: show fret number at hover position

**3f. Update `ScoreRenderer.java`**:
- Check `staff.isTablature()` before rendering
- If tablature: use TabStaffRenderer + TabNoteRenderer
- If standard: use existing StaffRenderer + MeasureRenderer

**3g. Update `ScoreLayout.java`**:
- For tablature staves, compute Y positions based on string number (6 lines)
- Tab staff height = `STAFF_SPACING * 5` (different from standard `STAFF_SPACING * 4`)

### Click Handling Changes

**3h. Tab-specific click handling in `ScorePanel`**:
- On click in a tab staff: determine nearest string (1-6) from Y position
- Place a TabNote with fret=0 at that string position
- Auto-select the placed TabNote (highlight it)
- While selected, keyboard number input (0-9) builds fret number:
  - First digit replaces the 0
  - Second digit appends (for 10-18)
  - Max fret: 18
  - Any non-digit key or click elsewhere commits the fret number

**3i. Update `KeyboardHandler.java`**:
- When a TabNote is selected, number keys modify fret value instead of normal behavior
- Pass through to normal handling otherwise

### Playback Changes

**3j. Update `PlaybackEngine.java`**:
- Handle TabNote in `buildNoteEvents()`: use `tabNote.midiNumber()` directly
- Guitar MIDI program already mapped (program 24 = Acoustic Guitar Nylon)

### Side Panel Integration

**3k. Guitar tablature toggle in side panel**:
- When Guitar instrument is selected, show "Tablature" checkbox/toggle
- Toggling converts the staff's `tablature` flag
- Existing notes on the staff are cleared when switching modes (with confirmation)

---

## Implementation Order

1. **Chord support** (Feature 1) — most impactful, core music feature
   - 1b → 1a → 1c → 1d → 1e → 1f → 1g → 1h → 1i
2. **Instrument settings panel** (Feature 2) — needed before tab feature
   - 2b → 2c → 2d → 2a
3. **Guitar tablature** (Feature 3) — builds on panel + new rendering
   - 3a → 3b → 3c → 3d → 3e → 3f → 3g → 3h → 3i → 3j → 3k
4. **Build and test**

## Files Modified/Created

**New files:**
- `model/Chord.java`
- `model/TabNote.java`
- `rendering/TabStaffRenderer.java`
- `rendering/TabNoteRenderer.java`

**Modified files:**
- `model/NoteOrRest.java` — add Chord and TabNote to permits
- `model/Staff.java` — add tablature flag
- `model/io/ScoreFileFormat.java` — version 3, Chord + TabNote serialization, tablature flag
- `ui/ScorePanel.java` — chord placement, tab click handling, staff selection callback, tab note editing
- `ui/SidePanel.java` — instrument settings panel
- `ui/MainFrame.java` — wire staff selection, side panel settings callbacks
- `rendering/ScoreRenderer.java` — tablature rendering branch
- `rendering/ScoreLayout.java` — chord layout, tab layout
- `rendering/NoteRenderer.java` — chord drawing
- `rendering/MeasureRenderer.java` — handle Chord + TabNote
- `playback/PlaybackEngine.java` — chord + tab playback
- `input/KeyboardHandler.java` — tab fret number input
