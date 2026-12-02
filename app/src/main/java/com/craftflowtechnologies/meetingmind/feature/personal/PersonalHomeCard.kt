package com.craftflowtechnologies.meetingmind.feature.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.identity.LocalAppIdentity
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.feature.personal.garden.GardenScene
import com.craftflowtechnologies.meetingmind.feature.personal.garden.Plant
import com.craftflowtechnologies.meetingmind.feature.personal.garden.PlantLook
import com.craftflowtechnologies.meetingmind.ui.theme.FixedWhite
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily
import kotlinx.coroutines.launch

/**
 * Where Personal's actions go, provided once by the app's nav graph so any home can show the
 * Personal card without threading every route through it. Null outside the app (previews, tests).
 */
val LocalPersonalNav = compositionLocalOf<PersonalNav?> { null }

/** What the Personal card's taps do. */
data class PersonalCardActions(
    val onOpenGarden: () -> Unit,
    val onAnswer: () -> Unit,
    val onTend: (id: String, done: Boolean) -> Unit,
    val onIdea: () -> Unit,
    val onJournal: () -> Unit,
    val onSeedJar: () -> Unit
)

/**
 * Personal on any home (Today, Work, Calm, Learn): the garden at this hour, the day's question
 * with a gold mic, up to two practices to tick, and one-tap idea, journal and seed jar. Shows only
 * when the person uses Personal and the app's nav is there to take the taps.
 */
@Composable
fun PersonalHomeCard(modifier: Modifier = Modifier) {
    val nav = LocalPersonalNav.current ?: return
    if (NotebookSpace.PERSONAL !in LocalAppIdentity.current.spaces) return
    val vm: PersonalViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    PersonalCard(
        state = state,
        actions = PersonalCardActions(
            onOpenGarden = nav.onOpenGarden,
            onAnswer = { nav.onAnswerAloud(state.question) },
            onTend = { id, done -> vm.tend(id, done) },
            onIdea = nav.onCaptureIdea,
            onJournal = { scope.launch { nav.onOpenNote(vm.startJournal()) } },
            onSeedJar = nav.onOpenSeedJar
        ),
        modifier = modifier
    )
}

/** The card itself, from plain state, so screenshot tests can draw it. */
@Composable
fun PersonalCard(state: PersonalUiState, actions: PersonalCardActions, modifier: Modifier = Modifier) {
    val colors = MM.colors
    val shape = RoundedCornerShape(28.dp)
    val growing = state.plants.filter { !it.bloomed }
    Column(
        modifier.fillMaxWidth().clip(shape).background(colors.surface).border(1.dp, colors.line, shape).testTag("personal_card")
    ) {
        Scene(state, actions.onOpenGarden)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // The day's question, answered out loud with one tap.
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClickLabel = stringResource(R.string.garden_answer_aloud), onClick = actions.onAnswer)
                    .testTag("personal_card_question"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(state.questionLabel, color = colors.inkSecondary, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.sp)
                    Text(state.question, color = colors.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 21.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
                Box(Modifier.size(44.dp).clip(CircleShape).background(GardenColors.Gold), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Mic, contentDescription = null, tint = GardenColors.OnGold, modifier = Modifier.size(20.dp))
                }
            }
            growing.take(2).forEach { plant -> TendLine(plant, actions.onTend) }
            if (growing.isEmpty()) Text(
                stringResource(R.string.garden_home_line_empty), color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = actions.onOpenGarden).padding(vertical = 6.dp).testTag("personal_card_plant")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(Icons.Outlined.Lightbulb, stringResource(R.string.personal_card_idea), "personal_card_idea", actions.onIdea, Modifier.weight(1f))
                Chip(Icons.Outlined.EditNote, stringResource(R.string.personal_card_journal), "personal_card_journal", actions.onJournal, Modifier.weight(1f))
                Chip(
                    Icons.Rounded.Spa,
                    if (state.ideas > 0) stringResource(R.string.personal_card_jar_count, state.ideas) else stringResource(R.string.garden_seed_jar),
                    "personal_card_jar", actions.onSeedJar, Modifier.weight(1f)
                )
            }
        }
    }
}

/** The garden at this hour as the card's header, with the title and day on it. */
@Composable
private fun Scene(state: PersonalUiState, onOpen: () -> Unit) {
    val palette = GardenColors.palette(state.phase, MM.colors.isDark)
    Box(
        Modifier.fillMaxWidth().height(112.dp).clickable(role = Role.Button, onClickLabel = stringResource(R.string.window_open_label), onClick = onOpen)
            .testTag("personal_card_garden")
    ) {
        GardenScene(palette, fireflies = state.lights, animate = false, modifier = Modifier.fillMaxSize())
        Column(Modifier.padding(start = 16.dp, top = 14.dp)) {
            Text(
                stringResource(R.string.garden_title), color = palette.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp,
                modifier = Modifier.semantics { heading() }
            )
            if (state.whenLine.isNotBlank()) Text(state.whenLine, color = palette.inkSoft, fontFamily = InterFamily, fontSize = 12.sp)
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(end = 18.dp, bottom = 2.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val looks = state.plants.take(3).map { it.look }.ifEmpty { listOf(PlantLook(leaves = 0)) }
            looks.forEach { Plant(it, animate = false, modifier = Modifier.width(30.dp).height(if (it.leaves == 0) 22.dp else 44.dp)) }
        }
    }
}

@Composable
private fun TendLine(plant: GardenPlantUi, onTend: (String, Boolean) -> Unit) {
    val colors = MM.colors
    val label = stringResource(if (plant.tendedToday) R.string.practice_sheet_tended else R.string.practice_sheet_tend)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Checkbox, onClickLabel = label) { onTend(plant.id, !plant.tendedToday) }
            .semantics(mergeDescendants = true) { contentDescription = "${plant.title}, $label" }
            .testTag("personal_card_tend_${plant.id}"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape)
                .background(if (plant.tendedToday) GardenColors.Stem else Color.Transparent)
                .border(1.5.dp, if (plant.tendedToday) GardenColors.Stem else colors.line, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Outlined.Check, contentDescription = null, tint = if (plant.tendedToday) FixedWhite else colors.inkSecondary, modifier = Modifier.size(15.dp)) }
        Column(Modifier.weight(1f)) {
            Text(plant.title, color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(plant.tag, color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 12.sp, maxLines = 1)
        }
    }
}

@Composable
private fun Chip(icon: ImageVector, label: String, tag: String, onClick: () -> Unit, modifier: Modifier) {
    val colors = MM.colors
    Row(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, colors.line, RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        Icon(icon, contentDescription = null, tint = GardenColors.GoldDeep, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
