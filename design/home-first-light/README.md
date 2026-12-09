# First Light: the Horizon home, redesigned

The design direction and plan for the Horizon home's hero, its two states (someone new, someone
returning) and the companion's stage. Published artifact: `010ea33e-073d-4d17-9b7f-3fad5acb1865`
(source: `index.html` here).

One light, one sentence, one action.

- **Hero** (`feature/today/horizon/HorizonHero.kt`): the sky for this hour and this theme
  (`ui/theme/FirstLightColors.kt`: six paper skies in light, six deep skies in dark), one sun or
  moon with the companion inside it, one headline, the one sentence that matters now, and the
  action that sentence needs. Light is its own design, not dark inverted: night in light theme is
  moonlit paper.
- **Someone new** sees what the app is for, Record, three reasons and two other ways to begin.
  **Someone returning** sees a greeting for the actual hour and the most pressing true thing.
- **Below the hero** (`HorizonEditorial.kt`, `HorizonCards.kt`): sections open with a small-caps
  label and a hairline, on one 20dp margin. Today's events are a thread of times. "From your notes"
  quotes one real sentence from one real note, the same all day.
- **The stage** (`feature/companionplay/`): the companion, full screen. Plays: Surprise me, What
  did I miss?, Quick quiz, Challenge my thinking, Lately, Connect two notes, Something interesting,
  and any question. It speaks aloud with the phone's own voice (`ai/voice/CompanionVoice.kt`), and
  the microphone starts the existing live voice conversation.

## Rules the stage keeps

- It reads only notes that are not private, and never the journal, prayers, prayer requests or
  devotionals (`PlayNotes.eligible`).
- Every reply shows the notes it came from and where its words came from: cloud AI, AI on this
  phone, or straight from the notes with no AI (`PlayOrigin`).
- A model's reply that quotes words not in the notes is thrown away and the no-AI reply is given
  (`PlayGuard`). With no notes it says so and offers Record.
- Nothing goes to a cloud model when the processing profile is Offline or a chosen note must stay
  on the phone (`CompanionPlayEngine`). Cloud replies go through the usual transport, so the plan's
  allowance is metered as for any other AI call.
- It speaks only on the stage, never from Home, and stays quiet when the phone is on silent unless
  the voice is switched on there. No new notifications.
