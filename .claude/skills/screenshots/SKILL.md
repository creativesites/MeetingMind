---
name: screenshots
description: Record, verify and look at Roborazzi screenshot goldens for Compose screens. Use after any visible UI change, or when asked to show how a screen looks without a phone.
---
# Screenshot goldens (Roborazzi)

1. Record: `tools/gradle/gw.sh :app:testDebugUnitTest --tests '*<Screen>ScreenshotTest*' -Proborazzi.test.record=true`
2. Find what changed: `git status --short app/src/test/screenshots` (committed goldens). Tests that write to `build/outputs/roborazzi/` are git-ignored; copy any you need to keep into `design/<area>/shots/`.
3. **Look at every changed PNG yourself** with Read before you call it done: clipped text, overlap, contrast, both light and dark.
4. Commit the goldens with the code that changed them.

- New screen: copy the pattern from `MMComponentScreenshotTest` (light and dark, `captureRoboImage(filePath = "src/test/screenshots/<area>/<name>_<theme>.png")`). Pin the clock; wrap companions per `.claude/rules/tests.md`.
- To share an image with the founder, use SendUserFile; for a store graphic, frame the golden, do not mock the screen.
