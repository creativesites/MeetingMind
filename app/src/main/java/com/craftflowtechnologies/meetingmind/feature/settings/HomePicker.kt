package com.craftflowtechnologies.meetingmind.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.ui.mm.HeroCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMCard
import com.craftflowtechnologies.meetingmind.ui.theme.HomeStyle
import com.craftflowtechnologies.meetingmind.ui.theme.HorizonColors
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/** The homes the picker lists, in order: the default first. Everyday and Focus are not offered. */
val HomePickerOrder: List<HomeStyle> = HomeStyle.SELECTABLE

/** "Everyday (default)", "Today", "Work"… */
fun homePickerLabel(style: HomeStyle): String =
    if (style == HomeStyle.DEFAULT_FOR_NEW_INSTALLS) style.label + " (default)" else style.label

/**
 * Settings → Look and home: pick which home opens. One row per home with a small preview, the current
 * one marked. Each row is a single 48 dp-plus target.
 */
@Composable
fun HomePicker(selected: HomeStyle, onSelect: (HomeStyle) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.testTag("home_picker"), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        // Only homes whose space is on (the Work and Learn homes need theirs).
        val spaces = com.craftflowtechnologies.meetingmind.core.identity.LocalAppIdentity.current.spaces
        val shownSelected = selected.effectiveFor(spaces)
        HomePickerOrder.filter { it.usableWith(spaces) }.forEach { style ->
            val on = style == shownSelected
            val row: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit = {
                Row(
                    Modifier.selectable(selected = on, role = Role.RadioButton, onClick = { onSelect(style) }).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HomeThumbnail(style)
                    Spacer(Modifier.width(MM.space.m))
                    Column(Modifier.weight(1f)) {
                        Text(homePickerLabel(style), style = MM.type.bodyStrong, color = MM.colors.ink)
                        Text(style.description, style = MM.type.secondary, color = MM.colors.inkSecondary, maxLines = 2)
                    }
                    if (on) {
                        Spacer(Modifier.width(MM.space.s))
                        Icon(Icons.Rounded.Check, "Selected", tint = MM.colors.accent, modifier = Modifier.size(MMSize.icon))
                    }
                }
            }
            val tag = Modifier.testTag("home_${style.name.lowercase()}")
            if (on) HeroCard(tag, contentPadding = MM.space.m, content = row) else MMCard(tag, contentPadding = MM.space.m, content = row)
        }
    }
}

private val ThumbWidth = 56.dp
private val ThumbHeight = 72.dp
private val Bar = 4.dp

/** A miniature of each home's shape, drawn with theme colours only. */
@Composable
private fun HomeThumbnail(style: HomeStyle) {
    val c = MM.colors
    Column(
        Modifier.size(ThumbWidth, ThumbHeight).clip(MM.radius.small).background(c.background).padding(MM.space.xs),
        verticalArrangement = Arrangement.spacedBy(MM.space.xs)
    ) {
        when (style) {
            HomeStyle.HORIZON -> {
                // A living sky with the sun, a hill below it, and the day's path of dots.
                Box(
                    Modifier.fillMaxWidth().height(40.dp)
                        .background(Brush.verticalGradient(listOf(HorizonColors.Work, HorizonColors.Sunny)), MM.radius.small)
                ) {
                    Box(Modifier.align(Alignment.TopEnd).padding(4.dp).size(6.dp).background(HorizonColors.NowSun, MM.radius.pill))
                    Box(
                        Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(16.dp)
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            .background(HorizonColors.DayHillBack)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) { repeat(3) { Dot() } }
                Line()
            }
            HomeStyle.EVERYDAY -> {
                Block(c.accentWash, 18.dp)
                Line(); Line(); Line()
            }
            HomeStyle.TODAY -> {
                Block(c.accent, 24.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) { repeat(3) { Dot() } }
                Line(); Line()
            }
            HomeStyle.PROFESSIONAL -> {
                Block(c.ink, 20.dp)
                Line(); Line(); Line()
            }
            HomeStyle.LEARNING -> {
                Block(c.accent, 20.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) { repeat(3) { Dot() } }
                Line(); Line()
            }
            HomeStyle.PERSONAL -> {
                // A garden: a soft sky over a green bed, then the question and a row of tiles.
                Box(Modifier.fillMaxWidth().height(22.dp).background(c.accentWash, MM.radius.small)) {
                    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(7.dp).background(com.craftflowtechnologies.meetingmind.ui.theme.GardenColors.Leaf1.copy(alpha = 0.6f), MM.radius.small))
                }
                Block(com.craftflowtechnologies.meetingmind.ui.theme.GardenColors.Gold, 8.dp)
                Line()
            }
            HomeStyle.CALM -> {
                Row(horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) { repeat(3) { Dot() } }
                Block(c.surface, 14.dp)
                Line(); Line()
            }
            HomeStyle.PERSONAL -> {
                Block(c.accentWash, 16.dp)
                Line(); Line()
                Row(horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) { repeat(2) { Dot() } }
            }
            HomeStyle.FOCUS -> {
                Block(c.surface, 16.dp)
                Box(Modifier.align(Alignment.CenterHorizontally).size(20.dp).background(c.accent, MM.radius.pill))
            }
        }
    }
}

@Composable
private fun Block(color: androidx.compose.ui.graphics.Color, height: androidx.compose.ui.unit.Dp) {
    Box(Modifier.fillMaxWidth().height(height).background(color, MM.radius.small))
}

@Composable
private fun Line() {
    Box(Modifier.fillMaxWidth().height(Bar).background(MM.colors.line, MM.radius.pill))
}

@Composable
private fun Dot() {
    Box(Modifier.size(10.dp).background(MM.colors.accentWash, MM.radius.pill))
}
