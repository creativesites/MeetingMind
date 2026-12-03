package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The Horizon home's painted world: the hills under the sky, the day path and its lanterns, the space portals and the
 * night card. Like [BentoColors], these are artwork colours: the sky itself comes from TimeOfDaySky, and the page below
 * the hills uses the theme's own background, so only the scenery is fixed here.
 */
object HorizonColors {
    /** Light on the scenery: icons and text on coloured orbs and buttons, glints and highlights. The same in both themes. */
    val Light = Color.White

    // Hills, back then middle, for each part of the day (core.timeline.SkyPhase).
    val NightHillBack = Color(0xFF1E2656)
    val NightHillMid = Color(0xFF141A40)
    val DawnHillBack = Color(0xFF8E72B8)
    val DawnHillMid = Color(0xFF5E4E96)
    val MorningHillBack = Color(0xFF8FCBB4)
    val MorningHillMid = Color(0xFF5FA88C)
    val DayHillBack = Color(0xFF9ACB8C)
    val DayHillMid = Color(0xFF5E9F6C)
    val GoldenHillBack = Color(0xFFC98A6B)
    val GoldenHillMid = Color(0xFF9C5F5A)
    val DuskHillBack = Color(0xFF8E4C7A)
    val DuskHillMid = Color(0xFF5E3264)

    /** Text and icons on the sky: the sky is always deep enough for white. */
    val SkyInk = Color(0xFFFFFFFF)
    val SkyGlass = Color(0x29FFFFFF)
    val SkyGlassEdge = Color(0x33FFFFFF)
    val BubbleDay = Color(0x3D0B1B3A)
    val BubbleNight = Color(0x5214163C)

    val Cloud = Color(0xFFFFFFFF)
    val CloudWarm = Color(0xFFF4A99B)
    val CloudNight = Color(0xFF2C3570)

    /** The day path: walked (past) and still ahead. */
    val PathPast = Color(0xF2FFECBE)
    val PathAhead = Color(0xB3FFFFFF)
    val NowSun = Color(0xFFFFB547)
    val NowMoon = Color(0xFFC9D4FF)
    val LanternRing = Color(0xFFFFFFFF)
    val LanternPast = Color(0xD9FFFFFF)
    val LanternTip = Color(0xB80B1228)
    val Star = Color(0xFFFFFFFF)
    val ConstellationLine = Color(0x73C9D4FF)

    // The spaces: a light and a deep stop for each portal's scene.
    val Work = Color(0xFF3E6CF0)
    val WorkDeep = Color(0xFF1C2E86)
    val WorkBuilding = Color(0xFF2A47B8)
    val WorkBuildingDeep = Color(0xFF1F3A96)
    val WorkWindow = Color(0xFFFFD98A)
    val Learning = Color(0xFF12A7A0)
    val LearningDeep = Color(0xFF0A4652)
    val LearningShelf = Color(0xFF073840)
    val SpineGold = Color(0xFFF2C14E)
    val SpinePaper = Color(0xFFE9F5F3)
    val SpineCoral = Color(0xFFF07A5F)
    val SpineMint = Color(0xFF7FD6C9)
    val SpineSea = Color(0xFF2F6F86)
    val Ribbon = Color(0xFFFFD45C)
    val Faith = Color(0xFFE9A93D)
    val FaithDeep = Color(0xFF8A4415)
    val FaithWindow = Color(0xFFFFE7B0)
    val FaithFrame = Color(0xFFC98A2E)
    val FaithRay = Color(0x59FFF0C8)
    val Personal = Color(0xFFE86F7E)
    val PersonalDeep = Color(0xFF9A3A63)
    val PersonalHill = Color(0xFF7A2E57)
    val Leaf = Color(0xFF7BD488)
    val LeafDeep = Color(0xFF5FBF77)
    val Stem = Color(0xFF9EE29B)
    val Sunny = Color(0xFFFFF1C9)
    val Tasks = Color(0xFF7C5CF0)
    val TasksDeep = Color(0xFF3B2A99)
    val PortalScrim = Color(0xB3080E24)
    val PortalInk = Color(0xFFFFFFFF)

    /** The capture orb while recording, and its rings. */
    val Recording = Color(0xFFE11D48)
    val RecordingLight = Color(0xFFFF8BA5)

    // The night's "close the day" card, the same in both themes (it sits under a night sky).
    val NightCard = Color(0xFF1D2557)
    val NightCardDeep = Color(0xFF121735)
    val NightInk = Color(0xFFEEF2FF)
    val NightInkSoft = Color(0xFFAFC0FF)
    val NightCaptureWork = Color(0xFF8FB0FF)
    val NightCaptureLearning = Color(0xFF7FE0D6)
    val NightCaptureFaith = Color(0xFFFFD98A)
    val NightCapturePersonal = Color(0xFFFFB3C0)
}
