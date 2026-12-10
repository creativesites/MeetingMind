package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.feature.personal.GardenSerif
import com.craftflowtechnologies.meetingmind.ui.theme.GardenColors
import com.craftflowtechnologies.meetingmind.ui.theme.GardenPalette
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The seed jar: the ideas the person dropped in, the notes waiting to be sorted, and what to do
 * with them. Stateless: the host holds the view model and passes the state and callbacks down.
 */
@Composable
fun SeedJarScreen(
    state: SeedJarUiState,
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
    onCaptureIdea: () -> Unit,
    onTab: (SeedTab) -> Unit,
    onSelectIdea: (String) -> Unit,
    onMove: (String, NotebookSpace) -> Unit,
    onKeep: (String) -> Unit,
    onMakeTask: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Starts a seed by voice: the planting screen, recording at once. */
    onSayIdea: () -> Unit = onCaptureIdea,
    /** The phone's tilt, -1 (left side down) to 1 (right side down): the seeds roll that way. */
    tilt: Float = 0f,
    /** Whether the phone can tilt the jar at all (it has the sensor), so the hint can say so. */
    canTilt: Boolean = false,
    animate: Boolean = false,
    now: Long = System.currentTimeMillis()
) {
    val p = GardenColors.palette(state.phase, MM.colors.isDark)
    Box(modifier.fillMaxSize().background(MM.colors.background).testTag("seeds_screen")) {
        if (state.tab == SeedTab.IDEAS) {
            IdeasLayout(state, p, onBack, onOpenNote, onCaptureIdea, onSayIdea, onTab, onSelectIdea, tilt, canTilt, animate, now)
        } else {
            SortLayout(state, p, onBack, onCaptureIdea, onTab, onMove, onKeep, onMakeTask)
        }
    }
}

@Composable
private fun IdeasLayout(
    state: SeedJarUiState,
    p: GardenPalette,
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
    onCaptureIdea: () -> Unit,
    onSayIdea: () -> Unit,
    onTab: (SeedTab) -> Unit,
    onSelectIdea: (String) -> Unit,
    tilt: Float,
    canTilt: Boolean,
    animate: Boolean,
    now: Long
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val sceneHeight = maxOf(maxHeight * 0.78f, 560.dp)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Box(
                Modifier.fillMaxWidth().height(sceneHeight)
                    .background(Brush.verticalGradient(0f to p.skyTop, 0.55f to p.skyMid, 1f to p.skyLow))
            ) {
                JarSceneBackdrop(p, animate, Modifier.fillMaxSize())
                Column(Modifier.fillMaxSize().statusBarsPadding()) {
                    TopBar(p, onBack, subtitle = jarSubtitle(state.ideas, now))
                    JarBlock(state, p, onSelectIdea, onOpenNote, tilt, canTilt, animate, now, Modifier.weight(1f))
                }
            }
            Column(
                Modifier.fillMaxWidth().heightIn(min = 240.dp).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(MM.colors.background).padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                DropInRow(onCaptureIdea, onSayIdea)
                Spacer(Modifier.height(16.dp))
                SeedTabs(state, onTab)
                // Every idea in the jar, newest first: tap to lift it out in the jar, or open it.
                Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.ideas.forEach { idea -> IdeaRow(idea, onSelectIdea, onOpenNote) }
                }
            }
        }
    }
}

/** "14 ideas growing · 2 watered this week". */
@Composable
private fun jarSubtitle(ideas: List<SeedIdeaUi>, now: Long): String? {
    if (ideas.isEmpty()) return null
    val week = 7L * 24 * 60 * 60 * 1000
    val watered = ideas.count { it.lastWaterAt?.let { at -> now - at < week } == true }
    val growing = pluralStringResource(R.plurals.seeds_growing, ideas.size, ideas.size)
    return if (watered == 0) growing else growing + " · " + pluralStringResource(R.plurals.seeds_watered_week, watered, watered)
}

/** Drop in a seed (gold, the main way), and a round microphone to say one. */
@Composable
private fun DropInRow(onCaptureIdea: () -> Unit, onSayIdea: () -> Unit) {
    val say = stringResource(R.string.seeds_say)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier.weight(1f).heightIn(min = 52.dp).clip(RoundedCornerShape(26.dp)).background(GardenColors.Gold)
                .clickable(role = Role.Button, onClick = onCaptureIdea).testTag("seeds_new_idea"),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Outlined.Spa, contentDescription = null, tint = GardenColors.OnGold, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.seeds_drop_in), color = GardenColors.OnGold, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
        Box(
            Modifier.size(52.dp).clip(CircleShape).border(1.dp, MM.colors.line, CircleShape)
                .clickable(role = Role.Button, onClick = onSayIdea).semantics { contentDescription = say }.testTag("seeds_say_idea"),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Outlined.Mic, contentDescription = null, tint = MM.colors.ink) }
    }
}

