package com.craftflowtechnologies.meetingmind.feature.faith

import com.craftflowtechnologies.meetingmind.ui.theme.FaithGoldInk
import com.craftflowtechnologies.meetingmind.ui.theme.Line
import com.craftflowtechnologies.meetingmind.ui.theme.OnInk
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import android.app.Application
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.craftflowtechnologies.meetingmind.core.ui.rememberToday
import com.craftflowtechnologies.meetingmind.ui.theme.FaithColors
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.OutfitFamily
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.faith.FaithStore
import com.craftflowtechnologies.meetingmind.core.faith.PlanProgress
import com.craftflowtechnologies.meetingmind.core.faith.PrayerPerson
import com.craftflowtechnologies.meetingmind.core.faith.PrayerRotation
import com.craftflowtechnologies.meetingmind.core.faith.PrayerTime
import com.craftflowtechnologies.meetingmind.core.faith.ReadingPlan
import com.craftflowtechnologies.meetingmind.core.faith.ReadingPlans
import com.craftflowtechnologies.meetingmind.core.faith.ReminderSettings
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.InkSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val Gold: Color @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = com.craftflowtechnologies.meetingmind.ui.theme.FaithGold

/** Reading plans and the prayer list (PLAN_V2 F6). */
class FaithExtrasViewModel(app: Application) : AndroidViewModel(app) {
    private val store = FaithStore.get(app)
    private val prefs = UserPreferencesManager(app)
    val today: Long get() = LocalDate.now().toEpochDay()

    private val _plans = MutableStateFlow<List<PlanProgress>>(emptyList())
    val plans: StateFlow<List<PlanProgress>> = _plans.asStateFlow()
    private val _people = MutableStateFlow<List<PrayerPerson>>(emptyList())
    val people: StateFlow<List<PrayerPerson>> = _people.asStateFlow()
    private val _prayedDays = MutableStateFlow<Set<Long>>(emptySet())
    val prayedDays: StateFlow<Set<Long>> = _prayedDays.asStateFlow()
    val reminders: StateFlow<ReminderSettings> = prefs.reminderSettings.stateIn(viewModelScope, SharingStarted.Eagerly, ReminderSettings())

    init { refresh() }

    fun refresh() = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            _plans.value = store.active()
            _people.value = store.people()
            _prayedDays.value = store.prayedDays()
        }
    }

    fun start(plan: ReadingPlan) = io { store.start(plan.id, today) }
    fun stop(plan: ReadingPlan) = io { store.stop(plan.id) }
    fun setDone(plan: ReadingPlan, day: Int, done: Boolean) = io { store.setDone(plan.id, day, done) }
    /** Catch up: mark every missed day before today as read (for someone who read elsewhere). */
    fun catchUp(p: PlanProgress) = io { (0 until p.dayFor(today)).filter { it !in p.done }.forEach { store.setDone(p.plan.id, it, true) } }
    fun addPerson(name: String, note: String) = io { if (name.isNotBlank()) { store.addPerson(name, note); runCatching { kotlinx.coroutines.runBlocking { com.craftflowtechnologies.meetingmind.core.tasks.TaskReminders.repository(getApplication()).ensurePeople(listOf(name)) } } } }
    fun removePerson(p: PrayerPerson) = io { store.removePerson(p.id) }
    fun prayed(p: PrayerPerson) = io { store.markPrayed(p.id) }
    fun setReminders(s: ReminderSettings) = viewModelScope.launch { prefs.setReminderSettings(s) }

    private fun io(block: () -> Unit) = viewModelScope.launch { withContext(Dispatchers.IO) { block() }; refresh() }
}

// ---------------------------------------------------------------- screens

/**
 * Reading plans: each active plan as a path of stones climbing a dawn hill (read, today, still to
 * come), its days as rows with a real checkbox, then the plans you can start.
 */
