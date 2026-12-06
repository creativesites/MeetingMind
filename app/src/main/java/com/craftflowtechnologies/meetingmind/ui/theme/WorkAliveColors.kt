package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Work, alive (design/work-alive/): the skyline artwork that runs through every Work page. Meetings are towers,
 * projects are buildings, the week is five towers. Theme roles (ink, surface, accent) still come from `MM.colors`;
 * only the painted scenery and the fixed kind colours live here, because `ColorLiteralGuardTest` allows `ui/theme`.
 */
object WorkAliveColors {
    /** Text and icons painted on the sky or on a tower. The same in both themes. */
    val OnScene = Color(0xFFFFFFFF)

    // The far city under the sky: a back row and a nearer row, for day and for night.
    val CityFarDay = Color(0x4D1C2E86)
    val CityNearDay = Color(0x801C2E86)
    val CityFarNight = Color(0xFF1B2347)
    val CityNearNight = Color(0xFF242E5C)
    /** The warm city behind a project building (the Kestrel page's peach skyline). */
    val CityWarmDay = Color(0xFFF3C9A6)
    val CityWarmNight = Color(0xFF2A3657)

    // A meeting tower: still to come, recorded (lit), and the next one (beacon on top).
    val TowerAhead = Color(0xFF5876E8)
    val TowerAheadDeep = Color(0xFF2A47B8)
    val TowerPast = Color(0xFF3B4F9E)
    val TowerPastDeep = Color(0xFF26346E)
    val WindowLit = Color(0xFFFFD98A)
    val WindowGlow = Color(0x80FFC878)
    val WindowDark = Color(0x40FFFFFF)
    val Beacon = Color(0xFFE11D48)
    val BeaconGlow = Color(0x66E11D48)
    val NowBeam = Color(0xE6FFFFFF)
    val Scaffold = Color(0x803B1D0B)
    val ScaffoldNight = Color(0x80FFFFFF)

    // The week: five towers at dusk.
    val WeekSkyTop = Color(0xFF3B4C9B)
    val WeekSkyMid = Color(0xFF9A5C9C)
    val WeekSkyBottom = Color(0xFFF09A6C)
    val WeekSkyTopNight = Color(0xFF1B1940)
    val WeekSkyMidNight = Color(0xFF4A2B5C)
    val WeekSkyBottomNight = Color(0xFF7A3E52)
    val WeekTower = Color(0xFF5D4D9A)
    val WeekTowerDeep = Color(0xFF3A2E6E)
    val Sun = Color(0xFFF6A04D)
    val SunCore = Color(0xFFFFE7B0)

    // The project hero sky: warm by day, plum by night.
    val ProjectSkyTop = Color(0xFFFDE7D4)
    val ProjectSkyBottom = Color(0xFFFFF4EA)
    val ProjectSkyTopNight = Color(0xFF1A1640)
    val ProjectSkyBottomNight = Color(0xFF3B2650)
    val ProjectSkyInk = Color(0xFF3B1D0B)

    /** A glassy chip or tooltip on the scene. */
    val SceneGlass = Color(0x33FFFFFF)
    val SceneGlassStrong = Color(0xD1FFFFFF)
    val SceneShade = Color(0xCC0B1228)
    /** The dark toast used on every Work page. */
    val Toast = Color(0xFF151827)
    val ToastAction = Color(0xFF9DB8FF)

    // Kinds of thing found in a meeting. Fixed so the same kind reads the same everywhere.
    val KindDecision = Color(0xFF7C5CE0)
    val KindChange = Color(0xFF0E9F8E)
    val KindTheyOwe = Color(0xFFE0782F)
    val KindQuestion = Color(0xFF64748B)
    val KindFile = Color(0xFFDC2626)
    val KindRisk = Color(0xFFB45309)

    // AliveNotes (Work Notes tab): the paper cards that hold pinned notes, day and night, and their ink.
    val NotesPaperDay = Color(0xFFFFF4DC)
    val NotesPaperNight = Color(0xFFE9D9B4)
    val NotesPaperInk = Color(0xFF2B2112)
    // AlivePrepare (Prepare, one design for the screen and the sheet): the blue meeting sky behind the hero.
    val PrepareSkyTop = Color(0xFF4E9FF0)
    val PrepareSkyMid = Color(0xFF8CC6F6)
    val PrepareSkyBottom = Color(0xFFDDEFFC)
    val PrepareSkyTopNight = Color(0xFF0E1A3D)
    val PrepareSkyMidNight = Color(0xFF1B2B5E)
    val PrepareSkyBottomNight = Color(0xFF2E3F7C)
    /** Ink on the blue sky by day. Night uses [OnScene]. */
    val PrepareSkyInk = Color(0xFF0B1B3A)
    /** AliveNotes: a key moment's tick on a note's waveform (design/work-alive/Notes.dc.html). */
    val NotesKeyMoment = Color(0xFFF59E0B)
}