@Composable
private fun IdeaRow(idea: SeedIdeaUi, onSelect: (String) -> Unit, onOpen: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(18.dp))
            .background(MM.colors.surface).border(1.dp, MM.colors.line, RoundedCornerShape(18.dp))
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.seeds_open)) { onSelect(idea.id); onOpen(idea.id) }
            .padding(horizontal = 16.dp, vertical = 10.dp).testTag("seeds_idea_${idea.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(GardenColors.Gold))
        Column(Modifier.weight(1f)) {
            Text(idea.title, color = MM.colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(dateLabel(idea.createdAt), color = MM.colors.inkSecondary, fontFamily = InterFamily, fontSize = 12.sp)
        }
    }
}

@Composable
private fun SortLayout(
    state: SeedJarUiState,
    p: GardenPalette,
    onBack: () -> Unit,
    onCaptureIdea: () -> Unit,
    onTab: (SeedTab) -> Unit,
    onMove: (String, NotebookSpace) -> Unit,
    onKeep: (String) -> Unit,
    onMakeTask: (String) -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        SkyHeader(p, onBack) {}
        Column(
            Modifier.fillMaxWidth().weight(1f).background(MM.colors.background).padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SeedTabs(state, onTab)
            Text(
                stringResource(R.string.seeds_sort_explainer),
                color = MM.colors.inkSecondary, fontFamily = InterFamily, fontSize = 13.sp, lineHeight = 18.sp
            )
            if (state.toSort.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        stringResource(R.string.seeds_sort_empty),
                        color = MM.colors.ink, fontFamily = GardenSerif, fontSize = 18.sp, textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxWidth().weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(state.toSort, key = { it.id }) { item ->
                        SortCard(item, onMove, onKeep, onMakeTask)
                    }
                }
            }
        }
    }
}

/** The sky: the gradient, the top bar, and whatever the tab puts under it. */
@Composable
private fun SkyHeader(p: GardenPalette, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(0f to p.skyTop, 0.5f to p.skyMid, 1f to p.skyLow))
            .statusBarsPadding()
            .padding(bottom = 8.dp)
    ) {
        TopBar(p, onBack, subtitle = null)
        content()
    }
}

@Composable
private fun TopBar(p: GardenPalette, onBack: () -> Unit, subtitle: String?) {
    val backLabel = stringResource(R.string.seeds_back)
    Row(
        Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .clickable(role = Role.Button, onClick = onBack)
                .semantics { contentDescription = backLabel }
                .testTag("seeds_back"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, tint = p.ink)
        }
        Column(Modifier.weight(1f).padding(start = 4.dp)) {
            Text(stringResource(R.string.seeds_title), color = p.ink, fontFamily = GardenSerif, fontWeight = FontWeight.SemiBold, fontSize = 24.sp)
            subtitle?.let { Text(it, color = p.inkSoft, fontFamily = InterFamily, fontSize = 13.sp, modifier = Modifier.testTag("seeds_subtitle")) }
        }
        com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.PERSONAL, tint = p.ink)
    }
}

/**
 * The living jar on the sky, and under it the seed lifted out (its card) or a quiet hint: tap a
 * seed, or tilt the phone.
 */
@Composable
private fun JarBlock(
    state: SeedJarUiState, p: GardenPalette, onSelect: (String) -> Unit, onOpen: (String) -> Unit,
    tilt: Float, canTilt: Boolean, animate: Boolean, now: Long, modifier: Modifier
) {
    val ideas = state.ideas
    val count = ideas.size
    val selected = ideas.firstOrNull { it.id == state.selectedIdeaId }
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val width = minOf(maxWidth * 0.78f, maxHeight / JarLayout.ASPECT, 320.dp)
            LivingJar(
                ideas, selected?.id, pluralStringResource(R.plurals.seeds_jar_count, count, count), tilt, animate, now,
                onSelect = onSelect, modifier = Modifier.width(width)
            )
        }
        Spacer(Modifier.height(12.dp))
        androidx.compose.animation.AnimatedContent(
            targetState = selected, label = "lifted",
            transitionSpec = {
                (androidx.compose.animation.fadeIn(tween(if (animate) 380 else 0, delayMillis = if (animate) 260 else 0)) +
                    androidx.compose.animation.scaleIn(tween(if (animate) 380 else 0, delayMillis = if (animate) 260 else 0), initialScale = 0.92f)) togetherWith
                    androidx.compose.animation.fadeOut(tween(if (animate) 160 else 0))
            }
        ) { shown ->
            when {
                ideas.isEmpty() -> Text(
                    stringResource(R.string.seeds_empty_jar), color = p.inkSoft, fontFamily = InterFamily, fontSize = 15.sp, lineHeight = 21.sp,
                    textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )
                shown == null -> HintChip(if (canTilt && count > 1) stringResource(R.string.seeds_tilt_hint) else stringResource(R.string.seeds_tap_hint), p)
                else -> IdeaCard(shown, p, onOpen, onPutBack = { onSelect(shown.id) })
            }
        }
    }
}

@Composable
private fun HintChip(text: String, p: GardenPalette) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            text, color = p.inkSoft, fontFamily = InterFamily, fontSize = 12.sp,
            modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(p.glass).padding(horizontal = 12.dp, vertical = 6.dp).testTag("seeds_hint")
        )
    }
}