@Composable
fun ReadingPlansScreen(vm: FaithExtrasViewModel, onNavigateBack: () -> Unit, onRead: (ScriptureReference) -> Unit, onReadDay: ((ReadingPlan, Int) -> Unit)? = null) {
    val plans by vm.plans.collectAsStateWithLifecycle()
    val c = MM.colors
    val todayDate = rememberToday()
    val today = todayDate.toEpochDay()
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    val shown = open ?: plans.firstOrNull()?.plan?.id
    Scaffold(containerColor = c.background) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 40.dp)) {
            item { Header("Reading plans", onNavigateBack) }
            plans.forEach { p ->
                item(key = "active-" + p.plan.id) {
                    PlanPathCard(p, today, expanded = shown == p.plan.id,
                        onToggleDays = { open = if (shown == p.plan.id) "" else p.plan.id },
                        onCatchUp = { vm.catchUp(p) }, onStop = { vm.stop(p.plan) })
                }
                if (shown == p.plan.id) items(p.plan.length, key = { "d-${p.plan.id}-$it" }) { d ->
                    PlanDayRow(
                        day = d, reading = ReadingPlans.describe(p.plan.days[d]), done = d in p.done, isToday = d == p.dayFor(today),
                        onOpen = { onReadDay?.invoke(p.plan, d) ?: onRead(p.plan.days[d].first()) },
                        onToggle = { vm.setDone(p.plan, d, d !in p.done) }
                    )
                }
            }
            val more = ReadingPlans.all.filter { a -> plans.none { it.plan.id == a.id } }
            if (more.isNotEmpty()) item(key = "more_head") {
                Text(
                    if (plans.isEmpty()) "Start a plan" else "More plans", color = c.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp, modifier = Modifier.padding(start = 20.dp, top = 22.dp, bottom = 10.dp).semantics { heading() }
                )
            }
            items(more.chunked(2), key = { "p-" + it.first().id }) { pair ->
                Row(Modifier.padding(horizontal = 16.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { plan -> PlanTile(plan, Modifier.weight(1f)) { vm.start(plan); open = plan.id } }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** One active plan: its name, the path of stones over a dawn hill, progress and the quiet actions. */
@Composable
private fun PlanPathCard(p: PlanProgress, today: Long, expanded: Boolean, onToggleDays: () -> Unit, onCatchUp: () -> Unit, onStop: () -> Unit) {
    val c = MM.colors
    val stones = FaithColors.stones(c.isDark)
    val (top, mid, hill) = FaithColors.pathSky(c.isDark)
    val now = p.dayFor(today)
    val behind = p.behind(today)
    val first = (now - 3).coerceAtMost(p.plan.length - 7).coerceAtLeast(0)
    val days = (first until (first + 7).coerceAtMost(p.plan.length)).toList()
    val nextUp = p.nextUnread
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(c.surface)
            .border(1.dp, c.line, RoundedCornerShape(26.dp))
    ) {
        Box(
            Modifier.fillMaxWidth().height(150.dp).background(Brush.verticalGradient(listOf(top, mid)))
                .clearAndSetSemantics { contentDescription = "${p.done.size} of ${p.plan.length} days read" }
        ) {
            Canvas(Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawPath(Path().apply {
                    moveTo(0f, h * 0.62f)
                    quadraticTo(w * 0.35f, h * 0.30f, w * 0.62f, h * 0.42f)
                    quadraticTo(w * 0.85f, h * 0.52f, w, h * 0.36f)
                    lineTo(w, h); lineTo(0f, h); close()
                }, hill)
                // The path winds up the hill, one stone a day.
                val points = days.indices.map { i ->
                    val k = if (days.size == 1) 0.5f else i / (days.size - 1f)
                    Offset(w * (0.1f + 0.8f * k), h * (0.86f - 0.42f * k) + 10.dp.toPx() * kotlin.math.sin(k * 7f))
                }
                for (i in 1 until points.size) {
                    drawLine(if (days[i] in p.done) stones.pathRead else stones.path, points[i - 1], points[i], 5.dp.toPx(), StrokeCap.Round)
                }
                points.forEachIndexed { i, pt ->
                    val d = days[i]
                    val fill = when {
                        d in p.done -> stones.read
                        d == nextUp -> c.accent
                        d < now -> stones.missed
                        else -> stones.ahead
                    }
                    if (d == nextUp) drawCircle(c.accent.copy(alpha = 0.22f), 17.dp.toPx(), pt)
                    drawOval(fill, Offset(pt.x - 12.dp.toPx(), pt.y - 8.dp.toPx()), androidx.compose.ui.geometry.Size(24.dp.toPx(), 16.dp.toPx()))
                }
            }
        }
        Column(Modifier.padding(start = 18.dp, end = 10.dp, top = 14.dp, bottom = 6.dp)) {
            Text(p.plan.name, color = c.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp)
            Text(
                "${p.done.size} of ${p.plan.length} days · ${p.percent}%" + if (behind > 0) " · $behind behind" else "",
                color = c.inkSecondary, fontFamily = InterFamily, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp)
            )
            nextUp?.let {
                Text(
                    "Next: Day ${it + 1} · ${ReadingPlans.describe(p.plan.days[it])}", color = c.ink, fontFamily = InterFamily,
                    fontWeight = FontWeight.Medium, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp)
                )
            }
            Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onToggleDays, modifier = Modifier.heightIn(min = 44.dp)) { Text(if (expanded) "Hide days" else "All days", color = c.accent) }
                if (behind > 0) TextButton(onClick = onCatchUp, modifier = Modifier.heightIn(min = 44.dp)) { Text("I've caught up", color = c.accent) }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onStop, modifier = Modifier.heightIn(min = 44.dp)) { Text("Stop", color = c.inkMuted) }
            }
        }
    }
}

