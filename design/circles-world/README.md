# Circles as a playable world

A design prototype (approved 2026-12-23), now also built in the app. The prototype here uses sample data only.

## In the app

Code: `feature/world/scene/circles/` (the island and the sea, plain Kotlin), `feature/world/ui/CircleMapping.kt`
(what the world is told) and `CircleWorlds.kt` (the sheet over the island). The pages in the sheet are the app's
own Circles screens, unchanged. **Classic view** is in a circle's ⋯ menu and at the top of the list.

What the island is told: a post is a shape and a colour, never words or an author; the newest chat line is shown
only while Chat is open; join requests only to admins.

Not in the app yet, from this prototype: the shared shelf and care corner on the island (both are still on the
pages), the camera walk in Catch up, emoji floating from your finger (the island bursts instead), quiz and
answered-prayer reactions, and more than six islands on the sea.

Checked on desktop OpenGL (`tools/worldpreview`) and by unit tests. **Not yet run on a phone.**

## The prototype

Open `index.html` through any local web server (`python3 -m http.server` in this folder).

## The idea

Every circle is an island. Inside it are the app's own places, behind the app's own dock
(Home · Updates · ＋ · Chat · People). Each place is a real page in a sheet you can pull up, and the island
above answers what you do. Only features Circles already has are shown.

| In the app | In the world |
|---|---|
| Circle list, space tabs, search, new, join | A sea of islands above the list |
| Home (Work: Overview) | The island: study room, living room, front porch or work overview |
| Updates, filters, composer, comments, bookmarks | Question tree, prayer tree, task wall or memory line |
| Chat, polls, quiz polls, cards, celebrate, prayer chain | The table or fire circle; the newest message shows on a sign |
| People, roles, join requests, invite | Members stand on the stones; requests wait on the jetty |
| Events, RSVP, what to bring | The gathering house |

## What makes it playful

Reactions float up from your finger. Praying lights a candle. Answering a quiz, finishing a task, letting
someone in or celebrating gets a response from Zuri and the island. Catch up walks the camera through what is new.

## Simulated here

- Photo, video, PDF and voice notes are placeholders.
- Replies and typing in chat are canned.
- Invites, email, calendar, sharing and notifications only show a message.
- The preview holds up to six islands.

## Porting note

The engine (`core.js`, `kit.js`, `scenery.js`, `post.js`, `ui.js`) is copied from the study world artifact. It
is plain WebGL, so each effect can be rebuilt with OpenGL ES. Not yet tried on a real phone.
