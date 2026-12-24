# The playable world

How a MeetingMind space becomes a small 3D world the person can play in. Personal is the first
space built this way. Use this document when you redesign another space (Faith, Work, Learning).

The founder approved the look and behaviour in the web prototype in `prototype/`
(open `prototype/index.html` in a browser; it uses sample data). The Android build ports it into
`app/src/main/java/com/craftflowtechnologies/meetingmind/feature/world/`.

**Where it stands:** Personal is built in the app. It has been drawn on a desktop and unit tested,
but **it has not yet run on a phone**.

## 1. What it is, and what it is not

A world is a place the person visits, not a skin over a list.

- **One place per part of the space.** Garden, Journal, Seeds and so on. Each is a full-screen
  scene with one card over it. A map shows all the places.
- **The scene shows the person's real data.** A practice is a plant. An idea is a seed pot. A
  journal page is a pop-up book. Never show decorative sample data in the app.
- **Touching things does something.** Tap a plant, open that practice. Tap the book, step into the
  page.
- **Long writing gets a full page.** The world never squeezes an entry into a card. The existing
  full-screen pages stay, with a 3D scene set into them.
- **Nothing is removed.** The card holds the two or three main actions. "Everything here" opens the
  classic screen with every control it had before.

Do not make it a game with points, streaks or penalties. Missing a day costs nothing and nothing
withers.

## 2. Product rules that apply

From `agents/PRODUCT.md`, in the world too:

- Generic by default. Personal has no faith language. A Faith world may, because it is Faith.
- Experience first, notes after. The main button starts the experience; "Write" is quieter.
- Cloud first. No scene or feature is designed around the phone's model.
- The journal lock covers the world. A locked journal shows no titles, no words and no pictures, in
  any scene, on the map, or in a vignette.
- The companion is warm, not chatty, and never assumes it is morning.
- The look is local and playful (market stalls, huts, a minibus), with no flags, no national maps
  and no place names borrowed from a country. Places are named for what they are.

## 3. The look

- Low, rounded, soft shapes. Warm light, a soft rim light, real shadows.
- Three skies that blend into each other: day, dusk and night, following the phone's clock.
- A finishing pass gives a miniature-model look: soft top and bottom, gentle glow. Small scenes in a
  page go without it, and it is the first thing dropped on a slow phone.
- Always moving a little: grass sway, clouds, birds, butterflies, fireflies, water ripples.
- Text inside the world is painted on boards and pictures, in the app's own fonts.
- The companion lives in the places, wears something for each, hops where you tap and reacts when
  touched.
- There is no sound.

## 4. Anatomy of a space

| Piece | What it is | Personal's example |
|---|---|---|
| World map | An island with every place; tap one to go there | `MapScene`, route `personal/world` |
| Place | One scene and one card | `GardenScene` + `GardenWorld` |
| Card | Title, one line, two or three actions, "Everything here" | The day's question, Answer aloud, Write, Plant |
| Classic screen | The screen the space had before, unchanged | `PersonalHomeScreen` |
| Full page | A long-form screen with a 3D scene set into it | Journal page, seed card |
| Reading board | Long words read without leaving the world: scroll, autoplay, read aloud | `ReadingBoard` over `ReadScene`, built by `ReadingDocs` |
| Vignette | A small 3D scene inside a scrolling page | The page's words standing up |

Personal's small in-page scenes: the top of a journal page and between its paragraphs, the page
being written, a seed, a practice and an opened capsule. A small scene only decorates:
everything on the page is there without it.

Personal's places: Garden, Journal (glade, pop-up book, inside a page, days, photo line, shelf),
Seeds, Practices, Sky, Keepsakes, Privacy (Rituals and Journeys were removed from the app on 2026-12-23;
the prototype beside this file still shows them). The living journal garden page keeps
its classic screen.

## 5. How the code is split

```
feature/world/
  engine/   OpenGL ES 2 renderer. Plain Kotlin, no android.* imports.
  kit/      Shared things to build with: companion, props, scenery, crops, sky, motifs.
  scene/    The places, the journal world, the map and vignettes. Plain Kotlin, no android.* imports.
  android/  The world thread and EGL, the TextureView, text painting. The only Android code that touches GL.
  ui/       Compose: the world view, the place scaffold and card, per-place wrappers, data mapping.
```

The rule that matters: **`engine`, `kit` and `scene` never import `android.*` or `androidx.*`.**
That is what lets `tools/worldpreview` draw the same scenes to PNG files on a desktop, with no phone
and no emulator.

No game engine. The scenes are built in code from simple solids, so there are no model files to
ship and the APK grows by code only.

All world views share **one thread, one GL context and one `Renderer`** (`android/WorldThread`), so a
page with several small scenes stays cheap. Do not give a view its own.

## 6. Data contract

Each scene takes one small, immutable data class (`scene/WorldData.kt`). The scene reads nothing
else: no database, no view model, no clock other than the one passed in.

- `ui/WorldMapping.kt` maps existing view-model state into that class. It is pure, and tested. Do not
  add a second source of truth.
- A scene reports taps as a `WorldTap` (a kind and an id). `ui/` turns it into navigation or a view
  model call. Scenes never navigate or write.
- **What must stay hidden is dropped in the mapping, not in the scene.** A sealed page reaches the
  world with no title, words, mood or photos; a capsule before its day is called "Sealed".
- Lists are capped at what fits the scene. "Everything here" shows them all.
- An empty state is part of the design: empty pots, a blank first page. Never fill it with invented
  data.

## 7. Writing a scene

Extend `WorldScene` (places extend `PlaceScene(PlaceId)`; small ones extend `Vignette`):

