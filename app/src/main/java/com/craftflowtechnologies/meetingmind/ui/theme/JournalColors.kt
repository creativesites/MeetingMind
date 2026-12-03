package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Personal's journal: a cloth-bound book on a desk. The book and its paper are objects, so they keep
 * their colours in both themes; only the desk and the lamp change (linen by day, walnut at night).
 */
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
}
