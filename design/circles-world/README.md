# Circles as a playable world

A design prototype, not app code. Sample data only; nothing reaches a server.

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
