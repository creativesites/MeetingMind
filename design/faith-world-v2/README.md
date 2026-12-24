# Still Waters v2: the valley leads into the screens we already have

For the founder to review. **No Android code has changed.** Private artifact: https://claude.ai/artifact/L6htEReCgjzy7yy5YESkV6 (or open `index.html`).

## The idea
- The world is the way in. Each place opens an existing screen, **shown as it is**. The pictures in `img/` are rendered from the current code by its screenshot tests (sample content).
- One feature is rebuilt as a playable world: **Pray With Me**.
- No new features or pages. v1 (`design/faith-world/`) redrew the screens and added features; v2 replaces that approach.

| Place | Opens |
|---|---|
| Faith | Faith home |
| Bible | Bible home |
| Devotional | Today's devotional |
| Prayer | Pray with me (the new world) and Praying for |
| Plans | Reading plans |
| Remembrance | Wall of Remembrance |
| Sermon | The recorder |
| Circles | A circle, and the list |

## Pray With Me as a world
| Today (`PrayWithMeScreen`, `PraySession`) | In the clearing |
|---|---|
| 5 ways to pray | Same choices; Take turns passes a flame, Pray for me lets light fall, Mostly listen dims the light |
| 5 styles | Each is its own place: fire, four ACTS stones, olive by water, chapel arch, still water |
| Prayer list checkboxes | Lanterns you bring to the light |
| Devotional checkbox, "on your heart" | A book and a page in the clearing |
| Voice | Same voices |
| Begin praying | Hold to begin |
| Orb, captions, quick asks, mic, type, Amen | Same controls; the orb is in the world, and you tap it to interrupt |
| Go in peace | The lanterns rise; keep as a note, pray again |

**Simulated:** the companion (scripted lines), the microphone, saving and reporting. Your screens are pictures: only the marked areas respond.

The screen pictures came from `FaithScreenshotTest`, `DevotionalScreenshotTest`, `PrayWithMeTest`, `CirclesScreenshotTest`, the checked-in Bible and sermon screenshots, and an uncommitted one-off test for Praying for, Reading plans and the Wall of Remembrance.
