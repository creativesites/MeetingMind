package com.craftflowtechnologies.meetingmind.feature.faith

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.biblestudy.TodayReading
import com.craftflowtechnologies.meetingmind.core.common.Formatters
import com.craftflowtechnologies.meetingmind.core.faith.PrayerPerson
import com.craftflowtechnologies.meetingmind.core.model.Note
import com.craftflowtechnologies.meetingmind.core.model.NotebookSpace
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference
import com.craftflowtechnologies.meetingmind.core.ui.EntryPoints
import com.craftflowtechnologies.meetingmind.core.ui.YouTubeNotesCard
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SectionHeader
import com.craftflowtechnologies.meetingmind.core.ui.mm.TextAction
import com.craftflowtechnologies.meetingmind.core.ui.rememberToday
import com.craftflowtechnologies.meetingmind.feature.importing.LocalYouTubeSheet
import com.craftflowtechnologies.meetingmind.feature.personal.garden.rememberGardenTime
import com.craftflowtechnologies.meetingmind.feature.today.companion.FaithMilestones
import com.craftflowtechnologies.meetingmind.feature.today.companion.HomeCompanionLine
import com.craftflowtechnologies.meetingmind.ui.icons.AiMark
import com.craftflowtechnologies.meetingmind.ui.theme.FaithColors
import com.craftflowtechnologies.meetingmind.ui.theme.FaithPhase
import com.craftflowtechnologies.meetingmind.ui.theme.FaithSkyPalette
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily
import com.craftflowtechnologies.meetingmind.ui.theme.rememberSystemAnimationScale
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Today's devotional as the home shows it: [written] is false until the day's devotional exists. */
data class FaithDevotionalLine(val title: String, val scripture: String?, val written: Boolean)

/** Today's verse of the day, already fetched. */
data class FaithVerseLine(val reference: String, val version: String, val text: String, val attribution: String)

/** The reading plan the person is on, as one line of progress. */
data class FaithPlanLine(
    val name: String, val reading: String, val day: Int, val length: Int, val percent: Int, val behind: Int,
    val passage: ScriptureReference
)

/**
 * What the Faith home shows (ONE_PLACE §4). Everything is optional: an empty section renders nothing,
 * and a person who has never read here sees "Start reading".
 */
data class FaithHomeState(
    val place: ScriptureReference? = null,
    val start: ScriptureReference? = null,
    val today: TodayReading? = null,
    val devotional: FaithDevotionalLine? = null,
    /** What the person is reading ("Morning and Evening"), for the quiet line under Today's devotional; null renders nothing. */
    val reading: String? = null,
    val verse: FaithVerseLine? = null,
    val versePending: Boolean = false,
    val plan: FaithPlanLine? = null,
    val prayerPeople: List<PrayerPerson> = emptyList(),
    val prayedToday: Set<Long> = emptySet(),
    val requests: List<Note> = emptyList(),
    val answered: Int = 0,
    val journeyLine: String? = null,
    val entryCount: Int = 0,
    val scripturePassages: Int = 0,
    val collections: Int = 0,
    val recent: List<Note> = emptyList(),
    /** The last seven days in faith, oldest first: the lamps along the hill. */
    val week: List<WeekDay> = emptyList()
)

data class FaithHomeActions(
    val onBack: () -> Unit = {},
    val onAssistant: () -> Unit = {},
    val onOpenBible: () -> Unit = {},
    val onRead: (ScriptureReference?) -> Unit = {},
    val onGuideToday: (ScriptureReference) -> Unit = {},
    val onOpenDevotional: () -> Unit = {},
    val onWriteDevotionalWithAi: () -> Unit = {},
    val onPray: () -> Unit = {},
    val onCircles: () -> Unit = {},
    val onReadVerse: () -> Unit = {},
    val onWriteOnVerse: () -> Unit = {},
    val onShareVerse: () -> Unit = {},
    val onTestimonies: () -> Unit = {},
    val onWrite: (RecordingType) -> Unit = {},
    val onRecordSermon: () -> Unit = {},
    val onOpenJourney: () -> Unit = {},
    val onOpenScripture: () -> Unit = {},
    val onOpenPrayerList: () -> Unit = {},
    val onPrayed: (PrayerPerson) -> Unit = {},
    val onAnswered: (Note) -> Unit = {},
    val onOpenNote: (String) -> Unit = {},
    val onDeleteNote: (Note) -> Unit = {},
    val onOpenPlans: () -> Unit = {},
    val onMarkPlanRead: () -> Unit = {},
    /** The way into the Faith world; null where the world can't be shown. */
    val onOpenWorld: (() -> Unit)? = null
)

