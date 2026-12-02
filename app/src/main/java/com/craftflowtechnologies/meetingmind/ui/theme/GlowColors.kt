package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The liquid colours of Glow, the AI time orb (design/ai-meter/Orb.dc.html). Fixed on purpose: the orb is
 * a light, so it keeps its colour in light and dark. Only the glass base and the ink change with the theme.
 */
object GlowColors {
    /** A two-stop liquid: [top] at the surface, [bottom] in the depths. */
    class Liquid(val top: Color, val bottom: Color)

    /** Plenty left: teal. */
    val teal = Liquid(Color(0xFF7FE0EE), Color(0xFF1F9AB5))
    /** Getting low: amber. */
    val amber = Liquid(Color(0xFFFFD27A), Color(0xFFE08A12))
    /** Nearly out: coral. */
    val coral = Liquid(Color(0xFFFFA48F), Color(0xFFE0503C))
    /** A paid plan: indigo-violet. */
    val indigo = Liquid(Color(0xFF9AA4FF), Color(0xFF5B5BD6))
    /** Closed testing: gold. */
    val gold = Liquid(Color(0xFFF6D365), Color(0xFFE8A33A))

    val glassLight = Color(0xFFEEF0F8)
    val glassDark = Color(0xFF1A2140)
    val rimLight = Color(0x1A1E1B2E)
    val rimDark = Color(0x38FFFFFF)
    val ringLight = Color(0xFFC9C5BA)
    val ringDark = Color(0xFF4A5580)
    val inkOnLiquid = Color(0xFFFFFFFF)
    val inkLight = Color(0xFF1E1B2E)
    val inkDark = Color(0xFFF4F5FA)
    val inkEmptyLight = Color(0xFF5B5B66)
    val inkEmptyDark = Color(0xFFA9B0C8)
    val bubble = Color(0xFFFFFFFF)
}
