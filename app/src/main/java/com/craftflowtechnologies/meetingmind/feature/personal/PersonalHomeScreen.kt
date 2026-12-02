package com.craftflowtechnologies.meetingmind.feature.personal

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenScene
import com.craftflowtechnologies.meetingmind.feature.personal.garden.Plant
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantLook
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPalette
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily
import com.craftflowtechnologies.meetingmind.ui.theme.GardenTiles
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * Personal's display face: Outfit, as the rest of the app's headings, so the garden reads as
 * MeetingMind. (The name is kept from when it was a serif.)
 */
internal val GardenSerif = OutfitFamily

/** How wide a plant is drawn in the garden. */
private val PLANT_WIDTH = 84.dp

/**
 * Personal: "Your garden". On the app's own background in both themes: the garden at this hour in
 * a rounded card, the day's question, what to tend today, everything added lately, seed packets,
 * and the jar and the sky. Personal's own bar sits below it (see PersonalHost).
 *
 * Experience first: the prominent button answers the question out loud; writing is the quiet one.
 */
@Composable
fun PersonalHomeScreen(
    state: PersonalUiState,
    animate: Boolean,
    onAnswerAloud: () -> Unit,
    onWriteAnswer: () -> Unit,
    onOpenPlant: (String) -> Unit,
    onPlantNew: () -> Unit,
    onOpenSeedJar: () -> Unit,
    onCaptureIdea: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenSky: () -> Unit = {},
    onOpenPractices: () -> Unit = {},
    onOpenNote: (String) -> Unit = {},
    /** Plant one line of a seed packet: the note, its title, the line. */
    onPlantSeed: (noteId: String, noteTitle: String, line: String) -> Unit = { _, _, _ -> },
    onTalkNotes: () -> Unit = {},
    /** Tend (true) or take back (false) today for a practice. */
    onTend: (id: String, done: Boolean) -> Unit = { _, _ -> },
    /** The app menu button; a slot so screenshot tests can leave it out. */
    menuButton: @Composable (tint: Color) -> Unit = {},
    /** The Sanctuary's own pages (rituals, journeys, living journal, keepsakes, privacy): "More in your garden". */
    places: List<com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace> = emptyList(),
    onOpenPlace: (com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace) -> Unit = {}
) {
    val colors = MM.colors
    val palette = GardenColors.palette(state.phase, colors.isDark)
    val tiles = GardenColors.tiles(colors.isDark)
    Column(
        modifier.fillMaxSize().background(colors.background).verticalScroll(rememberScrollState())
            .statusBarsPadding().padding(bottom = 24.dp).testTag("personal_home")
    ) {
        Header(state, menuButton)
        GardenCard(state, palette, animate, onOpenPlant, onPlantNew)
        QuestionCard(state, animate, onAnswerAloud, onWriteAnswer, onOpenSky)
        ToTend(state, tiles, onOpenPlant, onPlantNew, onOpenPractices, onTend)
        if (state.recent.isNotEmpty()) Recent(state.recent, onOpenNote)
        if (state.packets.any { it.unplanted > 0 }) PacketsSection(state.packets, tiles, onOpenNote, onPlantSeed)
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            JarTile(state, tiles, onOpenSeedJar, Modifier.weight(1f))
            SkyTile(state, tiles, onOpenSky, Modifier.weight(1f))
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            QuietRow(Icons.Outlined.Mic, stringResource(R.string.garden_drop_idea), "personal_capture_idea", onCaptureIdea)
            QuietRow(Icons.Outlined.PlayCircle, stringResource(R.string.garden_talk_notes), "personal_talk_notes", onTalkNotes)
        }
        if (places.isNotEmpty()) PlacesSection(places, onOpenPlace)
    }
}