/** The six writing tiles, in display order, with the note each one starts. Labels come from [EntryPoints]. */
internal val FaithWriteTiles = listOf(
    EntryPoints.faithWritePrayer to RecordingType.PRAYER,
    EntryPoints.faithWritePrayerRequest to RecordingType.PRAYER_REQUEST,
    EntryPoints.faithWriteBlessing to RecordingType.GRATITUDE,
    EntryPoints.faithWriteTestimony to RecordingType.TESTIMONY,
    EntryPoints.faithWriteReflection to RecordingType.REFLECTION,
    EntryPoints.faithWriteDevotional to RecordingType.DEVOTIONAL
)

/** The sky's height, from the top of the screen to where the day's sheet begins. */
private val HeroMinHeight = 470.dp

/** The foot of the sky kept clear for the hills and the week's lamps. */
private val LampRoom = 112.dp

/** How far the day's sheet rises over the hills. */
private val SheetOverlap = 28.dp

/** The page's side margin; the hero bleeds past it. */
private val Side = 16.dp

/**
 * The Faith home. The sky at this hour runs edge to edge at the top: the date, "Faith", the verse of
 * the day and the week's seven lamps along the hill. The day's sheet rises over it with the one hero,
 * the Bible (today's reading, Guide me or Just read, Continue), then today's devotional, Pray with me
 * and Circles. Everything else is quieter below, and the ways to write a note are small round tiles
 * under one "Write" heading.
 *
 * [phase] is the sky's hour (pinned in tests); [animate] off holds every motion still. [more] adds
 * the long tail (on this day, themes, photos…) behind one "More" row.
 */
@Composable
fun FaithHomeContent(
    state: FaithHomeState,
    actions: FaithHomeActions,
    modifier: Modifier = Modifier,
    createRow: (@Composable () -> Unit)? = null,
    hasMore: Boolean = false,
    phase: FaithPhase? = null,
    animate: Boolean = rememberSystemAnimationScale() > 0f,
    more: LazyListScope.() -> Unit = {}
) {
    val c = MM.colors
    val today = rememberToday()
    val hour = remember(today) { LocalTime.now().hour }
    val sky = FaithColors.sky(phase ?: FaithPhase.of(hour), c.isDark)
    val night = (phase ?: FaithPhase.of(hour)) == FaithPhase.NIGHT
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    Box(modifier.fillMaxSize().background(c.background).testTag("faith_home")) {
        LazyColumn(
            Modifier.fillMaxSize(),
            state = rememberLazyListState(),
            contentPadding = PaddingValues(start = Side, end = Side, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item(key = "top") {
                Column(Modifier.bleed(Side)) {
                    FaithHero(state, actions, sky, today, animate)
                    Column(
                        Modifier.overlapUp(SheetOverlap).fillMaxWidth()
                            .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).background(c.background)
                            .padding(horizontal = Side),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(Modifier.padding(top = 10.dp).align(Alignment.CenterHorizontally).size(width = 36.dp, height = 4.dp).clip(CircleShape).background(c.line))
                        if (night) BeforeYouSleep(actions)
                        BibleCard(state, actions, today)
                    }
                }
            }
            item(key = "devotional") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DevotionalTile(state.devotional, actions.onOpenDevotional)
                    state.reading?.let { ReadingLine(it, actions.onWriteDevotionalWithAi) }
                }
            }
            item(key = "pray_circles") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    PrayTile(actions.onPray, Modifier.weight(1f))
                    CirclesTile(actions.onCircles, Modifier.weight(1f))
                }
            }

            actions.onOpenWorld?.let { open -> item(key = "world") { WorldEntry(open) } }

            // ---- Quieter, below.
            if (state.prayerPeople.isNotEmpty() || state.requests.isNotEmpty() || state.answered > 0) {
                item(key = "praying") { PrayingFor(state, actions, today, animate) }
            }
            state.plan?.let { plan -> item(key = "plan") { PlanCard(plan, actions, animate) } }
            createRow?.let { row -> item(key = "create") { row() } }
            item(key = "write") { WriteTiles(actions.onWrite) }
            item(key = "sermon") { SermonCard(actions.onRecordSermon) }
            // The companion's line: what it has to say right now, or the week's quiet rhythm.
            item(key = "companion_line") {
                HomeCompanionLine(space = NotebookSpace.FAITH, onRecord = actions.onRecordSermon, onOpenNote = actions.onOpenNote, onOpenRecording = null)
            }
            // Sermon notes from YouTube: the same shared card as every home, with Sermon preset.
            item(key = "sermon_youtube") {
                val youTube = LocalYouTubeSheet.current
                YouTubeNotesCard(
                    onClick = { youTube.open(from = NotebookSpace.FAITH) },
                    modifier = Modifier.testTag("faith_youtube_sermon"),
                    title = "Sermon from a YouTube video",
                    benefit = "Paste a link: sermon notes, scripture and key points"
                )
            }
            item(key = "counts") { CountTiles(state, actions) }
            if (state.recent.isNotEmpty()) {
                item(key = "recent") {
                    Column {
                        SectionHeader("Recent")
                        state.recent.forEach { n -> RecentRow(n, actions) }
                    }
                }
            } else {
                item(key = "private_line") {
                    Text("Everything you write here stays on your phone.", style = MM.type.secondary, color = c.inkMuted)
                }
            }
            if (hasMore) item(key = "more_toggle") { MoreToggle(moreOpen) { moreOpen = !moreOpen } }
            if (hasMore && moreOpen) more(this)
        }
        // Private milestones (seven devotionals this month, a reading plan finished), once ever, over the page.
        FaithMilestones(
            planDone = (state.plan?.percent ?: 0) >= 100, planDays = state.plan?.length ?: 0,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

/** Draws this [overlap] higher and takes that much less room, so it lies over what comes before. */
private fun Modifier.overlapUp(overlap: Dp): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val up = overlap.roundToPx()
    layout(placeable.width, (placeable.height - up).coerceAtLeast(0)) { placeable.place(0, -up) }
}

