package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * The paywall's painted world (design/paywall): a dusk sky over the person's own skyline, the lit windows, and the
 * offer's accent. Artwork colours, the same in both themes: the sheet under the sky uses the theme's own surfaces.
 */
object PaywallColors {
    // The sky, top to horizon.
    val SkyTop = Color(0xFF121A46)
    val SkyMid = Color(0xFF2B2F78)
    val SkyDusk = Color(0xFF6A4C9C)
    val SkyGlow = Color(0xFFD98A8F)
    val Horizon = Color(0xFFF3B98C)
    // Sunrise, after a purchase.
    val DawnTop = Color(0xFF5B7CFA)
    val DawnMid = Color(0xFF9C8CF0)
    val DawnLow = Color(0xFFF7B58C)
    val Sun = Color(0xFFFFD58A)
    val SunCore = Color(0xFFFFF4D6)

    // The towers: one per recording kept.
    val Tower = Color(0xFF262B6A)
    val TowerLit = Color(0xFF3B3F96)
    val TowerBase = Color(0xFF1A1F52)
    val Window = Color(0xFFFFE2A0)
    val Beacon = Color(0xFFFFE6A8)

    /** Text and icons on the sky: deep enough for white everywhere text sits. */
    val OnSky = Color(0xFFFFFFFF)
    val OnSkySoft = Color(0xFFECE9FF)
    val SkyGlass = Color(0x24FFFFFF)

    // The offer.
    val Accent = Color(0xFF4F46E5)
    val AccentDeep = Color(0xFF7C3AED)
    val AccentInk = Color(0xFF4338CA)
    val AccentSoft = Color(0xFFEEF0FF)
    val Save = Color(0xFF0E7A4E)
    val SaveSoft = Color(0xFFE8F7EF)
    val Warm = Color(0xFFB4530A)
    val WarmSoft = Color(0xFFFFF1E6)
    val Scrim = Color(0x8C0A0E28)
}