/** The Sanctuary's pages, kept one tap away under the garden: each opens its own garden page. */
@Composable
private fun PlacesSection(
    places: List<com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace>,
    onOpenPlace: (com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenPlace) -> Unit
) {
    val colors = MM.colors
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "More in your garden", color = colors.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold,
            fontSize = 18.sp, modifier = Modifier.padding(start = 6.dp).semantics { heading() }
        )
        places.forEach { place ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(20.dp)).background(colors.surface)
                    .border(1.dp, colors.line, RoundedCornerShape(20.dp))
                    .clickable(role = Role.Button, onClick = { onOpenPlace(place) })
                    .padding(horizontal = 18.dp, vertical = 10.dp).testTag("personal_place_${place.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(place.title, color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(place.line, color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun Header(state: PersonalUiState, menuButton: @Composable (Color) -> Unit) {
    val colors = MM.colors
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 16.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(state.whenLine, color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 13.sp)
            Text(
                stringResource(R.string.garden_title), color = colors.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold,
                fontSize = 28.sp, lineHeight = 34.sp, modifier = Modifier.semantics { heading() }
            )
        }
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(colors.surface).border(1.dp, colors.line, CircleShape),
            contentAlignment = Alignment.Center
        ) { menuButton(colors.ink) }
    }
}

/** The garden at this hour, in a rounded card like the homes' hero: sky, hills and the plants. */
@Composable
private fun GardenCard(state: PersonalUiState, palette: GardenPalette, animate: Boolean, onOpenPlant: (String) -> Unit, onPlantNew: () -> Unit) {
    Box(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).fillMaxWidth().height(316.dp)
            .clip(RoundedCornerShape(32.dp)).testTag("personal_garden_card")
    ) {
        GardenScene(palette, fireflies = state.lights, animate = animate, modifier = Modifier.fillMaxSize())
        GardenBed(
            plants = state.plants, palette = palette, animate = animate, onOpenPlant = onOpenPlant, onPlantNew = onPlantNew,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(bottom = 10.dp)
        )
    }
}

@Composable
private fun QuestionCard(state: PersonalUiState, animate: Boolean, onAnswer: () -> Unit, onWrite: () -> Unit, onOpenSky: () -> Unit) {
    val colors = MM.colors
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
            .background(colors.surface).border(1.dp, colors.line, RoundedCornerShape(28.dp)).padding(18.dp).testTag("personal_question"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(GardenColors.GoldDeep))
            Text(state.questionLabel, color = colors.inkSecondary, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
            Text(
                pluralStringResource(R.plurals.garden_lights_count, state.lights, state.lights), color = colors.accent,
                fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClickLabel = stringResource(R.string.garden_sky_open_label), onClick = onOpenSky)
                    .padding(horizontal = 6.dp, vertical = 14.dp).testTag("personal_lights")
            )
        }
        Text(state.question, color = colors.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.Medium, fontSize = 21.sp, lineHeight = 27.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AnswerButton(animate, onAnswer)
            Box(
                Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).border(1.dp, colors.line, RoundedCornerShape(24.dp))
                    .clickable(role = Role.Button, onClickLabel = stringResource(R.string.garden_write_answer), onClick = onWrite)
                    .padding(horizontal = 18.dp).testTag("personal_write"),
                contentAlignment = Alignment.Center
            ) { Text(stringResource(R.string.garden_write), color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
        }
    }
}

/** The gold "Answer out loud" pill, breathing softly while it waits. */
@Composable
private fun AnswerButton(animate: Boolean, onClick: () -> Unit) {
    val breath = if (animate) {
        val t = rememberInfiniteTransition(label = "lantern")
        val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breath")
        v
    } else 0.5f
    Row(
        Modifier
            .drawBehind {
                val grow = 3.dp.toPx() + breath * 6.dp.toPx()
                drawRoundRect(
                    GardenColors.Gold.copy(alpha = 0.18f + 0.14f * breath),
                    topLeft = Offset(-grow, -grow), size = Size(size.width + grow * 2, size.height + grow * 2),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height)
                )
            }
            .heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp)).background(GardenColors.Gold)
            .clickable(role = Role.Button, onClick = onClick).padding(start = 6.dp, end = 18.dp).testTag("personal_answer"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(GardenColors.OnGold), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Mic, contentDescription = null, tint = GardenColors.Gold, modifier = Modifier.size(17.dp))
        }
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.garden_answer_aloud), color = GardenColors.OnGold, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
private fun SectionHeader(title: String, action: String? = null, actionTag: String? = null, onAction: () -> Unit = {}) {
    val colors = MM.colors
    Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = colors.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.weight(1f).semantics { heading() })
        if (action != null) Text(
            action, color = colors.accent, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onAction).padding(horizontal = 10.dp, vertical = 13.dp)
                .let { if (actionTag != null) it.testTag(actionTag) else it }
        )
    }
}

