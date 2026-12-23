# Circles as a playable world

A design prototype, not app code. Sample data only; nothing reaches a server.

Open `index.html` through any local web server (`python3 -m http.server` in this folder).

## The idea

Every circle is an island. The seven places are in the same spots on every island, so the layout is learned once.

| Place | Study group | Faith | Work | Friends and family | What the app already has |
|---|---|---|---|---|---|
| Home | Courtyard | The clearing | The quay | The porch | Circle home, unread |
| Board | Question tree | Prayer tree | Task wall | Memory line | Posts, replies, reactions |
| Chat | Round table | Fire circle | Deck table | Long table | Messages, polls, quiz polls |
| Events | Sessions | Gatherings | Lighthouse | Get-togethers | Events, RSVP, bring list |
| Relay | Study relay | Prayer chain | Review rota | Whose turn | Chains and hour slots |
| Shelf | Shared shelf | Scripture house | Brief shed | Letter box | Shared items, Keep |
| People | Classmates | Our people | The crew | Family | Members, roles, invite codes |

## New in the design, so needing a product decision

- Catch me up: the camera walks through everything unread.
- "This answered it" on a study question.
- The relay outside prayer circles (chains exist only as prayer chains today).
- Find across all circles.

## Porting note

The engine (`core.js`, `kit.js`, `scenery.js`, `post.js`, `ui.js`) is copied from the study world artifact. It is plain WebGL, so each effect can be rebuilt with OpenGL ES.
