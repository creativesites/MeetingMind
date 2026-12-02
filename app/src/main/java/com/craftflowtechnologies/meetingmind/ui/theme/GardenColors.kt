package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.lerp

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The time of day the Personal garden is drawn at. */
enum class GardenPhase { DAWN, DAY, DUSK, NIGHT }

/**
 * One painted garden: the sky, the hills, the soil and the glass and ink that sit on top of them.
 *
 * The scene is an illustration, so its colours are fixed per time of day rather than taken from
 * the theme. The theme still decides how bright it may get: in the dark theme, dawn and day are
 * painted as deep, moonlit versions so the garden never flashes a light screen at someone who
 * asked for dark.
 */
@Immutable
data class GardenPalette(
    val skyTop: Color,
    val skyMid: Color,
    val skyLow: Color,
    /** The sun or the moon. */
    val sun: Color,
    val sunGlow: Color,
    val hillFar: Color,
    val hillNear: Color,
    val ground: Color,
    /** Below the garden: the panel that holds the seed jar and the bar. */
    val soil: Color,
    /** Text and icons painted on the scene. */
    val ink: Color,
    val inkSoft: Color,
    /** Frosted cards over the scene, and their hairline. */
    val glass: Color,
    val glassLine: Color,
    /** 0 to 1: how much the stars show. */
    val stars: Float,
    /** 0 to 1: how much the fireflies glow. */
    val fireflies: Float,
    /** Sun or moon position as fractions of the scene's width and height. */
    val sunX: Float,
    val sunY: Float,
    /** True when [ink] is light: the scene is dark behind it. */
    val darkScene: Boolean,
    /** The stars' colour: white on a dark sky, ink blue on a pale one. */
    val star: Color = Color(0xFFFFFFFF)
)

/** The lantern screen's colours for one theme. */
@Immutable
data class LanternPalette(
    /** The corners of the room, the middle, and the warm light around the lantern. */
    val edge: Color,
    val middle: Color,
    val glow: Color,
    val ink: Color,
    val inkSoft: Color,
    /** Quiet buttons' fill and hairline. */
    val quiet: Color,
    val line: Color
)

/** The pastel tiles around the garden (seed jar, sky, practice thumbnails) and the seed packets, per theme. */
@Immutable
data class GardenTiles(
    val jarTop: Color, val jarBottom: Color, val jarInk: Color, val jarInkSoft: Color, val jarGlass: Color, val jarLine: Color,
    val skyTop: Color, val skyBottom: Color, val skyInk: Color, val skyInkSoft: Color, val skyStar: Color,
    val packet: Color, val packetBand: Color, val packetInk: Color, val packetInkSoft: Color, val packetButton: Color, val packetButtonInk: Color,
    /** Behind a small plant in a list row. */
    val thumb: Color
)

/** Fixed colours for the garden and its plants. */
object GardenColors {
    // The lantern gold, shared with the Bento circle tile, and the ink that reads on it.
    val Gold = Color(0xFFF5C86B)
    val GoldSoft = Color(0xFFF7D488)
    val GoldDeep = Color(0xFFF2BC55)
    val OnGold = Color(0xFF2A1F0E)
    // The soil under the Sanctuary's garden pages (GardenTheme / gardenMMColors): light ink on dark soil.
    val SoilInk = Color(0xFFFBF6EE)
    val SoilInkSoft = Color(0xFFD9D1E2)
    val SoilGlass = Color(0x17FFFFFF)
    val SoilLine = Color(0x2EFFFFFF)
    // Seed packets: paper packets with a printed band, the same in both themes (they are objects).
    val Packet = Color(0xFFFBF6EC)
    val PacketBand = Color(0xFFF1DDBA)
    val PacketInk = Color(0xFF2A1F14)
    val PacketInkSoft = Color(0xFF6B5A44)
    val PacketButton = Color(0xFF2A1F14)
    val PacketButtonInk = Color(0xFFFBF6EC)
    /** Gold text on a light scene's glass (4.5:1 or better). */
    val GoldInk = Color(0xFF7A4F12)
    val Ember = Color(0xFFFFE9AE)
    val EmberGlow = Color(0xFFFFD478)