/** What's growing, with today's tick on each row. An empty garden invites a first practice. */
@Composable
internal fun ToTend(state: PersonalUiState, tiles: GardenTiles, onOpenPlant: (String) -> Unit, onPlantNew: () -> Unit, onOpenPractices: () -> Unit, onTend: (String, Boolean) -> Unit) {
    val colors = MM.colors
    val growing = state.plants.filter { !it.bloomed }
    SectionHeader(stringResource(R.string.garden_to_tend), stringResource(R.string.garden_all_practices), "personal_practices_tile", onOpenPractices)
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(24.dp)).testTag("personal_to_tend")
    ) {
        if (growing.isEmpty()) {
            Row(
                Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onPlantNew).padding(16.dp).testTag("personal_plant_first"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(tiles.thumb), contentAlignment = Alignment.BottomCenter) {
                    Plant(PlantLook(leaves = 0), animate = false, modifier = Modifier.width(40.dp).height(26.dp))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.garden_tend_empty), color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(stringResource(R.string.garden_plant_first_line), color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Icon(Icons.Outlined.Add, contentDescription = null, tint = colors.inkSecondary)
            }
        }
        growing.forEachIndexed { i, plant ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            TendRow(plant, tiles, onOpenPlant, onTend)
        }
    }
}

@Composable
private fun TendRow(plant: GardenPlantUi, tiles: GardenTiles, onOpenPlant: (String) -> Unit, onTend: (String, Boolean) -> Unit) {
    val colors = MM.colors
    val description = stringResource(R.string.garden_plant_description, plant.title, plant.tag)
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = stringResource(R.string.garden_plant_open_label, plant.title)) { onOpenPlant(plant.id) }
            .padding(horizontal = 16.dp, vertical = 12.dp).testTag("personal_tend_${plant.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(tiles.thumb), contentAlignment = Alignment.BottomCenter) {
            Plant(plant.look, animate = false, modifier = Modifier.width(34.dp).height(46.dp))
        }
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(plant.title, color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.practices_row_meta, plant.rhythmLabel, plant.tag), color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (plant.week.isNotEmpty()) WeekDots(plant.week, colors.inkSecondary, dot = 7.dp, gap = 4.dp)
        }
        val tendLabel = stringResource(R.string.practice_sheet_tended)
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .background(if (plant.tendedToday) GardenColors.Stem else Color.Transparent)
                .border(1.5.dp, if (plant.tendedToday) GardenColors.Stem else colors.line, CircleShape)
                // A real checkbox to TalkBack: "Tended today, checked".
                .toggleable(value = plant.tendedToday, role = Role.Checkbox) { onTend(plant.id, it) }
                .semantics { contentDescription = tendLabel }
                .testTag("personal_tend_toggle_${plant.id}"),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Outlined.Check, contentDescription = null, tint = if (plant.tendedToday) com.craftflowtechnologies.meetingmind.ui.theme.FixedWhite else colors.inkSecondary, modifier = Modifier.size(18.dp)) }
    }
}

