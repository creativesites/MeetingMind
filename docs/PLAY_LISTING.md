# Play Store listing (English)

Researched 2026-12-06. Limits: title 30 characters, short description 80, full description 4,000.

## Title (30 max)
Recommended: `MeetingMind: AI Meeting Notes` (29). The title carries the most search weight, and "MeetingMind" alone matches no search term.

## Short description (80 max)
Recommended: `AI meeting notes, lecture recorder & sermon notes. Private and works offline.` (77)

Alternatives:
- `Record meetings, lectures & sermons. AI transcripts and notes that work offline.` (80)
- `AI notes and transcription for meetings, lectures & sermons. Works offline.` (75)
- `Voice recorder with AI notes for meetings, lectures & sermons. Works offline.` (77)

## Full description (3,048 characters)

```
MeetingMind is a voice recorder that writes AI meeting notes, lecture notes and sermon notes for you. Record a meeting, a lecture or a church service and get a full transcript, who spoke, a summary, decisions and action items. It runs on your phone: once the on-device AI is downloaded, transcription and summaries work offline, and your audio stays on your phone.

No account needed. Tap record, and the notes follow.

Meetings and work
• Meeting transcription with speaker labels, so you know who said what
• Summaries, key decisions, action items and open questions after every meeting
• Ask about your recordings: "What did we agree on the budget?"
• Import audio or video files you already have
• Export to PDF, Word, Markdown, plain text or subtitles (SRT, VTT), or send to another app

Lectures and study
• A lecture recorder that writes the notes for you, with key points and terms
• Practice questions and spaced review built from your own lectures
• Spoken maths and formulas turned into clean notation
• Study with a companion that asks questions rather than giving away answers
• With Pro: an exam plan and a one-page cram sheet across all your lectures

Sermons and faith
• Sermon notes from Sunday service: the main points, the scriptures read, and what to take home
• A Bible place to read, study a passage and keep a study journal
• A morning and evening devotional every day, even with no signal
• Your notes keep the preacher's words; the AI does not interpret Scripture for you

Personal
• A voice journal and voice memos that become tidy notes
• Capture ideas on a walk and find them again later

Private by design: works offline
In Offline mode, recording, transcription, speaker detection and summaries all run on your phone. Nothing is uploaded. Download the on-device AI once over Wi-Fi, and it keeps working in a lecture hall, a church or on a plane.

Many languages, African languages included
Speech recognition for English, the main European languages and 99 languages in all, with models for Shona, Ndebele, Zulu, Xhosa, Swahili, Bemba, Nyanja and other African languages. The app suggests the right model for the language you speak.

Prefer the cloud? Turn on Internet mode
On an older phone, or when you want results faster, Internet mode uses Google's AI. It comes with a monthly cloud allowance, and when it runs out, your phone can carry on by itself.

Share with your team, class or church
Circles let a team, study group or church group share notes, study packs and devotionals, with a chat, for up to 50 people.

Plans
MeetingMind is free to start, with a monthly cloud allowance. Processing on your phone doesn't use it up. Pro adds more cloud minutes and extras such as exam plans and automatic study packs. Church plans are available for congregations.

Good for
Team meetings, one-to-ones, client calls, interviews, lectures, tutorials, seminars, sermons, Bible study, conferences, podcasts, voice notes and journals.

Questions or ideas? Use the contact email on this page.
```

## Rules for edits
- Every claim must stay true to the build. Offline only after the on-device models are downloaded; Internet mode is opt-in and uses Google's AI; core app has no account (docs/DATA_SAFETY.md).
- No "best", "#1", "top", "free" or "no ads" in the title or short description; no ALL CAPS, emoji runs or keyword lists.
- Don't copy the short description into the full description.
- Don't name YouTube import (trademark and download-policy risk).

## Large-screen screenshots
Play asks for at least one unfolded 1:1, one unfolded 4:3 and one folded portrait 10:16 screenshot.
Real renders of the Work Today and Notes panes, 24-bit PNG, are in `docs/images/play/`:
1:1 1680 x 1680, 4:3 2048 x 1536, 10:16 1200 x 1920.
To redo them: `./gradlew :app:recordRoborazziDebug --tests '*PlayLargeScreenShots*'`, then convert
`app/build/outputs/play/*.png` to RGB (Play refuses an alpha channel).