/** Runs [side] past the list's side padding on both sides, edge to edge. */
private fun Modifier.bleed(side: Dp): Modifier = layout { measurable, constraints ->
    val extra = side.roundToPx() * 2
    val width = constraints.maxWidth + extra
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-side.roundToPx(), 0) }
}

/** The sky: the header painted on it, the verse of the day, and the week's lamps on the near hill. */
@Composable
private fun FaithHero(state: FaithHomeState, actions: FaithHomeActions, sky: FaithSkyPalette, today: LocalDate, animate: Boolean) {
    val time = rememberGardenTime(animate)
    val kept = FaithWeek.keptCount(state.week)
    Box(Modifier.fillMaxWidth().heightIn(min = HeroMinHeight)) {
        FaithSky(sky, state.week, time, Modifier.matchParentSize(), bottomInset = SheetOverlap.value)
        Column(Modifier.fillMaxWidth().statusBarsPadding().padding(bottom = SheetOverlap + LampRoom)) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Glass(sky) {
                    IconButton(onClick = actions.onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = sky.ink) }
                }
                Spacer(Modifier.weight(1f))
                Glass(sky) {
                    IconButton(onClick = actions.onAssistant, modifier = Modifier.testTag("faith_assistant")) {
                        Icon(AiMark, contentDescription = "Ask the assistant", tint = sky.ink)
                    }
                }
                Spacer(Modifier.width(8.dp))
                // The app menu with Faith first: every Faith feature, the other spaces and Settings.
                Glass(sky) { AppMenuButton(focus = NotebookSpace.FAITH, tint = sky.ink) }
            }
            Text(
                today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + today.dayOfMonth + " " +
                    today.month.getDisplayName(TextStyle.FULL, Locale.getDefault()),
                color = sky.inkSoft, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp,
                modifier = Modifier.padding(start = 22.dp, top = 14.dp)
            )
            Text(
                "Faith", color = sky.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 38.sp,
                modifier = Modifier.padding(start = 22.dp).semantics { heading() }
            )
            VerseOfTheDay(state, actions, sky)
            if (state.week.isNotEmpty()) {
                Text(
                    "Your week · $kept of ${state.week.size} days",
                    color = sky.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                    modifier = Modifier.padding(start = 22.dp, top = 18.dp)
                        .clip(RoundedCornerShape(12.dp)).background(sky.glass).padding(horizontal = 10.dp, vertical = 4.dp)
                        .semantics { contentDescription = "Your week in faith: $kept of ${state.week.size} days kept" }
                )
            }
        }
    }
}

/** A frosted circle on the sky, behind a header button. */
@Composable
private fun Glass(sky: FaithSkyPalette, content: @Composable () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(sky.glass).border(1.dp, sky.glassLine, CircleShape),
        contentAlignment = Alignment.Center
    ) { content() }
}