/** Everything added to Personal lately, so what the person keeps is always one tap away. */
@Composable
internal fun Recent(recent: List<RecentUi>, onOpenNote: (String) -> Unit) {
    val colors = MM.colors
    SectionHeader(stringResource(R.string.garden_recent))
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.surface)
            .border(1.dp, colors.line, RoundedCornerShape(24.dp)).testTag("personal_recent")
    ) {
        recent.forEachIndexed { i, item ->
            if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button) { onOpenNote(item.id) }
                    .padding(horizontal = 16.dp, vertical = 10.dp).testTag("personal_recent_${item.id}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val (icon, tint) = when (item.kind) {
                    RecentKind.JOURNAL -> Icons.Outlined.EditNote to GardenColors.GoldDeep
                    RecentKind.IDEA -> Icons.Outlined.Lightbulb to GardenColors.GoldDeep
                    RecentKind.MEMO -> Icons.Outlined.Mic to colors.accent
                    RecentKind.TALK -> Icons.Outlined.PlayCircle to GardenColors.Stem
                    RecentKind.NOTE -> Icons.Outlined.Description to colors.inkSecondary
                }
                Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                }
                Column(Modifier.weight(1f)) {
                    Text(item.title.ifBlank { stringResource(R.string.garden_untitled) }, color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.practices_row_meta, item.kindLabel, item.whenLabel), color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 12.sp, maxLines = 1)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = colors.inkMuted, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** The plants, rooted on the front hill, with a seed mound to plant another. */
@Composable
private fun GardenBed(
    plants: List<GardenPlantUi>,
    palette: GardenPalette,
    animate: Boolean,
    onOpenPlant: (String) -> Unit,
    onPlantNew: () -> Unit,
    modifier: Modifier
) {
    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp).testTag("personal_garden_bed"),
        horizontalArrangement = Arrangement.spacedBy(if (plants.size <= 2) 24.dp else 10.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        plants.forEachIndexed { i, plant -> PlantSpot(plant, palette, animate, i, onOpenPlant) }
        SeedSpot(first = plants.isEmpty(), palette = palette, onClick = onPlantNew)
    }
}

@Composable
private fun PlantSpot(plant: GardenPlantUi, p: GardenPalette, animate: Boolean, index: Int, onOpen: (String) -> Unit) {
    // The box hugs the drawing, so the label sits just above the plant whatever its stage.
    val height: Dp = (PLANT_WIDTH.value * plant.look.boardHeight / 96f).dp
    val openLabel = stringResource(R.string.garden_plant_open_label, plant.title)
    val description = stringResource(R.string.garden_plant_description, plant.title, plant.tag)
    Column(
        Modifier.width(112.dp).clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClickLabel = openLabel) { onOpen(plant.id) }
            .semantics(mergeDescendants = true) { contentDescription = description }
            .testTag("personal_plant_${plant.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PlantLabel(plant, p)
        Spacer(Modifier.height(4.dp))
        Plant(plant.look, animate = animate, swayOffset = index, modifier = Modifier.width(PLANT_WIDTH).height(height))
    }
}

/** Gold that stays readable: the lantern gold on a dark scene, a deep gold on a light one. */
private fun goldText(p: GardenPalette): Color = if (p.darkScene) GardenColors.Gold else GardenColors.GoldInk

