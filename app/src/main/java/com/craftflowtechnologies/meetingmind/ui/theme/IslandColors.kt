package com.craftflowtechnologies.meetingmind.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The colours inside a circle: the ground and the cards of its island (design/circles-world-v4). Each kind of circle
 * has its own, so chat, updates, home and their sheets belong to the world above them.
 */
@Immutable
data class IslandColors(val palette: MMColors, val key: Color, val onKey: Color, val mine: Color, val onMine: Color)

/** Non-null inside a circle: the main button and my own chat bubbles take the island's warm colour. */
val LocalIslandColors = staticCompositionLocalOf<IslandColors?> { null }

private val GOLD = Color(0xFFFFCB52)
private val ON_GOLD = Color(0xFF2A1A04)

private fun island(
    dark: Boolean, ground: Long, ground2: Long, card: Long, raised: Long, ink: Long, soft: Long, chip: Long, accent: Long
): MMColors {
    val base = if (dark) GraphiteColors else PaperColors
    val i = Color(ink)
    val a = Color(accent)
    return base.copy(
        background = Color(ground), surface = Color(card), surfaceRaised = Color(raised), surfaceSunk = Color(chip),
        canvas = Color(ground2), track = Color(chip),
        ink = i, inkSecondary = Color(soft), inkMuted = Color(soft), inkFaint = Color(soft).copy(alpha = .45f), onInk = Color(ground),
        line = i.copy(alpha = .14f), lineSoft = i.copy(alpha = .10f), lineFaint = i.copy(alpha = .06f),
        accent = a, accentWash = a.copy(alpha = .16f), onAccent = if (dark) ON_GOLD else Color.White
    )
}

/** The island colours for a circle's [space] ("faith", "work", "learning", "general"). Faith is its own dusk by day too. */
fun islandColors(space: String, dark: Boolean): IslandColors {
    val palette = when {
        space == "faith" -> island(true, 0xFF2C2150, 0xFF1D1539, 0xFF3D3169, 0xFF4A3C7C, 0xFFFDF6FF, 0xFFCFC3EC, 0xFF54468A, 0xFFFFC36A)
            .copy(gold = GOLD, goldWash = GOLD.copy(alpha = .16f), goldInk = Color(0xFFFFD98A))
        dark -> island(true, 0xFF1D2D2C, 0xFF142120, 0xFF2B403D, 0xFF34504B, 0xFFF2FBF4, 0xFFB5CBC0, 0xFF3C5650, 0xFFFFD15C)
        space == "work" -> island(false, 0xFFBFE2E6, 0xFF9FD0D8, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF0F2C3A, 0xFF3F5A66, 0xFFDFEFF2, 0xFF0F5F80)
        space == "general" -> island(false, 0xFFFFD7A1, 0xFFF9BF7F, 0xFFFFFAF2, 0xFFFFFFFF, 0xFF3A1F10, 0xFF6E4F38, 0xFFFFE9CB, 0xFFA8391B)
        else -> island(false, 0xFFCFE8A6, 0xFFB7D987, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF1D2B16, 0xFF455638, 0xFFE9F2D8, 0xFF2358B8)
    }
    return IslandColors(palette, key = GOLD, onKey = ON_GOLD, mine = Color(0xFFFFD15C), onMine = ON_GOLD)
}

/** Everything in [content] wears the island's colours, Material components too. */
@Composable
fun IslandTheme(space: String, content: @Composable () -> Unit) {
    val island = islandColors(space, MM.colors.isDark)
    CompositionLocalProvider(LocalMMColors provides island.palette, LocalIslandColors provides island) {
        MaterialTheme(colorScheme = materialSchemeFor(island.palette), typography = MaterialTheme.typography, content = content)
    }
}