/** A plan day: a real 44 dp checkbox that says which day it marks, and the reading that opens it. */
@Composable
private fun PlanDayRow(day: Int, reading: String, done: Boolean, isToday: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    val c = MM.colors
    val stones = FaithColors.stones(c.isDark)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(onClickLabel = "Read day ${day + 1}", onClick = onOpen).padding(start = 14.dp, end = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape)
                .toggleable(value = done, role = Role.Checkbox, onValueChange = { onToggle() })
                .semantics { contentDescription = "Day ${day + 1} read" },
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(26.dp).clip(CircleShape).background(if (done) stones.read else c.surface)
                    .border(1.5.dp, if (done) stones.read else if (isToday) c.accent else c.line, CircleShape),
                contentAlignment = Alignment.Center
            ) { if (done) Icon(Icons.Filled.Check, contentDescription = null, tint = c.surface, modifier = Modifier.size(16.dp)) }
        }
        Text(
            "Day ${day + 1}", color = if (isToday) c.accent else c.inkMuted, fontFamily = InterFamily,
            fontWeight = if (isToday) FontWeight.SemiBold else FontWeight.Normal, fontSize = 12.sp, modifier = Modifier.padding(start = 6.dp).width(56.dp)
        )
        Text(reading, color = if (done) c.inkMuted else c.ink, fontFamily = InterFamily, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (isToday) Text("Today", color = c.accent, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
    }
}

