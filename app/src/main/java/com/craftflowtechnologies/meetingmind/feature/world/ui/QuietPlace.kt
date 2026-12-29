package com.craftflowtechnologies.meetingmind.feature.world.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.feature.world.scene.Pin
import com.craftflowtechnologies.meetingmind.feature.world.scene.places.GardenStop
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.QuietPaper

/** The place's name, over the sky. */
@Composable
internal fun PaperHeading(title: String?, line: String) {
    if (title == null) return
    val soft = Shadow(QuietPaper.skyShade, blurRadius = 18f)
    Column(Modifier.statusBarsPadding().padding(start = 24.dp, end = 24.dp, top = 66.dp)) {
        Text(
            title, color = QuietPaper.sky, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 30.sp,
            letterSpacing = (-.6).sp, style = TextStyle(shadow = soft), modifier = Modifier.semantics { heading() }
        )
        if (line.isNotBlank()) Text(line, color = QuietPaper.sky, fontFamily = InterFamily, fontSize = 13.sp, style = TextStyle(shadow = soft))
    }
}

/** Names pinned over things: each stands on a short stem whose dot touches the thing itself. */
@Composable
internal fun WorldPins(pins: List<Pin>, bottom: Int, onPin: (String) -> Unit) {
    val density = LocalDensity.current
    val top = with(density) { 150.dp.roundToPx() }
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = { pins.forEach { pin -> key(pin.id) { Tag(pin, onPin) } } }
    ) { measurables, constraints ->
        val placed = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            val taken = ArrayList<IntArray>()
            val dot = 3.dp.roundToPx()
            placed.forEachIndexed { i, tag ->
                val pin = pins.getOrNull(i) ?: return@forEachIndexed
                if (pin.x < 0 || pin.x > constraints.maxWidth) return@forEachIndexed
                val x = (pin.x - tag.width / 2).coerceIn(0, maxOf(0, constraints.maxWidth - tag.width))
                val y = pin.y - tag.height + dot
                // Nothing behind the card or the title, and no name on top of another.
                if (y < top || pin.y > bottom) return@forEachIndexed
                val box = intArrayOf(x, y, x + tag.width, y + tag.height - 14.dp.roundToPx())
                if (taken.any { box[0] < it[2] && it[0] < box[2] && box[1] < it[3] && it[1] < box[3] }) return@forEachIndexed
                taken.add(box)
                tag.place(x, y)
            }
        }
    }
}

@Composable
private fun Tag(pin: Pin, onPin: (String) -> Unit) {
    val say = if (pin.id.startsWith("go:")) "Walk to ${pin.text}" else pin.text
    Column(
        Modifier.clickable(role = Role.Button) { onPin(pin.id) }.semantics(mergeDescendants = true) { contentDescription = say }
            .testTag("world_pin_${pin.id}").padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier.shadow(5.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(QuietPaper.ground)
                .heightIn(min = 30.dp).padding(horizontal = 11.dp),
            contentAlignment = Alignment.Center
        ) { Text(pin.text, color = QuietPaper.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, maxLines = 1) }
        Box(Modifier.width(1.dp).height(18.dp).background(QuietPaper.stem))
        Box(Modifier.size(6.dp).clip(CircleShape).background(QuietPaper.stem))
    }
}

