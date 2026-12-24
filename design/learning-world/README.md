# Learning world (v2 approved and built)

Playable prototype of the Learning space as a 3D study island, in the style of the personal "little world".
Artifact: https://claude.ai/artifact/M4t9CGRDb9upddmmy7bnii. The app's copy is in `app/src/main/assets/learning_world/`.

Seven places: Today, Library, Lecture hall (record), Practice bridge, Teach Zuri, Sky (progress), Exam summit.
One lecture is one book; lectures are long (1 to 2 hours) and are read by chapter, with transcript, notes and audio.
Sample data only. Recording and speech are simulated.

Run: open `index.html` in a browser. `core.js`, `kit.js`, `scenery.js`, `post.js` and `ui.js` are copied unchanged
from the personal world; `data.js`, `world.js`, `app.js`, `screens.js` are new.

## v2 (long lectures)

Artifact: https://claude.ai/artifact/R3cTuZRAhitMJK6FnAX3Yg (v1 above is kept as it was). `reader.js` holds the reader, `start.js` the startup.
One lecture is one book. Lectures run 1 to 2 hours and are read by chapter. The sample chapter text is shortened, and reading times are estimated from the recording's length.
