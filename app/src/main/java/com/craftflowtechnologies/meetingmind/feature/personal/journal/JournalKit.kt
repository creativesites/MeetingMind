package com.craftflowtechnologies.meetingmind.feature.personal.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.JournalUi
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The day's question at the top of today's page: one a day, the same all day. */
object JournalPrompts {
    val ALL = listOf(
        "What made today feel like today?",
        "What are you carrying that you could set down?",
        "Who did you think about today, and why?",
        "What went better than you expected?",
        "What would you like to remember about today?",
        "What is asking for your attention right now?",
        "What gave you a little energy today?",
        "What are you grateful for tonight?",
        "What surprised you today?",
        "What do you need more of this week?"
    )

    fun forDay(day: LocalDate): String = ALL[(day.toEpochDay() % ALL.size).toInt().let { if (it < 0) it + ALL.size else it }]
}

internal val DayLong: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
internal val DayShort: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
internal val DayYear: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)

/** The journal's back-and-title bar, with room for actions on the right. */
@Composable
internal fun JournalTopBar(title: String, c: JournalUi, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("journal_back")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.ink)
        }
        Text(
            title, color = c.ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 24.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { heading() }
        )
        actions()
    }
}

/** An icon action in the top bar, 48 dp. */
@Composable
internal fun JournalIconAction(icon: ImageVector, label: String, c: JournalUi, tag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp).testTag(tag)) { Icon(icon, contentDescription = label, tint = c.ink) }
}

internal enum class PillKind { GOLD, QUIET, ACCENT }

/** A rounded button: gold for the main action, quiet outline, or the accent. 48 dp tall. */
@Composable
internal fun JournalPill(
    label: String, c: JournalUi, tag: String, kind: PillKind = PillKind.QUIET, icon: ImageVector? = null,
    enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val (bg, fg) = when (kind) {
        PillKind.GOLD -> c.gold to c.onGold
        PillKind.ACCENT -> c.accent to c.onAccent
        PillKind.QUIET -> c.card.copy(alpha = 0f) to c.ink
    }
    Row(
        modifier.heightIn(min = 48.dp).clip(shape).background(if (enabled) bg else bg.copy(alpha = 0.5f))
            .then(if (kind == PillKind.QUIET) Modifier.border(1.dp, c.line, shape) else Modifier)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).testTag(tag).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp)) }
        Text(label, color = fg, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

/** A small uppercase label over a section. */
@Composable
internal fun JournalLabel(text: String, c: JournalUi, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(Locale.ENGLISH), color = c.inkSoft, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp, letterSpacing = 1.1.sp, modifier = modifier.semantics { heading() }
    )
}

/** The four moods as chips. The circled one is filled with its ink; Zuri's suggestion is dashed in words. */
@Composable
internal fun MoodChips(selected: JournalMood?, suggested: JournalMood?, c: JournalUi, tagPrefix: String, onPick: (JournalMood?) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        JournalMood.entries.forEach { m ->
            val on = m == selected
            val ink = JournalColors.moodInk(m.name, c.isDark)
            val shape = RoundedCornerShape(22.dp)
            Row(
                Modifier.heightIn(min = 44.dp).clip(shape).background(if (on) ink.copy(alpha = 0.22f) else c.chip)
                    .border(if (on) 2.dp else 1.dp, if (on) ink else c.line, shape)
                    .selectable(selected = on, role = Role.RadioButton) { onPick(if (on) null else m) }
                    .testTag("${tagPrefix}_${m.name.lowercase()}").padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(ink))
                Text(
                    if (m == suggested && !on && selected == null) "${m.label}?" else m.label,
                    color = c.ink, fontFamily = InterFamily, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, fontSize = 14.sp
                )
            }
        }
    }
}

/** A page in a list: date, title, the start of the page, its mood ink, and whether it was spoken. */
@Composable
internal fun EntryCard(entry: JournalEntry, c: JournalUi, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.fillMaxWidth().clip(shape).background(c.card).clickable(role = Role.Button, onClickLabel = "Open the page", onClick = onClick)
            .testTag("journal_entry_${entry.id}").padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(JournalColors.moodInk(entry.shownMood?.name, c.isDark)))
            Text(entry.date.format(DayShort), color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.5.sp, modifier = Modifier.weight(1f))
            if (entry.fromVoice) {
                Icon(Icons.Outlined.Mic, contentDescription = "Spoken", tint = c.inkSoft, modifier = Modifier.size(16.dp))
                entry.audio?.durationMs?.takeIf { it > 0 }?.let {
                    Text(JournalViewModel.clock(it), color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.5.sp)
                }
            }
        }
        Text(entry.title.ifBlank { entry.date.format(DayLong) }, color = c.ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (entry.writing) {
            Text("Zuri is writing this page…", color = c.accent, fontFamily = InterFamily, fontSize = 14.sp)
        } else if (entry.paragraphs.isNotEmpty()) {
            Text(entry.excerpt(), color = c.inkSoft, fontFamily = InterFamily, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** A row of small chips that wrap by scrolling sideways. */
@Composable
internal fun ChipRow(items: List<String>, c: JournalUi, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { t ->
            Text(
                t, color = c.ink, fontFamily = InterFamily, fontSize = 13.5.sp,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(c.chip).padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        Spacer(Modifier.width(4.dp))
    }
}