/** A floating sheet of paper: what this spot is, one or two things to do, and the rest as quiet tools. */
@Composable
internal fun PaperCard(card: WorldCard, onOpen: () -> Unit, modifier: Modifier = Modifier, aboveBar: Boolean = true) {
    val shape = RoundedCornerShape(28.dp)
    Column(
        modifier.then(if (aboveBar) Modifier else Modifier.navigationBarsPadding())
            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp).fillMaxWidth()
            .shadow(16.dp, shape).clip(shape).background(QuietPaper.ground).border(1.dp, QuietPaper.lift, shape)
            .padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp).testTag("world_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                card.title, color = QuietPaper.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp,
                lineHeight = 22.sp, letterSpacing = (-.2).sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (card.line.isNotBlank()) Text(card.line, color = QuietPaper.soft, fontFamily = InterFamily, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val main = card.actions.take(2)
        // With large text the two buttons take a line each, so neither label is cut.
        if (LocalDensity.current.fontScale >= 1.3f) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            main.forEach { PaperPill(it, Modifier.fillMaxWidth()) }
        }
        else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            main.forEach { PaperPill(it, Modifier.weight(1f)) }
        }
        val tools = card.actions.drop(2)
        if (tools.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tools.forEach { PaperTool(it, Modifier.weight(1f)) }
        }
        card.extra?.invoke()
        card.everything?.let { label ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = onOpen)
                    .heightIn(min = 36.dp).testTag("world_everything"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, tint = QuietPaper.soft, modifier = Modifier.size(18.dp))
                Text(label, color = QuietPaper.soft, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PaperPill(action: WorldAction, modifier: Modifier) {
    val ink = if (action.primary) QuietPaper.onInk else QuietPaper.ink
    Row(
        modifier.clip(CircleShape)
            .then(if (action.primary) Modifier.background(QuietPaper.ink) else Modifier.background(QuietPaper.lift).border(1.dp, QuietPaper.line, CircleShape))
            .clickable(role = Role.Button, onClick = action.onClick)
            .heightIn(min = 46.dp).padding(horizontal = 10.dp).testTag(action.tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        action.icon?.let { Icon(it, contentDescription = null, tint = ink, modifier = Modifier.padding(end = 7.dp).size(17.dp)) }
        Text(action.label, color = ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun PaperTool(action: WorldAction, modifier: Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button, onClick = action.onClick)
            .heightIn(min = 44.dp).testTag(action.tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        action.icon?.let { Icon(it, contentDescription = null, tint = QuietPaper.soft, modifier = Modifier.padding(end = 6.dp).size(17.dp)) }
        Text(action.label, color = QuietPaper.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1)
    }
}

/** Where to stand: every walk is also a button. */
@Composable
private fun StopRow(here: GardenStop?, onWalk: (GardenStop) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(CircleShape).background(QuietPaper.track).padding(3.dp)
    ) {
        GardenStop.entries.forEach { stop ->
            val on = stop == here
            Box(
                Modifier.weight(1f).clip(CircleShape).background(if (on) QuietPaper.sky else Color.Transparent)
                    .clickable(role = Role.Tab) { onWalk(stop) }.semantics { selected = on }
                    .heightIn(min = 40.dp).testTag("garden_stop_${stop.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) { Text(stop.label, color = if (on) QuietPaper.ink else QuietPaper.soft, fontFamily = InterFamily, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, fontSize = 13.sp) }
        }
    }
}

/** Zuri in a quiet place: a small warm light, one tap from a conversation. */
@Composable
internal fun ZuriLight(badge: String?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.shadow(8.dp, CircleShape).clip(CircleShape).background(QuietPaper.ground)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "Talk to Zuri" + badge?.let { ". $it" }.orEmpty() }
            .heightIn(min = 48.dp).padding(horizontal = 14.dp).testTag("zuri_button"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(QuietPaper.warm.copy(alpha = .28f)), contentAlignment = Alignment.Center) {
            Box(Modifier.size(11.dp).clip(CircleShape).background(QuietPaper.warm))
        }
        Text(badge ?: "Zuri", color = QuietPaper.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 1)
    }
}

/** What the card says at each place a person can stand in the garden. */
internal fun gardenCard(
    stop: GardenStop, pouring: Boolean, question: String, answered: Boolean, summary: String, empty: Boolean, aside: String?,
    onWalk: (GardenStop) -> Unit, onAnswerAloud: () -> Unit, onWrite: () -> Unit, onPlant: () -> Unit,
    onPour: () -> Unit, onPourDone: () -> Unit, onPlantOne: () -> Unit, onFeed: () -> Unit, lookUp: WorldAction?,
    /** Standing somewhere between the named places. */
    wandering: Boolean = false
): WorldCard {
    if (pouring) return WorldCard(
        title = "Drag to pour", line = "Small flowers come up where the water lands. They stay.",
        actions = listOf(
            WorldAction("Done", "world_pour_done", Icons.Rounded.Check, primary = true, onClick = onPourDone),
            WorldAction("Plant one here", "world_plant_one", Icons.Rounded.LocalFlorist, onClick = onPlantOne)
        ),
        everything = null, paper = true, heading = "Garden", subheading = summary
    )
    val answer = WorldAction("Answer aloud", "world_answer", Icons.Rounded.Mic, onClick = onAnswerAloud)
    val write = WorldAction("Write", "world_write", Icons.Rounded.EditNote, onClick = onWrite)
    val plant = WorldAction("Plant", "world_plant", Icons.Rounded.LocalFlorist, onClick = onPlant)
    val pour = WorldAction("Water", "world_pour", Icons.Rounded.WaterDrop, onClick = onPour)
    fun WorldAction.first() = WorldAction(label, tag, icon, true, onClick)
    val stops: @Composable () -> Unit = { StopRow(stop.takeUnless { wandering }, onWalk) }
    fun card(title: String, line: String, actions: List<WorldAction>) =
        WorldCard(title, line, actions, extra = stops, paper = true, heading = "Garden", subheading = summary)
    return when (stop) {
        GardenStop.GATE -> card(
            question.ifBlank { "Your garden" },
            aside?.let { "Zuri: $it" } ?: if (answered) "Answered today. The lantern is lit." else "Today’s question. Tap the ground to walk.",
            listOfNotNull(answer.first(), write, plant, pour, lookUp?.let { WorldAction("Sky", it.tag, it.icon, onClick = it.onClick) })
        )
        GardenStop.BEDS -> card(
            "The beds", if (empty) "Three beds, nothing in them yet." else "Tap a name to see how it’s going.",
            listOf(WorldAction("Plant something", "world_plant", Icons.Rounded.LocalFlorist, true, onPlant), pour)
        )
        GardenStop.WATER -> card(
            "Still water", "Tap the water and they come up to see.",
            listOf(WorldAction("Feed the fish", "world_feed", Icons.Rounded.SetMeal, true, onFeed), write)
        )
        GardenStop.BENCH -> card(
            "The bench", "Sit a while. Write it down, or say it out loud.",
            listOf(WorldAction("Sit and write", "world_write", Icons.Rounded.EditNote, true, onWrite), answer)
        )
    }
}