| Member | What it is for |
|---|---|
| `key` | Scenes with the same key are the same place: camera and companion stay, data animates across. |
| `description` | What the scene shows, for screen readers. |
| `build(s)` | Runs once. Everything that never moves; merged into a few meshes. |
| `draw(s)` | Every frame: things that move or depend on data. |
| `update(s, dt)` | Particles and timers. |
| `hits(s)` | Tappable points, each with a `WorldTap` or something the companion says. |
| `shown(s, previous)` | On arrival and when data changes. |
| `act(s, action)` | A card button that moves something ("water", "pump", "spray"). |
| `pose` / `poseFor(aspect)`, `ground` | The opening view and the land. |
| `outfit`, `prop`, `greeting`, `start`, `companionScale`, `hasCompanion` | The companion here. |
| `fixedTime`, `fog`, `flame(s)`, `shadowSize`, `tilt`, `finishing`, `turn`, `shift`, `lookingUp`, `swipes`, `overlay(s)` | The less common dials; see `WorldScene.kt`. |

Rules:

- Use `s.spring(id, target)` for anything that changes. Things pop, settle and bounce; they do not
  jump or fade linearly.
- Randomness is `rnd` from the draw context, never unseeded `kotlin.random`. A place must look the
  same every time.
- Use `tm`, not `t`, for idle motion: it holds still under reduced motion.
- Colours are `0xRRGGBB` integers. Do not use Compose `Color` in `engine`, `kit` or `scene`.
- Build repeated things once with `proto(key) { }` and `stamp` them.
- Bake what you can. The preview prints each scene's draw count and time; compare with the others.

## 8. Interaction

- Tap: things first, then the companion, then the ground (the companion hops there).
- Drag sideways: look around, within a small angle. In the pop-up book a swipe turns the page.
- Drag up on the card, or tap "Everything here": the classic screen. A "World" pill and Back return.
- The map button sits top left in every place.
- In a small in-page scene only sideways drags are taken, so the page still scrolls.
- Every tappable thing that *does* something must also be reachable without the scene: a card button
  or the classic screen. Screen readers use those, not the canvas.

## 9. Accessibility, battery and old phones

- **Reduced motion** (the companion's setting, the app's, or system animations off): no idle motion
  or camera drift; a scene redraws only when something changes.
- **Slow phone:** the renderer drops the finishing pass, then halves the shadow map.
- **Battery saver:** about 30 frames a second.
- **Off screen or app in the background:** drawing stops. The GL context is freed shortly after the
  last world view goes.
- **GL unavailable or a shader fails:** `WorldSupport.failed` is set and every place shows its classic
  screen. The space must work without its world.
- The view has a content description that says what the place shows.

## 10. Privacy

- A world never sends anything anywhere. It draws what is already on the phone.
- A journal-backed place sits behind the same lock as its classic screen, checked **before** the
  scene is composed (`JournalLockGate` at the route, or `journalItemLocked` in the host). The
  Sanctuary lock keeps its places on the classic gate until unlocked.
- The journal's glade shows no titles or words; they appear once the book is opened or a page is
  put on the reading board.
- The reading board holds only the person's own words. A sealed page or unready letter hands it
  none; hidden pages stay out of threads, starters and kept lines. Journal words on the board
  outside the journal route sit in a `JournalLockGate`.
- Board text is real Compose text, never a texture: screen readers read it and it is not cached.
- The app's screen shield covers the world like any other screen.

## 11. Testing

- `tools/worldpreview`: `./run.sh [out-folder] [name-filter]` renders scenes with made-up data to PNG
  files. **Look at them.** This is how you see a scene without a phone.
  `WORLD_GLSL="#version 100" ./run.sh` checks the shaders as GLSL ES.
- `app/src/test/.../feature/world/`: `WorldSceneTest` (every scene draws, taps reach the right ids),
  `WorldMappingTest` (what is hidden), `WorldPlaceTest` (card, classic screen and back).
- `LocalWorldEnabled` is **false by default**; `MainActivity` turns it on. Screen tests therefore see
  classic screens unless they ask for the world.
- A desktop render is not a phone. Say in your report that the world has not run on a device until
  it has.

## 12. Adding a new space, step by step

1. Read the space's product rules and list its parts. Each becomes a place or stays a classic
   screen. Do not invent places with nothing to show.
2. Sketch it in a web prototype first, using `prototype/` as the base, and get it approved.
3. For each place, add its data class to `WorldData.kt`, then write its scene. Add its `PlaceId`.
4. Add its map (a `MapScene` of its own, or give `MapScene` the space's places).
5. Add shots to `tools/worldpreview`'s `Shots.kt`, render, and compare with the approved prototype.
6. Wrap the existing screen: `WorldPlace(name, scene, card, onTap) { ExistingScreen() }`. Put the
   wrapper in the screen's host, keep sheets and dialogs outside it, and do not remove anything from
   the screen.
7. Put any lock before the wrapper. Move a screen's own `BackHandler` inside the classic lambda, so
   it wins over the world's.
8. Check what the classic screen did on open or resume (refreshing, sensors, screen flags) and keep
   it working while the world is showing.
9. Add vignettes to long pages only where the words or data give them something to show.
10. Test the lock, reduced motion, an empty account and a full one.

## Circles (v3)

Circles differs from the places above in one way: a world may show words, on its big screen and on the
board above the tree, because the card under it shows the same ones. They reach the scene as a
`ScreenCard` (`scene/circles/CircleData.kt`), built only in `ui/CircleCards.kt`, which names anything
anonymous "Someone" with no face. `CircleSceneData` itself still carries no words. What people do is
animated from the difference between one set of data and the next (`happenings`), never invented.
Design: `design/circles-world-v3`.