@Composable
private fun PlantLabel(plant: GardenPlantUi, p: GardenPalette) {
    val highlight = plant.tendedToday || plant.checkInDue
    Column(
        Modifier.widthIn(max = 112.dp).clip(RoundedCornerShape(14.dp)).background(p.glass)
            .border(1.dp, if (highlight) GardenColors.GoldDeep else p.glassLine, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(plant.title, color = p.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        if (!plant.bloomed && !plant.tendedToday && !plant.checkInDue && plant.week.isNotEmpty()) {
            WeekDots(plant.week, p.inkSoft, dot = 6.dp, gap = 3.dp)
        } else {
            Text(plant.tag, color = if (highlight) goldText(p) else p.inkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, maxLines = 1)
        }
    }
}

/** The days of this week, as small dots: kept is filled, today is a ring, the rest are quiet. */
@Composable
internal fun WeekDots(week: List<DayDotUi>, ring: Color, dot: Dp, gap: Dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
        week.filter { it.state != DayState.OFF }.forEach { d ->
            val m = Modifier.size(dot).clip(CircleShape)
            Box(
                when (d.state) {
                    DayState.KEPT -> m.background(GardenColors.Leaf1)
                    DayState.TODAY -> m.border(1.5.dp, GardenColors.GoldDeep, CircleShape)
                    DayState.MISSED -> m.background(ring.copy(alpha = 0.25f))
                    else -> m.border(1.dp, ring.copy(alpha = 0.6f), CircleShape)
                }
            )
        }
    }
}

@Composable
private fun SeedSpot(first: Boolean, palette: GardenPalette, onClick: () -> Unit) {
    Column(
        Modifier.width(if (first) 160.dp else 84.dp).clip(RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.garden_plant_new_label), onClick = onClick)
            .testTag("personal_plant_new"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.clip(RoundedCornerShape(14.dp)).background(palette.glass).border(1.dp, palette.glassLine, RoundedCornerShape(14.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(Icons.Outlined.Add, contentDescription = null, tint = palette.ink, modifier = Modifier.size(14.dp))
            Text(stringResource(if (first) R.string.garden_plant_first else R.string.garden_plant), color = palette.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp)
        }
        Spacer(Modifier.height(4.dp))
        Plant(PlantLook(leaves = 0), animate = false, modifier = Modifier.width(76.dp).height(40.dp))
    }
}

@Composable
private fun QuietRow(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, tag: String, onClick: () -> Unit) {
    val colors = MM.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).border(1.dp, colors.line, RoundedCornerShape(26.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(icon, contentDescription = null, tint = GardenColors.GoldDeep, modifier = Modifier.size(18.dp))
        Text(text, color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp)
    }
}

/** Seed packets: lines worth practising from recent talk and how-to notes, one tap to plant. */
@Composable
private fun PacketsSection(packets: List<SeedPacketUi>, tiles: GardenTiles, onOpenNote: (String) -> Unit, onPlant: (String, String, String) -> Unit) {
    Column(Modifier.fillMaxWidth().testTag("personal_packets")) {
        SectionHeader(stringResource(R.string.garden_packets_title))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            packets.filter { it.unplanted > 0 }.forEach { packet -> Packet(packet, tiles, onOpenNote, onPlant) }
        }
    }
}

@Composable
private fun Packet(packet: SeedPacketUi, tiles: GardenTiles, onOpenNote: (String) -> Unit, onPlant: (String, String, String) -> Unit) {
    Column(
        Modifier.width(260.dp).clip(RoundedCornerShape(22.dp)).background(tiles.packet)
            .border(1.dp, MM.colors.line, RoundedCornerShape(22.dp)).testTag("personal_packet_${packet.noteId}")
    ) {
        Column(
            Modifier.fillMaxWidth().background(tiles.packetBand).clickable(role = Role.Button, onClickLabel = stringResource(R.string.garden_packet_open_note)) { onOpenNote(packet.noteId) }
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(packet.kind.uppercase(), color = tiles.packetInkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.sp)
            Text(packet.title, color = tiles.packetInk, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            packet.seeds.filter { !it.planted }.take(3).forEachIndexed { i, seed ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(seed.text, color = tiles.packetInk, fontFamily = InterFamily, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Box(
                        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(tiles.packetButton)
                            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.garden_seed_plant_label, seed.text)) { onPlant(packet.noteId, packet.title, seed.text) }
                            .padding(horizontal = 14.dp).testTag("personal_seed_${packet.noteId}_$i"),
                        contentAlignment = Alignment.Center
                    ) { Text(stringResource(R.string.garden_plant), color = tiles.packetButtonInk, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
                }
            }
            val more = packet.unplanted - 3
            if (more > 0) Text(stringResource(R.string.garden_packet_more, more), color = tiles.packetInkSoft, fontFamily = InterFamily, fontSize = 12.sp)
        }
    }
}

@Composable
internal fun JarTile(state: PersonalUiState, tiles: GardenTiles, onClick: () -> Unit, modifier: Modifier) {
    PastelTile(
        top = tiles.jarTop, bottom = tiles.jarBottom, ink = tiles.jarInk, inkSoft = tiles.jarInkSoft,
        title = stringResource(R.string.garden_seed_jar),
        line = if (state.ideas == 0) stringResource(R.string.garden_seed_jar_empty) else pluralStringResource(R.plurals.garden_ideas, state.ideas, state.ideas),
        onClick = onClick, tag = "personal_seed_jar", modifier = modifier
    ) { JarGlyph(Modifier.width(40.dp).height(60.dp), filled = state.ideas.coerceAtMost(5), tiles = tiles) }
}

@Composable
internal fun SkyTile(state: PersonalUiState, tiles: GardenTiles, onClick: () -> Unit, modifier: Modifier) {
    PastelTile(
        top = tiles.skyTop, bottom = tiles.skyBottom, ink = tiles.skyInk, inkSoft = tiles.skyInkSoft,
        title = stringResource(R.string.garden_sky_tile), line = pluralStringResource(R.plurals.garden_lights_count, state.lights, state.lights),
        onClick = onClick, tag = "personal_open_sky", modifier = modifier
    ) { ConstellationGlyph(Modifier.width(56.dp).height(52.dp), tiles.skyStar) }
}

@Composable
private fun PastelTile(top: Color, bottom: Color, ink: Color, inkSoft: Color, title: String, line: String, onClick: () -> Unit, tag: String, modifier: Modifier, art: @Composable () -> Unit) {
    Column(
        modifier.height(150.dp).clip(RoundedCornerShape(28.dp)).background(Brush.verticalGradient(listOf(top, bottom)))
            .clickable(role = Role.Button, onClick = onClick).padding(16.dp).testTag(tag)
    ) {
        Text(title, color = ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { art() }
        Text(line, color = inkSoft, fontFamily = InterFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A small glass jar with up to five glowing seeds. */
@Composable
private fun JarGlyph(modifier: Modifier, filled: Int, tiles: GardenTiles) {
    Canvas(modifier) {
        val s = size.width / 40f
        drawRoundRect(GardenColors.Seed, topLeft = Offset(10f * s, 2f * s), size = Size(20f * s, 7f * s), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2f * s))
        val jar = Path().apply {
            moveTo(8f * s, 12f * s); lineTo(32f * s, 12f * s)
            quadraticTo(36f * s, 12f * s, 36f * s, 16f * s); lineTo(36f * s, 54f * s)
            quadraticTo(36f * s, 60f * s, 30f * s, 60f * s); lineTo(10f * s, 60f * s)
            quadraticTo(4f * s, 60f * s, 4f * s, 54f * s); lineTo(4f * s, 16f * s)
            quadraticTo(4f * s, 12f * s, 8f * s, 12f * s); close()
        }
        drawPath(jar, tiles.jarGlass)
        drawPath(jar, tiles.jarLine, style = Stroke(width = 1.5f * s))
        val seeds = listOf(Offset(14f, 52f), Offset(22f, 54f), Offset(28f, 50f), Offset(19f, 46f), Offset(26f, 43f))
        seeds.take(filled).forEachIndexed { i, o ->
            val c = Offset(o.x * s, o.y * s)
            drawCircle(Brush.radialGradient(listOf(GardenColors.EmberGlow.copy(alpha = 0.6f), Color.Transparent), center = c, radius = 6f * s), radius = 6f * s, center = c)
            drawOval(if (i % 2 == 0) GardenColors.Gold else GardenColors.GoldDeep, topLeft = Offset(c.x - 3f * s, c.y - 2f * s), size = Size(6f * s, 4f * s))
        }
    }
}

/** Four stars joined in gold, the newest bright. */
@Composable
private fun ConstellationGlyph(modifier: Modifier, star: Color) {
    Canvas(modifier) {
        val pts = listOf(Offset(0.08f, 0.8f), Offset(0.38f, 0.45f), Offset(0.66f, 0.62f), Offset(0.92f, 0.18f)).map { Offset(it.x * size.width, it.y * size.height) }
        for (i in 1 until pts.size) drawLine(GardenColors.GoldDeep, pts[i - 1], pts[i], strokeWidth = 1.4.dp.toPx())
        pts.dropLast(1).forEach { drawCircle(star, radius = 3.dp.toPx(), center = it) }
        drawCircle(GardenColors.Gold.copy(alpha = 0.35f), radius = 8.dp.toPx(), center = pts.last())
        drawCircle(GardenColors.Gold, radius = 4.dp.toPx(), center = pts.last())
    }
}
