# Work, in two views

The clickable prototype of the Work vertical: a playable 3D world and a plain Professional view, sharing one set of pages and one state. Open `index.html`, no build step. Sample data only.

- `core.js`, `kit.js`, `scenery.js`, `post.js`: the hand-written WebGL engine, copied unchanged from `design/work-next` (no library, so it can move to the app's OpenGL ES 2 engine).
- `state.js`: sample data, the rules (late, waiting, next), reading a typed task, what Zuri answers.
- `worlds.js`: the 16 places. Each has a camera, scenery, labels, things to pick up and where they can go.
- `pages.js`: every screen, written once as `f(view, arg)`.
- `world.js`: camera, drawing, touch. `app.js`: the two frames and every action.

Rules it follows: anything done by dragging also has a button; Zuri adds by itself with Undo and asks before changing or closing; both views reach every page.

Stand-ins: Zuri knows a small set of phrases; recording, speaking, scanning, files and sharing only show where they open.
