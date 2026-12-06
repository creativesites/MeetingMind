package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Personal's journal: a cloth-bound book on a desk. The book and its paper are objects, so they keep
 * their colours in both themes; only the desk and the lamp change (linen by day, walnut at night).
 */
/** The journal's everyday screens (home, page, book, ask, helpers), light and dark. */
@Immutable
data class JournalUi(
    val desk: Color, val card: Color, val paper: Color, val paperInk: Color, val paperInkSoft: Color, val paperRule: Color,
    val ink: Color, val inkSoft: Color, val line: Color, val accent: Color, val onAccent: Color, val accentSoft: Color,
    val chip: Color, val gold: Color, val onGold: Color, val danger: Color, val isDark: Boolean
)

@Immutable
data class JournalDesk(val top: Color, val bottom: Color, val lamp: Color, val mote: Color, val ink: Color, val inkSoft: Color, val line: Color)

object JournalColors {
    // The cloth cover, sage, with its gold-blocked title.
    val CoverTop = Color(0xFF3C7059)
    val CoverBottom = Color(0xFF24493A)
    val CoverInside = Color(0xFFEFE6D2)
    val CoverGold = Color(0xFFD9B66A)
    val Band = Color(0xFF1B2F26)
    val Ribbon = Color(0xFFB5643F)

    // The paper and what is written on it.
    val Paper = Color(0xFFFBF7EE)
    val PaperEdge = Color(0xFFEDE4D0)
    val PaperShade = Color(0x2E5A4630)
    val Rule = Color(0xFFDCE3EE)
    val Margin = Color(0xFFE8B4B0)
    val Ink = Color(0xFF26283A)
    val InkSoft = Color(0xFF5F5A50)
    /** Fresh ink, before it dries to [Ink]. */
    val InkWet = Color(0xFF6E7FC0)
    val Pencil = Color(0xFF6B6458)
    /** Zuri's margin notes: indigo ink. */
    val Indigo = Color(0xFF4A4FA8)
    val Washi = Color(0xB3F2D7A7)
    val Seal = Color(0xFFC9A24E)
    val SealInk = Color(0xFF5A3F0E)
    val PhotoBack = Color(0xFFFFFFFF)

    fun desk(dark: Boolean): JournalDesk = if (dark) JournalDesk(
        top = Color(0xFF2B1F18), bottom = Color(0xFF17110C), lamp = Color(0x59F5C86B), mote = Color(0xFFF7E3B5),
        ink = Color(0xFFF4ECE0), inkSoft = Color(0xFFCDBFAE), line = Color(0x33FFFFFF)
    ) else JournalDesk(
        top = Color(0xFFF1EBE1), bottom = Color(0xFFE3D9CA), lamp = Color(0x66FFE6B0), mote = Color(0xFFFFF6DE),
        ink = Color(0xFF2A2420), inkSoft = Color(0xFF5E544A), line = Color(0x262A2420)
    )

    fun ui(dark: Boolean): JournalUi = if (dark) JournalUi(
        desk = Color(0xFF1A1813), card = Color(0xFF25221B), paper = Color(0xFF2B2720), paperInk = Color(0xFFF1ECE2),
        paperInkSoft = Color(0xFFB9AFA0), paperRule = Color(0x1FF1ECE2), ink = Color(0xFFF1ECE2), inkSoft = Color(0xFFB9AFA0),
        line = Color(0x1FF1ECE2), accent = Color(0xFFC9C3F2), onAccent = Color(0xFF1C1A3A), accentSoft = Color(0x2EC9C3F2),
        chip = Color(0xFF332F27), gold = Color(0xFFF5C86B), onGold = Color(0xFF2A1F0E), danger = Color(0xFFE79A8C), isDark = true
    ) else JournalUi(
        desk = Color(0xFFF4EDE0), card = Color(0xFFFFFFFF), paper = Color(0xFFFBF7EE), paperInk = Color(0xFF211D18),
        paperInkSoft = Color(0xFF6B6256), paperRule = Color(0x2B465A82), ink = Color(0xFF211D18), inkSoft = Color(0xFF6B6256),
        line = Color(0x17211D18), accent = Color(0xFF4A4FA8), onAccent = Color(0xFFFFFFFF), accentSoft = Color(0x214A4FA8),
        chip = Color(0xFFEFE7D8), gold = Color(0xFFF5C86B), onGold = Color(0xFF2A1F0E), danger = Color(0xFFB4473A), isDark = false
    )

    /** Mood ink: the dot on the calendar, the bar in the year, the circle on a page. Keyed by mood name. */
    fun moodInk(mood: String?, dark: Boolean): Color = when (mood) {
        "HEAVY" -> if (dark) Color(0xFF8FA0D6) else Color(0xFF51618F)
        "TIRED" -> if (dark) Color(0xFFC1B3E6) else Color(0xFF8C7DB5)
        "OKAY" -> if (dark) Color(0xFFE6C77A) else Color(0xFFB88E2E)
        "LIGHT" -> if (dark) Color(0xFF93D1A5) else Color(0xFF4E9467)
        else -> if (dark) Color(0x66F1ECE2) else Color(0x66211D18)
    }
}
