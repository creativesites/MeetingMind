package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Work vertical colours that are content rather than theme roles (docs/DESIGN_SYSTEM.md §2).
 * Theme roles (ink, surface, accent, ...) still come from `MM.colors`; the fixed Briefing gradient
 * is in [Briefing]. Literal colours live here only, because `ColorLiteralGuardTest` allows `ui/theme`.
 */
object WorkPalette {
    /**
     * Eight stable project colours as (light, dark) pairs. The dark value is lifted so a colour bar
     * stays visible on Midnight Graphite. Picked by `projectColor(id, dark)` in core/ui/work.
     */
    val Projects: List<Pair<Color, Color>> = listOf(
        Color(0xFF5B5BD6) to Color(0xFF9B9CF6), // Indigo
        Color(0xFF0E7490) to Color(0xFF5CC8DD), // Ocean
        Color(0xFF15803D) to Color(0xFF5FD08A), // Forest
        Color(0xFF996515) to Color(0xFFE0B25A), // Gold
        Color(0xFFBE185D) to Color(0xFFF27AAE), // Rose
        Color(0xFF7C3AED) to Color(0xFFC39AF0), // Violet
        Color(0xFF0F766E) to Color(0xFF4FD1A5), // Teal
        Color(0xFF3F3F46) to Color(0xFFC9CDD6)  // Graphite
    )

    /**
     * Meeting blocks on the day ribbon when they sit on a dark surface (the Briefing card, or any
     * dark theme). Fixed, so white text on them keeps its contrast whatever accent is chosen.
     */
    val BlockStart: Color = Color(0xFF6E6EF0)
    val BlockEnd: Color = Color(0xFF4F46E5)
}

/** One Byte's look: its background, the soft glow behind its artwork, and its bars and accents. */
data class ByteTone(val background: Color, val glow: Color, val accent: Color)

/**
 * The Work home skyline and Bytes (design/work-agents/WorkHome.dc.html, Bytes.dc.html). Fixed colours: the
 * night sky is the same in light and dark, so the skyline reads as one picture on both themes.
 */
object WorkSkyPalette {
    val SkyTop = Color(0xFF0B0B22)
    val SkyMid = Color(0xFF1E1B4B)
    val SkyBottom = Color(0xFF3B2F7A)
    val Star = Color(0xFFFFFFFF)
    val Ground = Color(0xFF2A245E)
    val GroundLabel = Color(0xFFC7C7F0)
    val WindowLit = Color(0xFFFDE68A)
    val WindowDim = Color(0xFF3B3B6E)
    /** On-track towers: cool indigo. */
    val CoolFront = Color(0xFF2B2A63)
    val CoolSide = Color(0xFF1C1B47)
    val CoolTop = Color(0xFF4744A0)
    /** Drifting and at-risk towers: warm and greyed. */
    val WarmFront = Color(0xFF3A3354)
    val WarmSide = Color(0xFF27223D)
    val WarmTop = Color(0xFF5B527E)
    val Cloud = Color(0xFF64648C)
    val Rain = Color(0xFFA5B4FC)
    val SunCore = Color(0xFFFFE2A8)
    val SunMid = Color(0xFFF5B84B)
    val SunEdge = Color(0xFFD98E1F)
    val SunGlow = Color(0x66F5B84B)
    /** The dark ink on a white Byte button. */
    val ActionInk = Color(0xFF111127)

    val Commitment = ByteTone(Color(0xFF831843), Color(0xFFEC4899), Color(0xFFFBCFE8))
    val Risk = ByteTone(Color(0xFF4C1D95), Color(0xFFA855F7), Color(0xFFDDD6FE))
    val Drifting = ByteTone(Color(0xFF7C2D12), Color(0xFFF97316), Color(0xFFFDBA74))
    val Decision = ByteTone(Color(0xFF1E1B4B), Color(0xFF6366F1), Color(0xFFA5B4FC))
    val Unblocked = ByteTone(Color(0xFF064E3B), Color(0xFF10B981), Color(0xFF6EE7B7))
    val Focus = ByteTone(Color(0xFF0C4A6E), Color(0xFF0EA5E9), Color(0xFF7DD3FC))
}

/** Shapes used by the Work components. Radii the design system does not name are defined here. */
object WorkShape {
    /** The Briefing card (Work "Your day" and Pulse hero). */
    val brief = RoundedCornerShape(26.dp)
    /** The sky hero. */
    val sky = RoundedCornerShape(30.dp)
    /** A meeting block on the day ribbon. */
    val block = RoundedCornerShape(9.dp)
}