    // Plants. Four leaf greens from oldest (darkest) to newest (lightest), the stem, the flower.
    val Stem = Color(0xFF5FA97C)
    val Leaf1 = Color(0xFF6DBA88)
    val Leaf2 = Color(0xFF7CC796)
    val Leaf3 = Color(0xFF93D6A8)
    val Leaf4 = Color(0xFFA9E2BA)
    /** A resting plant's leaves: the same shapes, drier. */
    val LeafResting = Color(0xFFA9B58A)
    val StemResting = Color(0xFF8C9A6E)
    val BloomCore = Color(0xFFC7792E)
    val Seed = Color(0xFFB47A3C)
    val Mound = Color(0x33FFFFFF)
    val Star = Color(0xFFFFFFFF)
    /** Stars on the light sky, a star chart on paper: ink blue, with the chosen constellation in deep gold. */
    val ChartInk = Color(0xFF2B3A67)

    // Your sky: one tint per constellation, cycled in order (gold, blue, rose, mint). Fixed like the rest of the garden.
    val SkyBlue = Color(0xFF9FC7FF)
    val SkyRose = Color(0xFFF2A7C9)
    val SkyMint = Color(0xFF9FE3C2)
    val SkyTints: List<Color> = listOf(Gold, SkyBlue, SkyRose, SkyMint)

    // The seed jar's glass: a faint fill, a hairline edge and a shine, drawn over the sky.
    val JarGlass = Color(0x24FFFFFF)
    val JarLine = Color(0x8CFFFFFF)
    val JarShine = Color(0x59FFFFFF)

    fun palette(phase: GardenPhase, darkTheme: Boolean): GardenPalette = if (darkTheme) dark(phase) else light(phase)

    fun tiles(darkTheme: Boolean): GardenTiles = if (darkTheme) GardenTiles(
        jarTop = Color(0xFF2A2016), jarBottom = Color(0xFF1E1710), jarInk = Color(0xFFF6E6CF), jarInkSoft = Color(0xFFD3BC9A), jarGlass = Color(0x1AFFFFFF), jarLine = Color(0xFF6B5A44),
        skyTop = Color(0xFF171B3A), skyBottom = Color(0xFF10132B), skyInk = Color(0xFFE4E7FF), skyInkSoft = Color(0xFFB4BAE6), skyStar = Color(0xFFDCE1FF),
        packet = Color(0xFF1B1812), packetBand = Color(0xFF3A2E1C), packetInk = Color(0xFFF4E9D7), packetInkSoft = Color(0xFFCDB58F), packetButton = Color(0xFFF5C86B), packetButtonInk = Color(0xFF2A1F0E),
        thumb = Color(0xFF16261E)
    ) else GardenTiles(
        jarTop = Color(0xFFFFF4E6), jarBottom = Color(0xFFFBE4CA), jarInk = Color(0xFF5B3A16), jarInkSoft = Color(0xFF7A5732), jarGlass = Color(0xA6FFFFFF), jarLine = Color(0xFFE2C9A6),
        skyTop = Color(0xFFEEF0FB), skyBottom = Color(0xFFDFE3F7), skyInk = Color(0xFF272C66), skyInkSoft = Color(0xFF4A4F86), skyStar = Color(0xFF3F4BA0),
        packet = Color(0xFFFFFDF8), packetBand = Color(0xFFF4E3C3), packetInk = Color(0xFF2A1F14), packetInkSoft = Color(0xFF6B5A44), packetButton = Color(0xFF2A1F14), packetButtonInk = Color(0xFFFBF6EC),
        thumb = Color(0xFFF1F7EF)
    )

    /** The lantern: a warm, lamplit room in the light theme and a night garden in the dark. */
    fun lantern(darkTheme: Boolean): LanternPalette = if (darkTheme) LanternPalette(
        edge = Color(0xFF0A0918), middle = Color(0xFF1A1533), glow = Color(0xFF3A2448),
        ink = Color(0xFFF7F2EA), inkSoft = Color(0xFFBFB5D6), quiet = Color(0x14FFFFFF), line = Color(0x33FFFFFF)
    ) else LanternPalette(
        edge = Color(0xFFF3E7D6), middle = Color(0xFFF8EEDF), glow = Color(0xFFF6D9A8),
        ink = Color(0xFF2A1F14), inkSoft = Color(0xFF5E4C36), quiet = Color(0x0F2A1F14), line = Color(0x332A1F14)
    )