/** The verse of the day, set in the book face on the sky, with two glass pills. */
@Composable
private fun VerseOfTheDay(state: FaithHomeState, actions: FaithHomeActions, sky: FaithSkyPalette) {
    val verse = state.verse
    Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 18.dp).testTag("faith_verse")) {
        Text("VERSE OF THE DAY", color = sky.inkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp)
        if (verse == null) {
            Text(
                if (state.versePending) "Fetching today's verse…" else "Today's verse appears here when you're online.",
                color = sky.inkSoft, fontFamily = FrauncesFamily, fontStyle = FontStyle.Italic, fontSize = 18.sp, lineHeight = 26.sp,
                modifier = Modifier.padding(top = 6.dp)
            )
            return@Column
        }
        Text(
            "“${verse.text.trim()}”", color = sky.ink, fontFamily = FrauncesFamily, fontStyle = FontStyle.Italic,
            fontSize = 20.sp, lineHeight = 28.sp, maxLines = 4, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Read the passage", onClick = actions.onReadVerse)
        )
        Text(
            "${verse.reference} · ${verse.version}".uppercase(), color = sky.inkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp, letterSpacing = 1.sp, modifier = Modifier.padding(top = 8.dp)
        )
        if (verse.attribution.isNotBlank()) {
            Text(verse.attribution, color = sky.inkSoft, fontFamily = InterFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassPill(EntryPoints.faithVerseWrite.label, sky, actions.onWriteOnVerse, Modifier.testTag("faith_verse_write"))
            GlassPill(EntryPoints.faithVerseShare.label, sky, actions.onShareVerse, Modifier.testTag("faith_verse_share"))
        }
    }
}

@Composable
private fun GlassPill(label: String, sky: FaithSkyPalette, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(sky.glass).border(1.dp, sky.glassLine, RoundedCornerShape(22.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = sky.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
}

/** At night, before the Bible: one quiet invitation to close the day with God. */
@Composable
private fun BeforeYouSleep(actions: FaithHomeActions) {
    val c = MM.colors
    val (from, to) = FaithColors.prayerWash(c.isDark)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(from, to))).padding(18.dp)
            .testTag("faith_before_sleep"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Before you sleep", color = FaithColors.prayerInk(c.isDark), fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text(
            "Name one thing from today and give it back to God.", color = FaithColors.prayerInkSoft(c.isDark),
            fontFamily = FrauncesFamily, fontStyle = FontStyle.Italic, fontSize = 16.sp, lineHeight = 23.sp
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton("Pray now", onClick = actions.onPray)
            SecondaryButton("Write it down", onClick = { actions.onWrite(RecordingType.PRAYER) })
        }
    }
}

/**
 * The hero: today's reading (Guide me or Just read), the way into the Bible, and Continue where you
 * left off. Without a reading for today, Continue leads.
 */
@Composable
private fun BibleCard(state: FaithHomeState, actions: FaithHomeActions, today: LocalDate) {
    val c = MM.colors
    val place = state.place
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(26.dp))
            .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 10.dp).testTag("faith_bible_card")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (state.today != null) "Today's reading · " + today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()) else "Where you left off",
                color = c.inkSecondary, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, letterSpacing = 0.4.sp,
                modifier = Modifier.weight(1f)
            )
            Row(
                Modifier.heightIn(min = MMSize.minTouch).clip(RoundedCornerShape(22.dp)).clickable(role = Role.Button, onClick = actions.onOpenBible)
                    .padding(start = 12.dp, end = 4.dp).testTag("faith_bible_header"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(EntryPoints.faithBible.label, color = c.accent, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.accent, modifier = Modifier.size(20.dp))
            }
        }
        state.today?.let { reading ->
            Text(
                reading.reference.display(), color = c.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 32.sp,
                modifier = Modifier.padding(end = 8.dp)
            )
            reading.lines.firstOrNull()?.let {
                Text(it, style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(top = 4.dp, end = 8.dp))
            }
            Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton(EntryPoints.faithGuideMe.label, onClick = { actions.onGuideToday(reading.reference) }, modifier = Modifier.testTag("faith_guide_me"))
                SecondaryButton(EntryPoints.faithJustRead.label, onClick = { actions.onRead(reading.reference) }, modifier = Modifier.testTag("faith_just_read"))
            }
            HorizontalDivider(color = c.line, modifier = Modifier.padding(top = 14.dp, bottom = 4.dp, end = 8.dp))
        }
        // Continue where you left off; a first reader starts with John.
        val target = place ?: state.start
        Row(
            Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) { actions.onRead(target) }
                .testTag("faith_continue"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(c.goldWash), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Bookmark, null, tint = c.goldInk, modifier = Modifier.size(18.dp))
            }
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    if (place == null) EntryPoints.faithStartReading.label else "${EntryPoints.faithContinue.label} · ${place.display()}",
                    style = MM.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                // Only when there's nothing to read yet: under "Today's reading" it contradicted the header.
                if (place == null && state.today == null) Text("Begin with the Gospel of John", style = MM.type.secondary, color = c.inkSecondary)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = c.inkMuted, modifier = Modifier.padding(end = 6.dp))
        }
    }
}

