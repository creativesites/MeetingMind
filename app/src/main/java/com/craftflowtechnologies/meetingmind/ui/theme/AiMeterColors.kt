package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Fixed colours for the AI time meter bars ("Your AI time", Glow). Fixed on purpose: a bar's colour
 * says how much is left, so it must not drift with the accent. Text on them still uses [MM.colors].
 */
object AiMeterColors {
    /** More than half left. */
    val comfortable = Color(0xFF1F9AB5)
    /** Between a fifth and a half left. */
    val low = Color(0xFFE08A12)
    /** Under a fifth left. */
    val nearlyOut = Color(0xFFE0503C)
    /** A paid plan: hours. */
    val pro = Color(0xFF6F6FE8)
    /** Asks, summaries and other AI actions (the Thinking meter, Pro). */
    val actions = Color(0xFF6F6FE8)
    /** On-phone work, marked Free. */
    val onPhone = Color(0xFF15803D)
}
