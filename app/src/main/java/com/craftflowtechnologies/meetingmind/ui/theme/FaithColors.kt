package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.Color

/** Faith's hour: the sky over the hills follows it. */
enum class FaithPhase {
    DAWN, DAY, DUSK, NIGHT;

    companion object {
        fun of(hour: Int): FaithPhase = when (hour) {
            in 5..8 -> DAWN
            in 9..16 -> DAY
            in 17..19 -> DUSK
            else -> NIGHT
        }
    }
}

/**
 * The Faith home's sky: sunrise over lavender hills by day, stars and a moon by night. The light
 * theme never paints a dark sky (its night is pastel periwinkle with ink-blue stars).
 */
data class FaithSkyPalette(
    val top: Color,
    val mid: Color,
    val low: Color,
    /** Where the sun or moon sits, as fractions of the scene. */
    val orbX: Float,
    val orbY: Float,
    val sun: Boolean,
    val sunDisc: Color,
    val sunGlow: Color,
    val ray: Color,
    val rayAlpha: Float,
    val moon: Color,
    val moonCut: Color,
    val stars: Boolean,
    val star: Color,
    val cloud: Color,
    val cloudAlpha: Float,
    val birds: Boolean,
    val bird: Color,
    val mote: Color,
    val hillFar: Color,
    val hillMid: Color,
    val hillNear: Color,
    val lampStem: Color,
    val lampGlow: Color,
    val lampCore: Color,
    val lampRing: Color,
    val ink: Color,
    val inkSoft: Color,
    val glass: Color,
    val glassLine: Color
)

/** The Faith space's own fixed colours: the sky, its tiles, candles and faces. */
object FaithColors {
    private val LampGlow = Color(0xFFFFE39A)
    private val LampCore = Color(0xFFFFD36B)
    private val White = Color(0xFFFFFFFF)

    fun sky(phase: FaithPhase, dark: Boolean): FaithSkyPalette = if (dark) darkSky(phase) else lightSky(phase)

    private fun lightSky(phase: FaithPhase): FaithSkyPalette = when (phase) {
        FaithPhase.DAWN -> base(
            top = Color(0xFFF3D9CF), mid = Color(0xFFF6E3D3), low = Color(0xFFE2D6F0), orbX = 0.80f, orbY = 0.27f,
            hills = Triple(Color(0xFFD6C9EE), Color(0xFFC4B6E6), Color(0xFFB3A4DD)),
            ink = Color(0xFF2A2140), inkSoft = Color(0xFF55456A), birds = true
        )
        FaithPhase.DAY -> base(
            top = Color(0xFFD9E6F5), mid = Color(0xFFE9E6F6), low = Color(0xFFE4DCF2), orbX = 0.80f, orbY = 0.20f,
            hills = Triple(Color(0xFFD3CBEE), Color(0xFFC2B7E7), Color(0xFFB2A6DF)),
            ink = Color(0xFF232036), inkSoft = Color(0xFF4C4766), birds = true
        )
        FaithPhase.DUSK -> base(
            top = Color(0xFFF0CDD3), mid = Color(0xFFF5DCCB), low = Color(0xFFE2D1EC), orbX = 0.78f, orbY = 0.38f,
            hills = Triple(Color(0xFFCDB9E4), Color(0xFFB9A5DA), Color(0xFFA893CF)),
            ink = Color(0xFF2E1F3A), inkSoft = Color(0xFF5A4462), birds = false, sunDisc = Color(0xFFFFE2B0), sunGlow = Color(0xFFF9C98F)
        )
        FaithPhase.NIGHT -> base(
            top = Color(0xFFD5D8F1), mid = Color(0xFFE0DCF2), low = Color(0xFFDAD1EE), orbX = 0.76f, orbY = 0.42f,
            hills = Triple(Color(0xFFC7BDE6), Color(0xFFB6AADD), Color(0xFFA79BD5)),
            ink = Color(0xFF25213D), inkSoft = Color(0xFF4F4870), birds = false
        ).copy(sun = false, moon = Color(0xFFF7EBCB), moonCut = Color(0xFFD5D8F1), stars = true, star = Color(0xFF6F6AB8), rayAlpha = 0f, cloudAlpha = 0.35f)
    }