/** Today's devotional on warm parchment, a small sun rising in its corner. */
@Composable
private fun DevotionalTile(devotional: FaithDevotionalLine?, onClick: () -> Unit) {
    val c = MM.colors
    val tile = FaithColors.devotionalTile(c.isDark)
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(tile.from, tile.to)))
            .clickable(role = Role.Button, onClick = onClick).padding(18.dp).testTag("faith_today_devotional"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(EntryPoints.faithDevotional.label, color = tile.label, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(
                devotional?.title ?: "A word for your day", color = tile.title, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp, lineHeight = 26.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)
            )
            Text(
                devotional?.scripture ?: "Scripture, a reflection and a prayer", color = tile.line, fontFamily = FrauncesFamily,
                fontStyle = FontStyle.Italic, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)
            )
        }
        Canvas(Modifier.padding(start = 12.dp).size(64.dp)) {
            val centre = Offset(size.width / 2, size.height * 0.62f)
            drawCircle(tile.artSoft, size.minDimension * 0.48f, centre)
            for (i in 0 until 7) {
                val a = Math.PI.toFloat() * (i / 6f)
                val d = Offset(-kotlin.math.cos(a), -kotlin.math.sin(a))
                drawLine(tile.art, centre + d * (size.minDimension * 0.30f), centre + d * (size.minDimension * 0.42f), 2.5.dp.toPx(), StrokeCap.Round)
            }
            drawCircle(tile.art, size.minDimension * 0.22f, centre)
        }
    }
}

/** The way into the Faith world: one quiet row, so nothing above it moves. */
@Composable
private fun WorldEntry(onClick: () -> Unit) {
    val c = MM.colors
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.surface)
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp).testTag("faith_world")
    ) {
        Text("Walk your Faith world", color = c.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
        Text("A little valley with your places in it", color = c.inkSecondary, fontFamily = InterFamily, fontSize = 13.sp)
    }
}

/** Pray with me: plum dusk, a moon and a candle. */
@Composable
private fun PrayTile(onClick: () -> Unit, modifier: Modifier) {
    val tile = FaithColors.prayTile(MM.colors.isDark)
    val candle = FaithColors.candle(MM.colors.isDark)
    ArtTile(
        tile, EntryPoints.faithPray.label, "Out loud, your way", onClick, modifier.testTag("faith_pray_with_me")
    ) {
        Canvas(Modifier.size(width = 64.dp, height = 46.dp)) {
            val moon = Offset(size.width * 0.75f, size.height * 0.3f)
            drawCircle(tile.art, 10.dp.toPx(), moon)
            drawCircle(tile.from, 8.5.dp.toPx(), moon + Offset(5.dp.toPx(), -3.dp.toPx()))
            val x = size.width * 0.25f
            drawCircle(candle.glow.copy(alpha = 0.35f), 14.dp.toPx(), Offset(x, size.height * 0.38f))
            drawRoundRect(candle.wax, Offset(x - 5.dp.toPx(), size.height * 0.5f), androidx.compose.ui.geometry.Size(10.dp.toPx(), size.height * 0.5f), androidx.compose.ui.geometry.CornerRadius(2.dp.toPx()))
            flame(candle.flame, candle.heart, Offset(x, size.height * 0.48f), 7.dp.toPx())
        }
    }
}

/** Circles: sage, three faces leaning together. */
@Composable
private fun CirclesTile(onClick: () -> Unit, modifier: Modifier) {
    val tile = FaithColors.circlesTile(MM.colors.isDark)
    ArtTile(
        tile, EntryPoints.faithCircles.label, "Pray, study and share", onClick, modifier.testTag("faith_circles")
    ) {
        Canvas(Modifier.size(width = 64.dp, height = 46.dp)) {
            val r = 12.dp.toPx()
            val y = size.height * 0.55f
            listOf(0.25f, 0.5f, 0.75f).forEachIndexed { i, k ->
                drawCircle(tile.from, r + 2.dp.toPx(), Offset(size.width * k, y - (if (i == 1) 6.dp.toPx() else 0f)))
                drawCircle(if (i == 1) tile.art else tile.artSoft, r, Offset(size.width * k, y - (if (i == 1) 6.dp.toPx() else 0f)))
            }
        }
    }
}