    /**
     * The light theme: every hour is a light, pastel scene, so the garden sits in a light app like
     * every other screen. Evening is peach and lilac; night is a pale, moonlit blue with ink stars.
     */
    private fun light(phase: GardenPhase): GardenPalette = when (phase) {
        GardenPhase.DAWN -> GardenPalette(
            skyTop = Color(0xFFF7E2D8), skyMid = Color(0xFFF5D2C5), skyLow = Color(0xFFFCEBD3),
            sun = Color(0xFFFFF4D8), sunGlow = Color(0xA6FFE2AA),
            hillFar = Color(0xFFE2D3E0), hillNear = Color(0xFFC9DCC9), ground = Color(0xFFADD0B5), soil = Color(0xFFFAFAF9),
            ink = Color(0xFF2A1F33), inkSoft = Color(0xFF4E3F57), glass = Color(0xB8FFFFFF), glassLine = Color(0xF2FFFFFF),
            stars = 0f, fireflies = 0f, sunX = 0.7f, sunY = 0.42f, darkScene = false
        )
        GardenPhase.DAY -> GardenPalette(
            skyTop = Color(0xFFCDE8F4), skyMid = Color(0xFFE4F2F1), skyLow = Color(0xFFF6F3E6),
            sun = Color(0xFFFFF6D6), sunGlow = Color(0xB3FFF1C2),
            hillFar = Color(0xFFCFE5D2), hillNear = Color(0xFFAFD5BB), ground = Color(0xFF93C6A5), soil = Color(0xFFFAFAF9),
            ink = Color(0xFF15241C), inkSoft = Color(0xFF3A5446), glass = Color(0xB8FFFFFF), glassLine = Color(0xF2FFFFFF),
            stars = 0f, fireflies = 0f, sunX = 0.8f, sunY = 0.17f, darkScene = false
        )
        GardenPhase.DUSK -> GardenPalette(
            skyTop = Color(0xFFE4DFF6), skyMid = Color(0xFFF3D9E7), skyLow = Color(0xFFFBE6CF),
            sun = Color(0xFFFFE2AE), sunGlow = Color(0x99FFD3A0),
            hillFar = Color(0xFFD9DDEE), hillNear = Color(0xFFBBD6C3), ground = Color(0xFF9FC8AA), soil = Color(0xFFFAFAF9),
            ink = Color(0xFF24203A), inkSoft = Color(0xFF4F4866), glass = Color(0xB8FFFFFF), glassLine = Color(0xF2FFFFFF),
            stars = 0f, fireflies = 0.55f, sunX = 0.7f, sunY = 0.36f, darkScene = false
        )
        GardenPhase.NIGHT -> GardenPalette(
            skyTop = Color(0xFFD5DBF2), skyMid = Color(0xFFE4E7F6), skyLow = Color(0xFFF0EEF6),
            sun = Color(0xFFFFFFFF), sunGlow = Color(0xCCE6EAFF),
            hillFar = Color(0xFFCDD5EA), hillNear = Color(0xFFB5C4DC), ground = Color(0xFFA3B8D1), soil = Color(0xFFFAFAF9),
            ink = Color(0xFF1E2547), inkSoft = Color(0xFF454E78), glass = Color(0xB3FFFFFF), glassLine = Color(0xF2FFFFFF),
            stars = 0.9f, fireflies = 0.5f, sunX = 0.8f, sunY = 0.17f, darkScene = false, star = Color(0xFF7E89BF)
        )
    }