    private fun darkSky(phase: FaithPhase): FaithSkyPalette = when (phase) {
        FaithPhase.DAWN, FaithPhase.DAY -> base(
            top = Color(0xFF141A33), mid = Color(0xFF2A2350), low = Color(0xFF55406E), orbX = 0.80f, orbY = 0.36f,
            hills = Triple(Color(0xFF3A2F63), Color(0xFF30285A), Color(0xFF26204B)),
            ink = Color(0xFFF0F3F8), inkSoft = Color(0xFFCFC8EE), birds = false, sunDisc = Color(0xFFFFE3A3), sunGlow = Color(0xFFE9A86A)
        ).copy(stars = true, star = White, rayAlpha = 0.25f, cloud = Color(0xFF8B80B8), cloudAlpha = 0.25f, lampStem = Color(0xFF8A7DB8), glass = Color(0x1FFFFFFF), glassLine = Color(0x29FFFFFF))
        FaithPhase.DUSK -> base(
            top = Color(0xFF1A1636), mid = Color(0xFF3A2550), low = Color(0xFF63395F), orbX = 0.78f, orbY = 0.40f,
            hills = Triple(Color(0xFF3B2A5C), Color(0xFF2F2350), Color(0xFF251C45)),
            ink = Color(0xFFF0F3F8), inkSoft = Color(0xFFD9C8E6), birds = false, sunDisc = Color(0xFFFFC98F), sunGlow = Color(0xFFD9805E)
        ).copy(stars = true, star = White, rayAlpha = 0.2f, cloud = Color(0xFF9A7FA6), cloudAlpha = 0.25f, lampStem = Color(0xFF8A7DB8), glass = Color(0x1FFFFFFF), glassLine = Color(0x29FFFFFF))
        FaithPhase.NIGHT -> base(
            top = Color(0xFF0E1226), mid = Color(0xFF1A1840), low = Color(0xFF2F275C), orbX = 0.76f, orbY = 0.42f,
            hills = Triple(Color(0xFF2E2655), Color(0xFF251F49), Color(0xFF1C1839)),
            ink = Color(0xFFF0F3F8), inkSoft = Color(0xFFC9C2EA), birds = false
        ).copy(
            sun = false, moon = Color(0xFFF4E7C9), moonCut = Color(0xFF1E1B45), stars = true, star = White, rayAlpha = 0f,
            cloud = Color(0xFF6E66A0), cloudAlpha = 0.2f, lampStem = Color(0xFF8A7DB8), glass = Color(0x1FFFFFFF), glassLine = Color(0x29FFFFFF)
        )
    }

    private fun base(
        top: Color, mid: Color, low: Color, orbX: Float, orbY: Float,
        hills: Triple<Color, Color, Color>, ink: Color, inkSoft: Color, birds: Boolean,
        sunDisc: Color = Color(0xFFFFF3D1), sunGlow: Color = Color(0xFFFFE3A3)
    ) = FaithSkyPalette(
        top = top, mid = mid, low = low, orbX = orbX, orbY = orbY,
        sun = true, sunDisc = sunDisc, sunGlow = sunGlow, ray = Color(0xFFFFF4D6), rayAlpha = 0.5f,
        moon = Color(0xFFF4E7C9), moonCut = top, stars = false, star = White,
        cloud = White, cloudAlpha = 0.55f, birds = birds, bird = Color(0xFF6E5B86), mote = Color(0xFFFFF8E1),
        hillFar = hills.first, hillMid = hills.second, hillNear = hills.third,
        lampStem = Color(0xFF6E5B86), lampGlow = LampGlow, lampCore = LampCore, lampRing = Color(0xFFB7791F),
        ink = ink, inkSoft = inkSoft, glass = Color(0x8CFFFFFF), glassLine = Color(0x66FFFFFF)
    )

    /** A painted tile: its wash (two stops), its small label, title and line. */
    data class Tile(val from: Color, val to: Color, val label: Color, val title: Color, val line: Color, val art: Color, val artSoft: Color)

    fun devotionalTile(dark: Boolean) = if (dark)
        Tile(Color(0xFF2C2316), Color(0xFF3B2D17), Color(0xFFF0CD87), Color(0xFFF7F0E2), Color(0xFFD9C49A), Color(0xFFF6C65B), Color(0xFF5A4520))
    else Tile(Color(0xFFFCF3E1), Color(0xFFF6E2BE), Color(0xFF7A4E0F), Color(0xFF231A0C), Color(0xFF6B4A1C), Color(0xFFFFE7A6), Color(0xFFEBD3A6))

    fun prayTile(dark: Boolean) = if (dark)
        Tile(Color(0xFF2B2052), Color(0xFF3D2C6A), Color(0xFFD9CCF5), Color(0xFFFFFFFF), Color(0xFFD9CCF5), Color(0xFFF4E7C9), Color(0xFF34275F))
    else Tile(Color(0xFF3D2C5E), Color(0xFF5B4388), Color(0xFFDCD0F7), Color(0xFFFFFFFF), Color(0xFFDCD0F7), Color(0xFFF4E7C9), Color(0xFF4A3672))