@Composable
private fun ArtTile(
    tile: FaithColors.Tile, title: String, line: String, onClick: () -> Unit, modifier: Modifier,
    art: @Composable () -> Unit
) {
    Column(
        modifier.heightIn(min = 148.dp).clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(tile.from, tile.to)))
            .clickable(role = Role.Button, onClick = onClick).padding(16.dp)
    ) {
        art()
        Spacer(Modifier.weight(1f).heightIn(min = 12.dp))
        Text(title, color = tile.title, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 22.sp)
        Text(line, color = tile.line, fontFamily = InterFamily, fontSize = 13.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
    }
}

/** A small candle flame with its bright heart, tip up from [base]. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.flame(flame: Color, heart: Color, base: Offset, h: Float) {
    val path = Path().apply {
        moveTo(base.x, base.y - h)
        quadraticTo(base.x + h * 0.55f, base.y - h * 0.35f, base.x, base.y)
        quadraticTo(base.x - h * 0.55f, base.y - h * 0.35f, base.x, base.y - h)
        close()
    }
    drawPath(path, flame)
    drawCircle(heart, h * 0.18f, Offset(base.x, base.y - h * 0.28f))
}

/**
 * Praying for: today's faces, each one a tap to pray (a candle lights on the face); then the open
 * requests, each with Answered.
 */
@Composable
private fun PrayingFor(state: FaithHomeState, actions: FaithHomeActions, today: LocalDate, animate: Boolean) {
    val c = MM.colors
    val candle = FaithColors.candle(c.isDark)
    Column(Modifier.testTag("faith_praying_for")) {
        SectionHeader(
            "Praying for", actionLabel = if (state.answered > 0) "${state.answered} answered" else "Prayer list",
            onAction = actions.onOpenPrayerList
        )
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(24.dp)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                state.prayerPeople.take(4).forEachIndexed { i, p ->
                    val done = p.id in state.prayedToday
                    val (fill, ink) = FaithColors.face(i, c.isDark)
                    Column(
                        Modifier.width(64.dp).clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = !done, role = Role.Button, onClickLabel = "Pray for ${p.name}") { actions.onPrayed(p) }
                            .padding(vertical = 4.dp)
                            .semantics { if (done) contentDescription = "Prayed for ${p.name} today" },
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box {
                            Box(
                                Modifier.size(52.dp).clip(CircleShape).background(fill)
                                    .then(if (done) Modifier.border(2.dp, candle.glow, CircleShape) else Modifier),
                                contentAlignment = Alignment.Center
                            ) { Text(initials(p.name), color = ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
                            if (done) CandleBadge(candle, Modifier.align(Alignment.BottomEnd), animate)
                        }
                        Text(
                            p.name, color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp)
                        )
                        Text(
                            if (done) "Prayed" else "Tap to pray", color = if (done) c.success else c.inkMuted,
                            fontFamily = InterFamily, fontSize = 11.sp, maxLines = 1
                        )
                    }
                }
                Column(
                    Modifier.width(64.dp).clip(RoundedCornerShape(16.dp)).clickable(role = Role.Button, onClickLabel = "Add someone to pray for", onClick = actions.onOpenPrayerList)
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(Modifier.size(52.dp).clip(CircleShape).border(1.5.dp, c.line, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, null, tint = c.inkSecondary)
                    }
                    Text("Add", color = c.inkSecondary, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            state.requests.take(3).forEach { r ->
                HorizontalDivider(color = c.line)
                val started = Instant.ofEpochMilli(r.createdAt).atZone(ZoneId.systemDefault()).toLocalDate()
                val days = ChronoUnit.DAYS.between(started, today).toInt()
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).clip(RoundedCornerShape(12.dp)).clickable { actions.onOpenNote(r.id) },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(r.title.ifBlank { "Prayer request" }, style = MM.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            if (days <= 0) "Started today" else "Praying for $days day${if (days == 1) "" else "s"}",
                            style = MM.type.caption, color = c.inkMuted
                        )
                    }
                    Box(
                        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.goldWash)
                            .clickable(role = Role.Button, onClickLabel = "Mark ${r.title.ifBlank { "this request" }} answered") { actions.onAnswered(r) }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) { Text("Answered", color = c.goldInk, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
                }
            }
        }
    }
}

