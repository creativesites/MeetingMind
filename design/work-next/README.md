# Work, redesigned (proposal, awaiting approval)

A clickable prototype of the whole Work space: the town home plus every inner page.
Open `index.html` in a browser. It uses sample data and changes nothing in the app.

## What is wrong with Work today

Audited 2026-12-24 on the Work town build (branch `claude/serene-goodall-pco2g2`): code read and
rendered headless with sample data. Not checked on a phone.

1. Two homes (town, and "List view" with its own bar) and three pages for one project.
2. `TownSnapshot` sends no `meeting` or `wrap`, so the town never shows the next meeting or a wrap-up.
3. From 19:00 to 05:00 the town shows "Day's done" and hides what needs you while the badge counts it.
   The header says "before 10:30" all day.
4. "Write a note" opens the list (`TownTarget.Write` goes to `work_list`).
5. An eight-item bar does not fit a phone; house signs show the first word only; four houses at most.
6. Inner pages share no shape and have no link to the town.
7. The town is a WebView with its own 3D code; Personal uses the Kotlin engine.

## The design

- One home. Town or list is a switch on it. Bar: Work, Projects, Add, Meetings, Promises.
  Library, People, Inbox, Decisions, Week and Ask are one tap from home. Nothing is removed
  (`docs.js` has the old-to-new map, also shown in the prototype).
- One page shape: a window onto the page's own small world, one sentence on where things stand,
  one filled action, then rows (three, then "Show all").
- Play carries meaning: a done task adds a floor, a kept wrap-up item flies into its crate,
  a settled disagreement removes the signpost.
- The `i` button on each screen says which current screens it replaces.
- Recorder, note editor, meeting transcript and document viewer are shared app-wide and unchanged.

## Building it (not started)

Use the app's engine (`feature/world`, spec in `design/playable-world/SPEC.md`), not the WebView.
`stages.js` holds one scene per page with its camera and tap targets.

## Not designed or not faked

Sharing, PDF, recording, calendar and audio playback show a notice. Answers on Ask are a fixed
sample. Checked in headless Chromium only.