/** A plan you can start: a small dawn hill, its name, length and Start. */
@Composable
private fun PlanTile(plan: ReadingPlan, modifier: Modifier, onStart: () -> Unit) {
    val c = MM.colors
    val (top, mid, hill) = FaithColors.pathSky(c.isDark)
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(c.surface).border(1.dp, c.line, RoundedCornerShape(20.dp))) {
        Canvas(Modifier.fillMaxWidth().height(54.dp).background(Brush.verticalGradient(listOf(top, mid)))) {
            drawPath(Path().apply {
                moveTo(0f, size.height * 0.75f)
                quadraticTo(size.width * 0.5f, size.height * 0.25f, size.width, size.height * 0.7f)
                lineTo(size.width, size.height); lineTo(0f, size.height); close()
            }, hill)
        }
        Column(Modifier.padding(12.dp)) {
            Text(plan.name, color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${plan.length} days", color = c.inkMuted, fontFamily = InterFamily, fontSize = 12.sp)
            Text(plan.line, color = c.inkSecondary, fontFamily = InterFamily, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
            Box(
                Modifier.padding(top = 10.dp).heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(c.ink)
                    .clickable(role = Role.Button, onClickLabel = "Start ${plan.name}", onClick = onStart).padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center
            ) { Text("Start", color = c.background, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp) }
        }
    }
}

/**
 * Praying for: a shelf of candles for the last seven days (lit for each day you prayed), today's
 * people with Pray, and everyone on the list. Removing someone waits a moment with Undo.
 */
@Composable
fun PrayerListScreen(
    vm: FaithExtrasViewModel,
    onNavigateBack: () -> Unit,
    onShareCard: (com.craftflowtechnologies.meetingmind.feature.share.ShareRequest) -> Unit = {}
) {
    val c = MM.colors
    val all by vm.people.collectAsStateWithLifecycle()
    val days by vm.prayedDays.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var reminders by rememberSaveable { mutableStateOf(false) }
    // Someone just removed: hidden at once, gone for good when the Undo has passed (or the page closes).
    var removing by remember { mutableStateOf<PrayerPerson?>(null) }
    val people = all.filter { it.id != removing?.id }
    val todayDate = rememberToday()
    val today = todayDate.toEpochDay()
    val startOfToday = remember(todayDate) { todayDate.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() }
    val rotation = remember(people, today) { PrayerRotation.today(people, today) }
    val snackbar = remember { SnackbarHostState() }
    removing?.let { gone ->
        LaunchedEffect(gone.id) {
            val result = snackbar.showSnackbar("Removed ${gone.name}", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (result != SnackbarResult.ActionPerformed) vm.removePerson(gone)
            removing = null
        }
    }
    val latestRemoving by rememberUpdatedState(removing)
    DisposableEffect(Unit) { onDispose { latestRemoving?.let { vm.removePerson(it) } } }
    Scaffold(containerColor = c.background, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 40.dp)) {
            item {
                Header("Praying for", onNavigateBack) {
                    IconButton(onClick = { reminders = true }) { Icon(Icons.Filled.NotificationsNone, contentDescription = "Reminders", tint = c.ink) }
                    IconButton(onClick = { adding = true }, modifier = Modifier.testTag("prayer_add")) { Icon(Icons.Filled.Add, contentDescription = "Add someone to pray for", tint = c.ink) }
                }
            }
            item { CandleShelf(days, today) }
            if (rotation.isNotEmpty()) {
                item { SectionTitle("Today") }
                items(rotation, key = { "t-" + it.id }) { p ->
                    val done = (p.lastPrayedAt ?: 0) >= startOfToday
                    PersonRow(p, people.indexOf(p), subtitle = p.note.takeIf { it.isNotBlank() }) {
                        PrayButton(p.name, done) { vm.prayed(p) }
                    }
                }
            }
            item { SectionTitle("Everyone") }
            if (people.isEmpty()) item {
                Text(
                    "Add family, friends, your church, your city: anyone and anything you want to keep praying for.",
                    style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
            items(people, key = { it.id }) { p ->
                PersonRow(
                    p, people.indexOf(p),
                    subtitle = listOfNotNull(p.note.takeIf { it.isNotBlank() }, if (p.prayedCount == 0) "Not yet prayed for" else "Prayed ${p.prayedCount}×").joinToString(" · ")
                ) {
                    IconButton(onClick = {
                        val text = if (p.note.isNotBlank()) "${p.name}\n${p.note}" else p.name
                        val theme = "prayer for ${p.name}: ${p.note.ifBlank { "healing, strength, peace and grace" }}"
                        onShareCard(
                            com.craftflowtechnologies.meetingmind.feature.share.ShareRequest(
                                com.craftflowtechnologies.meetingmind.core.share.ShareCardContent(
                                    eyebrow = "PRAYER REQUEST", text = text, reference = null, attribution = null, quoted = false
                                ),
                                theme = theme
                            )
                        )
                    }) { Icon(Icons.Filled.Share, contentDescription = "Share a prayer card for ${p.name}", tint = c.inkMuted) }
                    IconButton(onClick = {
                        // A second removal settles the first one now.
                        removing?.let { vm.removePerson(it) }
                        removing = p
                    }) { Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove ${p.name}", tint = c.inkMuted) }
                }
            }
        }
    }
    if (adding) AddPersonDialog(onAdd = { n, note -> vm.addPerson(n, note); adding = false }, onDismiss = { adding = false })
    if (reminders) RemindersSheet(vm) { reminders = false }
}

/** Seven candles for the last seven days, lit for each day you prayed; the last four weeks below. */
@Composable
private fun CandleShelf(days: Set<Long>, today: Long) {
    val c = MM.colors
    val candle = FaithColors.candle(c.isDark)
    val (from, to) = FaithColors.prayerWash(c.isDark)
    val week = (6 downTo 0).map { today - it }
    val lit = week.count { it in days }
    val start = today - 27
    val month = (0..27).count { (start + it) in days }
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.verticalGradient(listOf(from, to))).padding(18.dp)
            .semantics(mergeDescendants = true) { contentDescription = "You prayed $lit of the last 7 days, and $month of the last 28" }
    ) {
        Text(
            if (lit == 0) "Light a candle today" else "$lit of the last 7 days", color = FaithColors.prayerInk(c.isDark),
            fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 20.sp
        )
        Text("$month of the last 28 days", color = FaithColors.prayerInkSoft(c.isDark), fontFamily = InterFamily, fontSize = 13.sp)
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            week.forEach { d ->
                val on = d in days
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Canvas(Modifier.size(width = 30.dp, height = 56.dp)) {
                        val x = size.width / 2
                        val waxTop = size.height * 0.45f
                        if (on) drawCircle(candle.glow.copy(alpha = 0.4f), 13.dp.toPx(), Offset(x, waxTop - 8.dp.toPx()))
                        drawRoundRect(
                            if (on) candle.wax else candle.waxUnlit, Offset(x - 7.dp.toPx(), waxTop),
                            androidx.compose.ui.geometry.Size(14.dp.toPx(), size.height - waxTop), androidx.compose.ui.geometry.CornerRadius(3.dp.toPx())
                        )
                        drawLine(candle.wick, Offset(x, waxTop), Offset(x, waxTop - 3.dp.toPx()), 1.5.dp.toPx())
                        if (on) {
                            val h = 12.dp.toPx()
                            val base = Offset(x, waxTop - 2.dp.toPx())
                            drawPath(Path().apply {
                                moveTo(base.x, base.y - h)
                                quadraticTo(base.x + h * 0.55f, base.y - h * 0.35f, base.x, base.y)
                                quadraticTo(base.x - h * 0.55f, base.y - h * 0.35f, base.x, base.y - h)
                                close()
                            }, candle.flame)
                            drawCircle(candle.heart, h * 0.18f, Offset(base.x, base.y - h * 0.28f))
                        }
                    }
                    Text(
                        java.time.LocalDate.ofEpochDay(d).dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale.getDefault()),
                        color = FaithColors.prayerInkSoft(c.isDark), fontFamily = InterFamily, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
        Box(Modifier.padding(top = 10.dp).fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(candle.shelf))
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        title, color = MM.colors.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 18.sp,
        modifier = Modifier.padding(start = 20.dp, top = 22.dp, bottom = 6.dp).semantics { heading() }
    )
}

@Composable
private fun PersonRow(p: PrayerPerson, index: Int, subtitle: String?, trailing: @Composable () -> Unit) {
    val c = MM.colors
    val (fill, ink) = FaithColors.face(index.coerceAtLeast(0), c.isDark)
    Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).clip(CircleShape).background(fill), contentAlignment = Alignment.Center) {
            Text(p.name.trim().take(1).uppercase(), color = ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(p.name, color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, color = c.inkSecondary, fontFamily = InterFamily, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        trailing()
    }
}

/** Pray, or Prayed once today: 44 dp, named for the person. */
@Composable
private fun PrayButton(name: String, done: Boolean, onPray: () -> Unit) {
    val c = MM.colors
    Row(
        Modifier.padding(end = 8.dp).heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(if (done) c.goldWash else c.ink)
            .clickable(enabled = !done, role = Role.Button, onClickLabel = "Pray for $name", onClick = onPray).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (done) Icon(Icons.Filled.Check, contentDescription = null, tint = c.goldInk, modifier = Modifier.size(16.dp).padding(end = 2.dp))
        Text(if (done) "Prayed" else "Pray", color = if (done) c.goldInk else c.background, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
    }
}

@Composable
private fun Header(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    val c = MM.colors
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 6.dp, end = 6.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.ink) }
        Text(
            title, color = c.ink, fontFamily = OutfitFamily, fontWeight = FontWeight.SemiBold, fontSize = 26.sp,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        actions()
        com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = com.craftflowtechnologies.meetingmind.core.model.NotebookSpace.FAITH)
    }
}