/** A lit candle on a face: the person was prayed for today. */
@Composable
private fun CandleBadge(candle: FaithColors.Candle, modifier: Modifier, animate: Boolean) {
    val flicker = if (animate) {
        val t = rememberInfiniteTransition(label = "candle")
        val v by t.animateFloat(0.9f, 1.1f, infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "flicker")
        v
    } else 1f
    Canvas(modifier.size(22.dp).clip(CircleShape).background(MM.colors.surface)) {
        val base = Offset(size.width / 2, size.height * 0.62f)
        drawCircle(candle.glow.copy(alpha = 0.45f), size.minDimension * 0.42f * flicker, Offset(base.x, base.y - 3.dp.toPx()))
        drawRect(candle.wax, Offset(base.x - 2.5.dp.toPx(), base.y), androidx.compose.ui.geometry.Size(5.dp.toPx(), 6.dp.toPx()))
        flame(candle.flame, candle.heart, base, 8.dp.toPx() * flicker)
    }
}

private fun initials(name: String): String =
    name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).joinToString("") { it.first().uppercase() }.ifEmpty { "·" }

/** The plan: a week of stepping stones, today's breathing, and Mark read. */
@Composable
private fun PlanCard(plan: FaithPlanLine, actions: FaithHomeActions, animate: Boolean) {
    val c = MM.colors
    val stones = FaithColors.stones(c.isDark)
    val first = (plan.day - 3).coerceAtMost(plan.length - 6).coerceAtLeast(1)
    val days = (first..(first + 6).coerceAtMost(plan.length)).toList()
    val pulse = if (animate) {
        val t = rememberInfiniteTransition(label = "stone")
        val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
        v
    } else 0.5f
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(24.dp))
            .clickable(onClickLabel = "Open reading plans", onClick = actions.onOpenPlans).padding(18.dp).testTag("faith_reading_plan")
    ) {
        Text("Reading plan · ${plan.name}", color = c.inkSecondary, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        Text(plan.reading, color = c.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, modifier = Modifier.padding(top = 2.dp))
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp).drawBehind {
                drawLine(stones.path, Offset(14.dp.toPx(), size.height / 2), Offset(size.width - 14.dp.toPx(), size.height / 2), 3.dp.toPx(), StrokeCap.Round)
            }.clearAndSetSemantics { contentDescription = "Day ${plan.day} of ${plan.length}" },
            horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically
        ) {
            days.forEach { d ->
                val isToday = d == plan.day
                val fill = when {
                    d < plan.day -> stones.read
                    isToday -> c.accent
                    d <= plan.day + plan.behind -> stones.missed
                    else -> stones.ahead
                }
                val ink = when {
                    d < plan.day -> c.surface
                    isToday -> c.onAccent
                    else -> c.inkSecondary
                }
                Box(
                    Modifier.size(32.dp).drawBehind {
                        if (isToday) drawCircle(fill.copy(alpha = 0.18f + 0.12f * pulse), size.minDimension / 2 + (3 + 4 * pulse).dp.toPx())
                    }.clip(CircleShape).background(fill),
                    contentAlignment = Alignment.Center
                ) { Text(d.toString(), color = ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
            }
        }
        Row(Modifier.padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Day ${plan.day} of ${plan.length} · ${plan.percent}%" + if (plan.behind > 0) " · ${plan.behind} behind" else "",
                style = MM.type.caption, color = c.inkMuted, modifier = Modifier.weight(1f)
            )
            Box(
                Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.accentWash)
                    .clickable(role = Role.Button, onClick = actions.onMarkPlanRead).padding(horizontal = 16.dp).testTag("plan_mark_read"),
                contentAlignment = Alignment.Center
            ) { Text("Mark read", color = c.accent, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
        }
    }
}

