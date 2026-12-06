package com.craftflowtechnologies.meetingmind.feature.personal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.ui.SpaceBar
import com.craftflowtechnologies.meetingmind.core.ui.SpaceBarAction
import com.craftflowtechnologies.meetingmind.core.ui.work.VerticalBarItem
import com.craftflowtechnologies.meetingmind.feature.importing.LocalYouTubeSheet
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily

/** Personal's places, in its bar's order. */
enum class PersonalPlace(val key: String) { GARDEN("garden"), JOURNAL("journal"), PRACTICES("practices"), SKY("sky"), SEEDS("seeds") }

/** The New sheet's choices, so the sheet is testable on its own. */
enum class PersonalNewChoice { ANSWER, PLANT, IDEA, TALK, JOURNAL }

@Composable
private fun personalBarItems() = listOf(
    VerticalBarItem(PersonalPlace.GARDEN.key, stringResource(R.string.personal_bar_garden), Icons.Rounded.LocalFlorist),
    VerticalBarItem(PersonalPlace.JOURNAL.key, stringResource(R.string.personal_bar_journal), Icons.Rounded.AutoStories),
    VerticalBarItem(PersonalPlace.PRACTICES.key, stringResource(R.string.personal_bar_practices), Icons.Rounded.Checklist),
    VerticalBarItem(PersonalPlace.SKY.key, stringResource(R.string.personal_bar_sky), Icons.Rounded.NightsStay),
    VerticalBarItem(PersonalPlace.SEEDS.key, stringResource(R.string.personal_bar_seeds), Icons.Rounded.Spa)
)

/**
 * Personal's bar: the same space bar as Work, Learning and Faith (a labelled Home that leaves the
 * space, then its places), with a gold ＋ in the middle for anything new.
 */
@Composable
fun PersonalBar(current: PersonalPlace, onHome: () -> Unit, onPlace: (PersonalPlace) -> Unit, onNew: () -> Unit, modifier: Modifier = Modifier) {
    SpaceBar(
        space = NotebookSpace.PERSONAL,
        items = personalBarItems(),
        selected = current.key,
        onSelect = { key -> PersonalPlace.entries.firstOrNull { it.key == key }?.takeIf { it != current }?.let(onPlace) },
        onHome = onHome,
        modifier = modifier,
        action = SpaceBarAction(stringResource(R.string.personal_new_label), Icons.Rounded.Add, GardenColors.Gold, GardenColors.OnGold, onNew)
    )
}

/**
 * A Personal screen with Personal's bar under it and the New sheet behind its ＋. Every Personal
 * place (garden, practices, sky, seed jar) sits in one of these, so the bar never moves.
 */
@Composable
fun PersonalSpace(current: PersonalPlace, nav: PersonalNav, content: @Composable () -> Unit) {
    var newOpen by rememberSaveable { mutableStateOf(false) }
    var planting by rememberSaveable { mutableStateOf(false) }
    val vm: PersonalViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val youTube = LocalYouTubeSheet.current
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MM.colors.background,
        bottomBar = { PersonalBar(current, onHome = nav.onHome, onPlace = nav.onPlace, onNew = { newOpen = true }) }
    ) { bar ->
        Box(Modifier.fillMaxSize().padding(bottom = bar.calculateBottomPadding())) { content() }
    }
    if (newOpen) {
        PersonalNewSheet(
            question = state.question,
            onDismiss = { newOpen = false },
            onChoose = { choice ->
                newOpen = false
                when (choice) {
                    PersonalNewChoice.ANSWER -> nav.onAnswerAloud(state.question)
                    PersonalNewChoice.PLANT -> planting = true
                    PersonalNewChoice.IDEA -> nav.onCaptureIdea()
                    PersonalNewChoice.TALK -> youTube.open(NotebookSpace.PERSONAL)
                    PersonalNewChoice.JOURNAL -> nav.onOpenJournal(null)
                }
            }
        )
    }
    if (planting) PlantSheet(initialTitle = "", onDismiss = { planting = false }, onPlant = { vm.plant(it); planting = false })
}

/** "Add to your garden": the five ways something new comes into Personal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalNewSheet(question: String, onDismiss: () -> Unit, onChoose: (PersonalNewChoice) -> Unit) {
    val colors = MM.colors
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = colors.surface) {
        PersonalNewChoices(question, onChoose)
    }
}

/** The New sheet's content, separate so screenshot tests can draw it without a sheet. */
@Composable
fun PersonalNewChoices(question: String, onChoose: (PersonalNewChoice) -> Unit) {
    val colors = MM.colors
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 20.dp).navigationBarsPadding().testTag("personal_new_sheet"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            stringResource(R.string.personal_new_title), color = colors.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 22.sp,
            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp).semantics { heading() }
        )
        // The day's question leads, in gold: the one thing Personal asks of the person.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(GardenColors.Gold)
                .clickable(role = Role.Button) { onChoose(PersonalNewChoice.ANSWER) }.padding(16.dp).testTag("personal_new_answer"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(GardenColors.OnGold), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Mic, contentDescription = null, tint = GardenColors.Gold, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.personal_new_answer), color = GardenColors.OnGold, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                if (question.isNotBlank()) Text(question, color = GardenColors.OnGold.copy(alpha = 0.75f), fontFamily = InterFamily, fontSize = 13.sp, maxLines = 2)
            }
        }
        Choice(Icons.Rounded.LocalFlorist, GardenColors.Stem, stringResource(R.string.personal_new_plant), stringResource(R.string.personal_new_plant_line), "personal_new_plant") { onChoose(PersonalNewChoice.PLANT) }
        Choice(Icons.Outlined.Lightbulb, GardenColors.GoldDeep, stringResource(R.string.garden_drop_idea), stringResource(R.string.personal_new_idea_line), "personal_new_idea") { onChoose(PersonalNewChoice.IDEA) }
        Choice(Icons.Outlined.EditNote, colors.accent, stringResource(R.string.personal_new_journal), stringResource(R.string.personal_new_journal_line), "personal_new_journal") { onChoose(PersonalNewChoice.JOURNAL) }
        Choice(Icons.Outlined.PlayCircle, colors.inkSecondary, stringResource(R.string.garden_talk_notes), stringResource(R.string.personal_new_talk_line), "personal_new_talk") { onChoose(PersonalNewChoice.TALK) }
    }
}

@Composable
private fun Choice(icon: ImageVector, tint: Color, title: String, line: String, tag: String, onClick: () -> Unit) {
    val colors = MM.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(RoundedCornerShape(20.dp)).border(1.dp, colors.line, RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp).testTag(tag),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(line, color = colors.inkSecondary, fontFamily = InterFamily, fontSize = 13.sp)
        }
    }
}