    /** The dark theme: every phase is a night scene, tinted by the hour, so nothing glares. */
    private fun dark(phase: GardenPhase): GardenPalette = when (phase) {
        GardenPhase.DAWN -> GardenPalette(
            skyTop = Color(0xFF15142C), skyMid = Color(0xFF3A2A4E), skyLow = Color(0xFF8A5A64),
            sun = Color(0xFFF6D9B8), sunGlow = Color(0x59E8A27A),
            hillFar = Color(0xFF332A4A), hillNear = Color(0xFF241F3A), ground = Color(0xFF1A162C), soil = Color(0xFF121022),
            ink = Color(0xFFF7F1EA), inkSoft = Color(0xFFD6CBDC), glass = Color(0x6B14102C), glassLine = Color(0x2EFFFFFF),
            stars = 0.45f, fireflies = 0.4f, sunX = 0.64f, sunY = 0.5f, darkScene = true
        )
        GardenPhase.DAY -> GardenPalette(
            skyTop = Color(0xFF0E1C2A), skyMid = Color(0xFF1C3442), skyLow = Color(0xFF345A5C),
            sun = Color(0xFFE8F0E6), sunGlow = Color(0x40B8E0D0),
            hillFar = Color(0xFF203A38), hillNear = Color(0xFF172C2B), ground = Color(0xFF11201F), soil = Color(0xFF0C1716),
            ink = Color(0xFFEFF5F1), inkSoft = Color(0xFFC3D3CB), glass = Color(0x70081A1A), glassLine = Color(0x29FFFFFF),
            stars = 0.2f, fireflies = 0f, sunX = 0.8f, sunY = 0.075f, darkScene = true
        )
        GardenPhase.DUSK -> GardenPalette(
            skyTop = Color(0xFF120F28), skyMid = Color(0xFF34224A), skyLow = Color(0xFFA2655A),
            sun = Color(0xFFF2C894), sunGlow = Color(0x66E88A5E),
            hillFar = Color(0xFF2C2348), hillNear = Color(0xFF1F1A37), ground = Color(0xFF17132A), soil = Color(0xFF100D20),
            ink = Color(0xFFFBF6EE), inkSoft = Color(0xFFD6CDE4), glass = Color(0x73100C24), glassLine = Color(0x29FFFFFF),
            stars = 0.85f, fireflies = 1f, sunX = 0.6f, sunY = 0.53f, darkScene = true
        )
        GardenPhase.NIGHT -> GardenPalette(
            skyTop = Color(0xFF050410), skyMid = Color(0xFF100E2C), skyLow = Color(0xFF1F1A48),
            sun = Color(0xFFE6E1D2), sunGlow = Color(0x33C8C8F0),
            hillFar = Color(0xFF16132F), hillNear = Color(0xFF0F0D24), ground = Color(0xFF0B091A), soil = Color(0xFF070612),
            ink = Color(0xFFF1EEF8), inkSoft = Color(0xFFC2BCD8), glass = Color(0x80100E28), glassLine = Color(0x24FFFFFF),
            stars = 1f, fireflies = 0.9f, sunX = 0.8f, sunY = 0.075f, darkScene = true
        )
    }
}

/**
 * The garden's colours as the app's design tokens. Garden pages sit on the garden's soil, which is dark
 * in both themes, so the text is the soil's light ink. Every Sanctuary body and sheet already reads
 * [MM.colors], so providing this set restyles them without touching their code.
 */
fun gardenMMColors(p: GardenPalette): MMColors = MMColors(
    isDark = true,
    background = p.soil,
    surface = lerp(p.soil, Color.White, 0.07f),
    surfaceRaised = lerp(p.soil, Color.White, 0.12f),
    surfaceSunk = lerp(p.soil, Color.Black, 0.3f),
    canvas = p.soil,
    track = lerp(p.soil, Color.White, 0.2f),
    ink = GardenColors.SoilInk,
    inkSecondary = GardenColors.SoilInkSoft,
    inkMuted = lerp(GardenColors.SoilInkSoft, p.soil, 0.4f),
    inkFaint = lerp(GardenColors.SoilInkSoft, p.soil, 0.6f),
    onInk = p.soil,
    line = GardenColors.SoilLine,
    lineSoft = GardenColors.SoilGlass,
    lineFaint = lerp(p.soil, Color.White, 0.08f),
    accent = GardenColors.Gold,
    accentWash = lerp(p.soil, GardenColors.Gold, 0.22f),
    onAccent = GardenColors.OnGold,
    success = GardenColors.Leaf3,
    warning = GardenColors.GoldSoft,
    danger = GardenColors.BloomCore,
    dangerWash = lerp(p.soil, GardenColors.BloomCore, 0.22f),
    gold = GardenColors.Gold,
    goldWash = lerp(p.soil, GardenColors.Gold, 0.16f),
    goldInk = GardenColors.GoldSoft,
    speaker2 = GardenColors.Leaf1,
    speaker3 = GardenColors.GoldDeep,
    speaker4 = GardenColors.Leaf4,
    recording = GardenColors.BloomCore,
    scrim = Color.Black.copy(alpha = 0.55f)
)