/** Six round tiles that only start a note, three to a row. */
@Composable
private fun WriteTiles(onWrite: (RecordingType) -> Unit) {
    val c = MM.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.testTag("faith_write")) {
        Text("Write", color = c.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, modifier = Modifier.semantics { heading() })
        FaithWriteTiles.chunked(3).forEachIndexed { row, three ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                three.forEachIndexed { col, (entry, type) ->
                    val (fill, ink) = FaithColors.face(row * 3 + col, c.isDark)
                    Column(
                        Modifier.weight(1f).heightIn(min = 104.dp).clip(RoundedCornerShape(20.dp)).background(c.surface)
                            .border(1.dp, c.line, RoundedCornerShape(20.dp)).clickable(role = Role.Button) { onWrite(type) }
                            .padding(horizontal = 8.dp, vertical = 12.dp).testTag("faith_write_" + type.name.lowercase()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(Modifier.size(42.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
                            Icon(faithIcon(type), null, tint = ink, modifier = Modifier.size(20.dp))
                        }
                        Text(
                            entry.label, color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 17.sp,
                            textAlign = TextAlign.Center, maxLines = 2, modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

/** Sunday's card: record the sermon and keep it all. */
@Composable
private fun SermonCard(onRecord: () -> Unit) {
    val c = MM.colors
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(24.dp)).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Sermon", color = c.inkSecondary, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(
                "Scripture, key points and notes, gathered for you", color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium,
                fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 2.dp, end = 10.dp)
            )
        }
        Row(
            Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.ink).clickable(role = Role.Button, onClick = onRecord)
                .padding(start = 12.dp, end = 16.dp).testTag("faith_record_sermon"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Mic, null, tint = c.background, modifier = Modifier.size(18.dp))
            Text(
                EntryPoints.faithRecordSermon.label, color = c.background, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp)
            )
        }
    }
}

/** Your journey, scripture in your notes and testimonies, as three small counts. */
@Composable
private fun CountTiles(state: FaithHomeState, actions: FaithHomeActions) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (state.entryCount > 0) {
            CountTile(state.entryCount.toString(), "Your journey", state.journeyLine, actions.onOpenJourney, Modifier.weight(1f).testTag("faith_journey"))
        }
        if (state.scripturePassages > 0 || state.collections > 0) {
            CountTile(
                state.scripturePassages.toString(), "Scripture in notes",
                if (state.collections > 0) "${state.collections} collection${if (state.collections == 1) "" else "s"}" else null,
                actions.onOpenScripture, Modifier.weight(1f).testTag("faith_scripture")
            )
        }
        CountTile(null, EntryPoints.faithTestimonies.label, "Answered prayer", actions.onTestimonies, Modifier.weight(1f).testTag("faith_testimonies"))
    }
}

@Composable
private fun CountTile(count: String?, label: String, line: String?, onClick: () -> Unit, modifier: Modifier) {
    val c = MM.colors
    Column(
        modifier.heightIn(min = 108.dp).clip(RoundedCornerShape(20.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(14.dp)
    ) {
        if (count != null) {
            Text(count, color = c.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 30.sp)
        } else {
            Box(Modifier.size(30.dp).clip(CircleShape).background(c.goldWash), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Star, null, tint = c.gold, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.weight(1f).heightIn(min = 6.dp))
        Text(label, color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, maxLines = 2)
        line?.let { Text(it, color = c.inkMuted, fontFamily = InterFamily, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    }
}

@Composable
private fun RecentRow(note: Note, actions: FaithHomeActions) {
    val c = MM.colors
    val date = note.eventDate ?: note.createdAt
    val title = note.title.ifBlank { note.workflow.displayName }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clip(RoundedCornerShape(14.dp)).clickable { actions.onOpenNote(note.id) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(c.goldWash), contentAlignment = Alignment.Center) {
            Icon(faithIcon(note.workflow), null, tint = c.goldInk, modifier = Modifier.size(MMSize.iconSmall))
        }
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(title, style = MM.type.bodyStrong, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(note.workflow.displayName + " · " + Formatters.formatDateRelative(date), style = MM.type.caption, color = c.inkMuted)
        }
        IconButton(onClick = { actions.onDeleteNote(note) }, modifier = Modifier.size(MMSize.minTouch)) {
            Icon(Icons.Rounded.DeleteOutline, "Delete $title", tint = c.inkMuted, modifier = Modifier.size(MMSize.iconSmall))
        }
    }
}

/** "Reading: Morning and Evening · Write one with AI": quiet, one line, under Today's devotional. */
@Composable
internal fun ReadingLine(name: String, onWriteWithAi: () -> Unit) {
    val c = MM.colors
    Row(Modifier.fillMaxWidth().padding(horizontal = MM.space.xs).testTag("faith_reading_line"), verticalAlignment = Alignment.CenterVertically) {
        Text("Reading: $name", style = MM.type.caption, color = c.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Text(" · ", style = MM.type.caption, color = c.inkMuted)
        TextAction("Write one with AI", onClick = onWriteWithAi, modifier = Modifier.testTag("faith_write_ai"))
    }
}

/** The "More" row that opens the long tail. Used by the screen wrapper. */
@Composable
internal fun MoreToggle(open: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextAction(if (open) "Fewer" else "More", onToggle, modifier = Modifier.testTag("faith_more"))
        Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = MM.colors.accent)
    }
}