    fun circlesTile(dark: Boolean) = if (dark)
        Tile(Color(0xFF15281E), Color(0xFF1E3A2B), Color(0xFF9FE0BE), Color(0xFFF0F3F8), Color(0xFFB9DCC8), Color(0xFF9FE0BE), Color(0xFF2C5A41))
    else Tile(Color(0xFFE6F1E9), Color(0xFFD3E7DA), Color(0xFF2F6B47), Color(0xFF14241A), Color(0xFF2F6B47), Color(0xFF6DBA88), Color(0xFFB7D9C2))

    /** The quiet wash behind a prayer: lavender into warm paper. */
    fun prayerWash(dark: Boolean): Pair<Color, Color> = if (dark) Color(0xFF231D3D) to Color(0xFF2A2236) else Color(0xFFEFE8F8) to Color(0xFFF8F0E1)
    fun prayerInk(dark: Boolean): Color = if (dark) Color(0xFFF4EEDC) else Color(0xFF2A2140)
    fun prayerInkSoft(dark: Boolean): Color = if (dark) Color(0xFFC9C2EA) else Color(0xFF55456A)

    /** A candle: wax lit and unlit, its flame, the flame's heart and its glow. */
    data class Candle(val wax: Color, val waxUnlit: Color, val wick: Color, val flame: Color, val heart: Color, val glow: Color, val shelf: Color)

    fun candle(dark: Boolean) = if (dark)
        Candle(Color(0xFFF4E7C9), Color(0xFF4A4560), Color(0xFFB9A98A), Color(0xFFF2A93B), Color(0xFFFFF3D6), Color(0xFFFFD98A), Color(0xFF4A3F2A))
    else Candle(Color(0xFFF4E7C9), Color(0xFFE5DECF), Color(0xFF6B5A3C), Color(0xFFF2A93B), Color(0xFFFFF3D6), Color(0xFFFFD98A), Color(0xFFD9CBB0))

    /** Faces: a soft fill and its readable initials, in turn. */
    fun face(index: Int, dark: Boolean): Pair<Color, Color> {
        val light = listOf(
            Color(0xFFFDE7A8) to Color(0xFF7A4E0F), Color(0xFFD8D8FA) to Color(0xFF3A3AA8), Color(0xFFF9D3DE) to Color(0xFF8A2E4A),
            Color(0xFFCFEBDD) to Color(0xFF1F6B47), Color(0xFFFCE3C2) to Color(0xFF7A4E0F)
        )
        val night = listOf(
            Color(0xFF5A4220) to Color(0xFFF0CD87), Color(0xFF2E2E6A) to Color(0xFFC9C9FB), Color(0xFF4A2430) to Color(0xFFF5B7C9),
            Color(0xFF1D3A2C) to Color(0xFF9FE0BE), Color(0xFF4A3418) to Color(0xFFF0CD87)
        )
        val list = if (dark) night else light
        return list[((index % list.size) + list.size) % list.size]
    }

    /** The reading plan's stones: read, missed, today and still to come. */
    data class Stones(val read: Color, val missed: Color, val ahead: Color, val path: Color, val pathRead: Color)

    fun stones(dark: Boolean) = if (dark)
        Stones(Color(0xFFE0B25A), Color(0xFF6B5A3C), Color(0xFF2A3749), Color(0xFF202C3C), Color(0xFF7A6235))
    else Stones(Color(0xFFB7791F), Color(0xFFE8D5B0), Color(0xFFE5E5E3), Color(0xFFEDEDEB), Color(0xFFE8C98F))

    /** The plan's path card: dawn sky over the hill the path climbs. */
    fun pathSky(dark: Boolean): Triple<Color, Color, Color> = if (dark)
        Triple(Color(0xFF1E1936), Color(0xFF2B2350), Color(0xFF3A2F63))
    else Triple(Color(0xFFF3E3D6), Color(0xFFE7DDF2), Color(0xFFCFC3EA))

    /** The Bible home's Continue card: deep indigo by night, a dawn sky by day. */
    data class BibleHero(val from: Color, val to: Color, val overline: Color, val title: Color, val line: Color, val button: Color, val buttonInk: Color)

    fun bibleHero(dark: Boolean) = if (dark)
        BibleHero(Color(0xFF3A3370), Color(0xFF1F1B2D), Color(0xFFE7B35A), Color(0xFFFBF6EC), Color(0xCCFBF6EC), Color(0xFFE7B35A), Color(0xFF1F1B2D))
    else BibleHero(Color(0xFFF6E3D3), Color(0xFFE2D6F0), Color(0xFF7A4E0F), Color(0xFF2A2140), Color(0xFF55456A), Color(0xFF5B5BD6), Color(0xFFFFFFFF))
}