@Composable
private fun AddPersonDialog(onAdd: (String, String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = MM.colors.surface,
        title = { Text("Add to your prayer list") },
        text = {
            Column {
                OutlinedTextField(value = name, onValueChange = { name = it.replace("\n", "") }, singleLine = true, label = { Text("Who or what") }, placeholder = { Text("e.g. Mum, our church, Tom's job search") }, modifier = Modifier.fillMaxWidth().testTag("prayer_name"))
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("What to pray (optional)") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onAdd(name, note) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RemindersSheet(vm: FaithExtrasViewModel, onDismiss: () -> Unit) {
    val current by vm.reminders.collectAsState()
    var s by remember(current) { mutableStateOf(current) }
    ModalBottomSheet(onDismissRequest = { vm.setReminders(s); onDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = SurfaceBase) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp).navigationBarsPadding()) {
            Text("Reminders", fontSize = 22.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, color = Ink)
            Text("Gentle nudges, only the ones you choose. Your daily devotional has its own setting on its page.", fontSize = 13.sp, color = InkSecondary, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
            RemindersBody(s) { s = it }
            Surface(onClick = { vm.setReminders(s); onDismiss() }, shape = RoundedCornerShape(50), color = Ink, modifier = Modifier.padding(top = 10.dp, bottom = 24.dp)) {
                Text("Save", color = OnInk, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 22.dp, vertical = 11.dp))
            }
        }
    }
}

/**
 * The reminder controls themselves: prayer times, the three nudges, quiet hours. Shared by the sheet on the prayer
 * list and by the Faith group in Settings, so there is one set of controls for one set of preferences.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemindersBody(s: ReminderSettings, onChange: (ReminderSettings) -> Unit) {
    Column {
        Text("Prayer times (Daily Office)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = InkMuted, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrayerTime.entries.forEach { t ->
                val on = t in s.prayerTimes
                Surface(onClick = { onChange(s.copy(prayerTimes = if (on) s.prayerTimes - t else s.prayerTimes + t)) }, shape = RoundedCornerShape(50), color = if (on) Gold.copy(alpha = 0.14f) else OnInk, border = BorderStroke(1.dp, if (on) Gold else Line)) {
                    Text("${t.label} · %d:%02d".format(t.defaultMinutes / 60, t.defaultMinutes % 60), fontSize = 13.sp, color = if (on) FaithGoldInk else InkSecondary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
            }
        }
        Toggle("Today's reading", "At 7 pm if you haven't read yet", s.readingNudge) { onChange(s.copy(readingNudge = it)) }
        Toggle("Evening reflection", "A moment at 9 pm to notice the day", s.eveningReflection) { onChange(s.copy(eveningReflection = it)) }
        Toggle("Before meetings", "15 minutes before calendar events", s.meetingPrep) { onChange(s.copy(meetingPrep = it)) }
        Text("Quiet hours: %d:%02d – %d:%02d".format(s.quietStart / 60, s.quietStart % 60, s.quietEnd / 60, s.quietEnd % 60), fontSize = 13.sp, color = InkMuted, modifier = Modifier.padding(top = 14.dp))
        Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(21 * 60 to 7 * 60, 22 * 60 to 7 * 60, 23 * 60 to 6 * 60).forEach { (a, b) ->
                val on = s.quietStart == a && s.quietEnd == b
                Surface(onClick = { onChange(s.copy(quietStart = a, quietEnd = b)) }, shape = RoundedCornerShape(50), color = if (on) Ink else SurfaceBase, border = BorderStroke(1.dp, if (on) Ink else Line)) {
                    Text("${a / 60}:00–${b / 60}:00", fontSize = 13.sp, color = if (on) OnInk else InkSecondary, modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp))
                }
            }
        }
    }
}

@Composable
private fun Toggle(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = Ink, fontWeight = FontWeight.Medium)
            Text(sub, fontSize = 12.5.sp, color = InkSecondary)
        }
        Switch(checked = on, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = Gold))
    }
}