@Composable
private fun IdeaCard(idea: SeedIdeaUi, p: GardenPalette, onOpen: (String) -> Unit, onPutBack: () -> Unit) {
    val date = remember(idea.createdAt) { dateLabel(idea.createdAt) }
    val dropped = stringResource(R.string.seeds_dropped_in, date).uppercase()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(p.glass)
            .border(1.dp, p.glassLine, RoundedCornerShape(24.dp)).padding(18.dp)
    ) {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(
                dropped, color = p.inkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp, letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                idea.title, color = p.ink, fontFamily = GardenSerif, fontSize = 21.sp, lineHeight = 27.sp,
                maxLines = 3, overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(GardenColors.Gold)
                    .clickable(role = Role.Button) { onOpen(idea.id) }
                    .padding(horizontal = 22.dp)
                    .testTag("seeds_open"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    stringResource(R.string.seeds_open),
                    color = GardenColors.OnGold, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp
                )
            }
            Box(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, p.glassLine, RoundedCornerShape(22.dp))
                    .clickable(role = Role.Button, onClick = onPutBack).padding(horizontal = 18.dp).testTag("seeds_put_back"),
                contentAlignment = Alignment.Center
            ) { Text(stringResource(R.string.seeds_put_back), color = p.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp) }
        }
    }
}

/** Ideas and To sort, as a segmented control. Each segment is a 44 dp tab. */
@Composable
private fun SeedTabs(state: SeedJarUiState, onTab: (SeedTab) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(MM.colors.surface)
            .border(1.dp, MM.colors.line, RoundedCornerShape(28.dp)).padding(4.dp)
    ) {
        TabSegment(
            label = stringResource(R.string.seeds_tab_ideas, state.ideas.size),
            selected = state.tab == SeedTab.IDEAS, tag = "seeds_tab_ideas",
            modifier = Modifier.weight(1f)
        ) { onTab(SeedTab.IDEAS) }
        TabSegment(
            label = stringResource(R.string.seeds_tab_sort, state.toSort.size),
            selected = state.tab == SeedTab.TO_SORT, tag = "seeds_tab_sort",
            modifier = Modifier.weight(1f)
        ) { onTab(SeedTab.TO_SORT) }
    }
}

@Composable
private fun TabSegment(label: String, selected: Boolean, tag: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(24.dp))
            .background(if (selected) GardenColors.Gold else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            color = if (selected) GardenColors.OnGold else MM.colors.inkSecondary,
            fontFamily = InterFamily,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 14.sp
        )
    }
}

/** One note to sort: its meta line and title, the suggestion as the main button, then the chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SortCard(
    item: SeedSortUi,
    onMove: (String, NotebookSpace) -> Unit,
    onKeep: (String) -> Unit,
    onMakeTask: (String) -> Unit
) {
    val meta = stringResource(R.string.seeds_meta_line, item.kind, dayAndTime(item.createdAt))
    Column(
        Modifier.fillMaxWidth().testTag("seeds_card_${item.id}")
            .clip(RoundedCornerShape(22.dp)).background(MM.colors.surface)
            .border(1.dp, MM.colors.line, RoundedCornerShape(22.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(meta, color = MM.colors.inkSecondary, fontFamily = InterFamily, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(4.dp))
            Text(
                item.title, color = MM.colors.ink, fontFamily = GardenSerif, fontSize = 18.sp, lineHeight = 24.sp,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
        }
        when (val suggestion = item.suggestion) {
            is Suggestion.MoveTo -> PrimaryButton(
                stringResource(R.string.seeds_move_to, suggestion.space.displayName),
                "seeds_move_${suggestion.space.name}_${item.id}"
            ) { onMove(item.id, suggestion.space) }
            Suggestion.MakeTask -> PrimaryButton(stringResource(R.string.seeds_add_to_tasks), "seeds_task_${item.id}") {
                onMakeTask(item.id)
            }
            null -> Unit
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item.chipSpaces.forEach { space ->
                SpaceChip(stringResource(R.string.seeds_move_to, space.displayName), "seeds_move_${space.name}_${item.id}") {
                    onMove(item.id, space)
                }
            }
            SpaceChip(stringResource(R.string.seeds_keep_here), "seeds_keep_${item.id}") { onKeep(item.id) }
        }
    }
}

@Composable
private fun PrimaryButton(label: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(GardenColors.Gold)
            .clickable(role = Role.Button, onClick = onClick).testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = GardenColors.OnGold, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
private fun SpaceChip(label: String, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(MM.colors.surface)
            .border(1.dp, MM.colors.line, RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = MM.colors.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp)
    }
}

/** "3 Nov": the day an idea was dropped in, in the person's locale. */
private fun dateLabel(millis: Long): String =
    DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

/** "Tue 14:02". */
private fun dayAndTime(millis: Long): String =
    DateTimeFormatter.ofPattern("EEE HH:mm", Locale.getDefault()).format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
