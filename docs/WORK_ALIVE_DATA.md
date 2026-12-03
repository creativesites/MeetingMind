# Work, alive: the data behind the redesign

The Work redesign (`design/work-alive/`, approved 2026-12-03) first shipped without the parts the app had no data for.
This page says how each of those parts now works, where the code is, and what it does not do. No schema change: Room is
still at 35.

## Prepare from the Work page
- The Prepare sheet opened from the Work page, a Prep notification, or the Professional home now has the red Record
  button (a new note for the meeting, same as the full Prepare screen) and opens the notes listed under its materials.
- Code: `PrepareSheet(onRecordInto, onOpenNote)`, wired in `WorkPageScreen.kt` and `ProfessionalHome.kt`.
- Not wired: the Prepare pill inside a note (`NotePrepareRow`), which has neither.

## Per-meeting Prepare reminder
- On Prepare for a calendar event that has not begun: "Remind me at HH:mm to record". The time is the event's start
  minus the Prepare lead (Work settings: 10 min, 30 min or Off).
- On: the Prep notice fires for that event even when nobody in it is known yet. Off: never for that event. Not set:
  the global setting, which needs someone MeetingMind already knows.
- Store: `PrepReminderStore` (SharedPreferences `work_prep_reminders`, by event key, pruned a day after the event).
  Logic: `core/work/PrepReminders.kt` (`shouldPrep`, `remindAt`). The 15-minute Work check runs while any override is
  set. UI: `feature/work/AlivePrepReminder.kt`, shown by `AlivePrepareContent` (screen and sheet).

## Quiet hours and nudge suggestions (Work settings)
- Quiet hours: 18:00–08:00, 20:00–07:00 or Off. **Off by default**, so nothing changes for existing people (the board
  showed 18–08 on). No Work nudge or reminder arrives inside them; the window may cross midnight.
  Code: `WorkSettings.quietHoursOn / quietStartMinute / quietEndMinute`, `WorkWindow.inQuietHours`.
- Suggest nudges (on by default): when off, Pulse and the Work page no longer suggest nudging someone late on a promise
  to you. The manual Nudge on Waiting on and person pages stays. Code: `WorkSettings.suggestNudges`,
  `Pulse.attention(suggestNudges)`.
- The Prepare lead default stays 15 minutes until the person picks 10 or 30.

## Recognise voices I have named (on this phone, off by default)
- With the setting on, naming a speaker in the Wrap-up keeps a voice print for that name: a speaker embedding from the
  diarization model's CAM++ `embedding.onnx` (sherpa-onnx `SpeakerEmbeddingExtractor`), from at most 30 s of their
  speech, averaged across meetings.
- When the naming sheet opens for a later meeting, each unnamed speaker whose voice matches a print (cosine ≥ 0.6,
  `VOICE_MATCH_THRESHOLD`) gets an "Is this <name>?" chip. It only fills in the name; nothing is saved until Save.
- Prints are in `filesDir/voiceprints/voice_prints.json`, never uploaded, excluded from backup. Turning the setting off
  deletes them. See `docs/DATA_SAFETY.md`.
- Code: `ai/voiceprint/` (`VoicePrints.kt` maths and codec, `VoicePrintStore.kt`, `VoiceRecognition.kt`), hooks in
  `WrapUpViewModel.kt` and `WrapUpScreen.kt`.
- Limits: prints are keyed by the typed name, not a person record; naming from the meeting detail screen does not enrol;
  suggestions run when the sheet opens, not straight after diarization; the model loads on each call, and the whole
  meeting's audio is decoded to suggest (as diarization already does). The match threshold has not been tuned on real
  meetings.

## Decisions: replaced and replaced by
- A decision that replaced an earlier one shows "Replaced <old> · <day>" (tap opens the old one's moment); a replaced
  decision shows "Replaced by <new>". Hidden when the other decision is not in the log.
- Data: `items.supersedesId`, now carried on `FindingRow`. Code: `feature/work/DecisionLinks.kt`, `WorkDecisionsPane.kt`.

## Wrap-up: Undo after dropping a card
- Dropping a change or a signal shows "Removed · Undo"; Undo takes it out of the saved dismissed set
  (`WrapUpSignals.undismiss`) so it returns. Undo of a dropped finding now restores the same row (id, owner, due,
  evidence) with `WorkRepository.restoreFinding`, instead of adding a new one.

## Notes cards: length and key moments
- Audio cards show the recording's length ("46 min", "1 h 12 min", "<1 min") and, when there are any, "· 2 decisions ·
  4 promises". Ticks on the waveform mark the recording's markers (at most 8). A note made of several recordings sums
  their lengths. The waveform bars themselves are still drawn from the note id, not the audio.
- Code: `core/work/NoteLength.kt`, two batched queries per page in `WorkDao` (`recordingRowsForNotes`,
  `itemCountsForNotes`), `WorkNoteItem.durationMs / keyMoments / decisions / promises`.

## The week in figures
- `core/work/WeekTotals.kt`: the person's work week (Monday first, only their work days) and, from the record, meetings
  per work day, meetings, promises kept (commitments completed in the week) and decisions made (created in the week,
  not superseded or reversed). Only reviewed items count.
- Weekly review: the five towers use the per-day counts. Its figures (meetings, decisions, promises made and kept)
  still cover the last seven days, as before.
- Today's Friday card shows the work week's meetings, promises kept and decisions.

## Inbox: record a voice note in place
- Voice records in the Inbox itself: a live "Voice note · 0:SS" strip with Stop and Cancel, at most 10 minutes. Leaving
  the screen mid-recording saves what was recorded. Stop adds it to the Inbox the same way as an imported audio file;
  the toast offers Undo, which removes the item and its file. If the microphone is refused, Voice opens the file
  picker as before.
- Code: `core/audio/VoiceNoteRecorder.kt` (MediaRecorder, AAC, mono, 16 kHz, `filesDir/inbox/`),
  `feature/work/inbox/VoiceNote.kt` and `VoiceNoteParts.kt`, `WorkViewModel.addVoiceNoteToInbox / undoVoiceNote`.
  The full meeting recorder is not used.

## Not checked on a phone
None of the above has run on a device yet: microphone capture, notifications, the voice match on real voices, and the
look of the new rows all need a check on the S20+.
