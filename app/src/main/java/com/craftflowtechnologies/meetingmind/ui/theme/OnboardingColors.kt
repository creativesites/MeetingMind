package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * One space's look on the onboarding tiles: its own colour (the tile border, the check, the dot on its
 * pill), the tile's wash, and the few colours of its small drawing. Onboarding is always light, so
 * these are light-only. Every [ink] passes 4.5:1 on white.
 */
data class SpaceArtPalette(
    val ink: Color,
    val wash: Color,
    val soft: Color,
    val paper: Color,
    val accent: Color,
    val deep: Color
)

object OnboardingColors {
    /** Work: a calendar card with two ticked rows. */
    val Work = SpaceArtPalette(
        ink = Color(0xFF3E63DD), wash = Color(0xFFE8EEFC), soft = Color(0xFFC9D4F6),
        paper = Color(0xFFFFFFFF), accent = Color(0xFF3E63DD), deep = Color(0xFF2F4FB8)
    )
    /** Learning: an open notebook with a rising curve. */
    val Learning = SpaceArtPalette(
        ink = Color(0xFF0B7A6F), wash = Color(0xFFE2F4F1), soft = Color(0xFF9ED3CB),
        paper = Color(0xFFFFFFFF), accent = Color(0xFFF4FBF9), deep = Color(0xFF0B7A6F)
    )
    /** Faith: a sun over two lavender hills (the Faith home's sky, small). */
    val Faith = SpaceArtPalette(
        ink = Color(0xFFB0521F), wash = Color(0xFFFBEEDD), soft = Color(0xFFB9A7E6),
        paper = Color(0xFFF6B654), accent = Color(0xFFF6B654), deep = Color(0xFF8F7BD0)
    )
    /** Personal: a sprout in a clay pot (the garden, small). */
    val Personal = SpaceArtPalette(
        ink = Color(0xFF4E8A3E), wash = Color(0xFFE7F2E2), soft = Color(0xFF7DB863),
        paper = Color(0xFFC98B5E), accent = Color(0xFFE8B04A), deep = Color(0xFF4E8A3E)
    )

    /** The warm spark that stands for the person's audio on the setup step, and the example's Kept sparkles. */
    val Spark = Color(0xFFF6B654)

    /** The example's speakers after the first (who takes the accent). Both pass 4.5:1 on white. */
    val SpeakerTwo = Color(0xFF0B7A6F)
    val SpeakerThree = Color(0xFFB0521F)

    /** A colour with its hue taken out, for a space that's turned off. */
    fun muted(color: Color): Color {
        val l = 0.299f * color.red + 0.587f * color.green + 0.114f * color.blue
        val g = l + (1f - l) * 0.35f
        return Color(red = g, green = g, blue = g, alpha = color.alpha)
    }
}
