---
paths:
  - "app/src/main/**/*.kt"
---
# Compose UI rules (loaded when you touch app code)

- Style through tokens: `MM.colors`, `MM.type`, `MM.space`, `MM.radius` (`ui/theme/`). No `Color(0x…)` outside `ui/theme/`: `ColorLiteralGuardTest` fails. A fixed palette for one area goes in `ui/theme/<Area>Colors.kt` (see `HorizonColors.kt`, `PaywallColors.kt`).
- `core/ui/mm/`, `ui/theme/DesignSystem.kt` and the Work page files also forbid `fontSize = N.sp` and `RoundedCornerShape(N.dp)` literals (`DesignSystemGuardTest`).
- Every screen works in light and dark. User-facing text goes in `res/values/strings_*.xml`; escape apostrophes (`\'`) or `mergeDebugResources` fails.
- Big files cost context: read only the function you need (`Grep -n`, then `Read` with offset/limit). The largest are `MeetingDetailScreen.kt`, `AcademicBlocks.kt`, `MediaViews.kt`, `GardenPlaceScreen.kt`, `FeedTab.kt`, `MainActivity.kt` (2,000+ lines each). New code goes in a new focused file, not on top of these.
- `processMeeting` in `MeetingProcessingPipeline.kt` is near the JVM 64 KB method limit: put new steps in their own suspend functions.
- Room: never reuse a schema number another branch shipped. Add a migration test for every schema bump.
