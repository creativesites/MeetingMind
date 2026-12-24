# Circles world, v3 (design prototype)

A playable web prototype for approval before the native build. Sample data only.
It starts from v2 (`../circles-world`) and answers the phone test of the first native build.

## What changes from v2 and the build

- The world is never covered. A small card sits under it, as in Personal.
- Every island has a big screen: pinned, newest, next gathering, in full. It also runs Catch up.
- Every area opens as a full page with a live window onto its place on the island.
- The sea shows one island at a time. Swipe to sail.
- Zuri: tap for a menu; reacts, seats you, waves people in.

## It comes alive (`live.js`)

- Chat: the sender stands, a letter flies to the big screen, and you can step or replay the talk.
- Posts fly to the tree, prayers send a flame, newcomers walk up from the jetty, people walk to events.
- All of it follows changes in the circle's data. The sample arrivals are for this preview only.

Nothing here is a new Circles feature. `v3.js` and `v3.css` hold the new shell.
Serve the folder over http and open `index.html`.
