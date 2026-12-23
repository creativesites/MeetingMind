# Work town, version 2: long notes, pages built from them

The same playable town as `../work-world/`, redone around one rule: **a note is long and is kept
whole**. A project's page is a layer built on top of its notes, and every part of it links back to
the passage it came from. Version 1 assumed short notes and split pastes into cards; that was wrong.

Open `index.html`, or publish the folder as an artifact. Prototype only: no Android code changed.

## The daily loop

1. **Today** shows the one thing that needs you, where you stopped reading, and the next meeting.
2. **Add**: paste a whole AI chat or email thread, speak, write, or open a text file.
3. **What this changes**: the note is already saved; you approve what goes on the page. When it
   disagrees with an older note (a date, a price), you choose which is right.
4. **Project page**: only the parts the notes call for. Arrange it, or say "money first".
5. **Ask**, **search inside every note**, **read** a long note with contents and text size.
6. **Brief my AI**: copy where the project stands into ChatGPT, Claude or Gemini.

Three sample people use the same design: a developer, an accountant, a bakery owner.

## The street shows what changed

On Projects, each house carries its own news: lanterns for new things, green pennants for things
settled, a two-way signpost while notes disagree, a red pin for late. Opening the project puts the
lanterns out. Filing a note takes you to the street so you see it land.

## Page parts

Zuri never writes the screen. It picks parts from a library and fills their data, and the app draws
them (`PARTS` in `project.js`: a name, when to use it, the data it takes, how it draws). "Page
parts" in the app shows every one with the person's own notes, and the data behind it.

Since your last note, where it stands, notes disagree, key facts, how it works (steps), the plan
(phases), to do, waiting on others, figures, coming up, questions to ask (grouped by person),
answered, decided, watch out, built with, ideas not agreed, snippets, not in your notes.

## A new note against what is already there

Before the page changes, the person sees: values that disagree, tasks now done and questions now
answered, what is new, what was already known (not added twice), and which parts of the page will be
added, updated or dropped. "Use a sample later update" in Add shows all of it.

## Simulated here

- `organise.js` reads notes with plain rules (headings, checklists, tables, "Label: value"). In the
  app this is Zuri's job in the cloud. Free-flowing prose gives thin results in the preview.
- Meetings, recording, sending and the free paste allowance are pretend. Data stays in the browser.

## In the app (built 2026-12-23)

- **Town:** `app/src/main/assets/town/` holds copies of `core.js`, `kit.js`, `scenery.js`, `post.js`,
  `places.js` and the styles, with its own `data.js` and `app.js` that read the person's projects.
  The page is offline and can only ask the app to open a screen (`feature/work/town/TownScreen.kt`).
  A change to a copied file here has to be copied there too.
- **Project page:** native, `ProjectPictureScreen.kt`. The cloud model reads each note once
  (`ai/work/KnowledgeReader.kt`), every entry keeping a quote that must be in the note; the app
  composes the parts (`core/work/picture/`).
- **Long pastes:** read in parts of 30,000 characters, up to 8 parts.
- **List view:** the previous Work page, unchanged.
- **Not built:** approving page changes before they happen (filing is still approved in Drop it in),
  search and ask across notes from the town, briefing another AI, passage highlight when a source is
  opened (it opens the note), upcoming meetings and wrap-up in the Meetings place, tables and code parts.
