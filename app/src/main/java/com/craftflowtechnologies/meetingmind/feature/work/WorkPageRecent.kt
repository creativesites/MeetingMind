package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.model.MeetingStatus
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.work.WorkTypeNames
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveDot
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveRowAction
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/**
 * Recent Work recordings, in every state: the fix for "I recorded a work meeting and there is nothing there".
 * Before this, Work listed a recording only once it needed the person (to review, failed, a follow-up), so one being
 * recorded, being written up, saved for later, or finished with nothing to check showed nowhere. Each row says where
 * the recording is and opens the right place. Shared by the Work page's home and the Work Home (ProfessionalHome).
 */
object WorkRecent {
    /** Rows a home shows. */
    const val SHOWN = 4
    /** How far back a home looks. */
    const val DAYS = 14
    /** Rows read from the database, before the window and the cap. */
    const val READ = 12

    /** Work types, plus the general and custom recordings Work treats as its own (see WorkRepository.observeToReview). */
    val types: List<String> = WorkTypeNames + listOf(RecordingType.GENERAL.name, RecordingType.CUSTOM.name)

    enum class Kind { RECORDING, WRITING, SAVED, TO_REVIEW, READY, NEEDS_YOU }

    data class Row(val meetingId: String, val noteId: String?, val title: String, val kind: Kind, val line: String)

    fun kindOf(status: String, reviewed: Boolean, toReview: Boolean): Kind = when (status) {
        MeetingStatus.RECORDING.name -> Kind.RECORDING
        MeetingStatus.SAVED.name -> Kind.SAVED
        MeetingStatus.READY.name -> if (toReview && !reviewed) Kind.TO_REVIEW else Kind.READY
        MeetingStatus.ERROR.name, MeetingStatus.MODEL_REQUIRED.name -> Kind.NEEDS_YOU
        else -> Kind.WRITING // QUEUED, PROCESSING
    }

    /** What one recording's row says. [progress] is its processing job's percentage, when one is running. */
    fun rowOf(m: MeetingEntity, progress: Int?, toReview: Boolean, now: Long): Row {
        val kind = kindOf(m.status, m.reviewedAt != null, toReview)
        val line = when (kind) {
            Kind.RECORDING -> "Recording now"
            Kind.WRITING -> if (progress != null && progress in 1..99) "Writing your notes · $progress%" else "Writing your notes"
            Kind.SAVED -> "Notes not made yet · tap to make them"
            Kind.TO_REVIEW -> "Ready · check its tasks and decisions"
            Kind.READY -> listOfNotNull(dayLabel(m.createdAt, now), minutes(m.durationMs)).joinToString(" · ")
            Kind.NEEDS_YOU -> if (m.status == MeetingStatus.MODEL_REQUIRED.name) "Needs a model to make notes · the audio is safe" else "Didn't finish · tap to try again"
        }
        return Row(m.id, m.noteId, m.title.ifBlank { "Untitled recording" }, kind, line)
    }

    /** The rows a home shows: the newest [SHOWN] from the last [DAYS] days, whatever their state. */
    fun rows(meetings: List<MeetingEntity>, progress: Map<String, Int>, toReview: Set<String>, now: Long): List<Row> =
        meetings.asSequence()
            .filter { now - it.createdAt <= DAYS * DAY_MS }
            .sortedByDescending { it.createdAt }
            .distinctBy { it.id }
            .take(SHOWN)
            .map { rowOf(it, progress[it.id], it.id in toReview, now) }
            .toList()

    /**
     * Where a row opens. One to review opens the Wrap-up; every other row opens the recording route (onOpenProcessing,
     * the same one DeepTarget.Recording uses), which shows progress while it works, Make notes or Try again when it
     * waits, and the notes once it is ready. Both Work homes route the same way.
     */
    enum class Target { WRAP_UP, PROCESSING }

    fun targetOf(row: Row): Target = if (row.kind == Kind.TO_REVIEW) Target.WRAP_UP else Target.PROCESSING

    private fun minutes(ms: Long): String? = (ms / 60_000).takeIf { it > 0 }?.let { "$it min" }

    private const val DAY_MS = 86_400_000L
}


/** The Recent section: a label with All, then the rows. Draws nothing when there are no rows. */
@Composable
fun WorkRecentSection(rows: List<WorkRecent.Row>, onOpen: (WorkRecent.Row) -> Unit, onAll: () -> Unit, modifier: Modifier = Modifier) {
    // Nothing recent draws nothing: a new person's home shows no empty card.
    if (rows.isEmpty()) return
    Column(modifier.fillMaxWidth().testTag("work_recent"), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AliveLabel("Recent", Modifier.weight(1f))
            AliveRowAction("All", onAll)
        }
        WorkRecentCard(rows, onOpen)
    }
}

/**
 * The rows themselves, stateless, for any home and for screenshots. Each row has a status dot, its title and state,
 * and on the right a small waveform: the recording's bars, in the colour of its state.
 */
@Composable
fun WorkRecentCard(rows: List<WorkRecent.Row>, onOpen: (WorkRecent.Row) -> Unit, modifier: Modifier = Modifier) {
    AliveCard(modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)) {
        rows.forEach { r ->
            val tint = stateColor(r.kind)
            Row(
                Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch)
                    .clickable(role = Role.Button, onClick = { onOpen(r) })
                    .padding(horizontal = MM.space.s, vertical = MM.space.s)
                    .testTag("work_recent_${r.meetingId}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MM.space.m)
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MM.space.xs)) {
                        AliveDot(tint, size = 8.dp)
                        Text(r.title, style = MM.type.bodyStrong, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    }
                    Text(
                        r.line, style = MM.type.caption, color = MM.colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = MM.space.xs, start = MM.space.m)
                    )
                }
                Waveform(seed = r.meetingId, color = tint, active = r.kind == WorkRecent.Kind.WRITING || r.kind == WorkRecent.Kind.RECORDING)
            }
        }
    }
}

/** The state colour of a recording: red while recording, accent while writing, green when ready, amber when it needs you. */
@Composable
private fun stateColor(kind: WorkRecent.Kind): Color {
    val c = MM.colors
    return when (kind) {
        WorkRecent.Kind.RECORDING -> c.recording
        WorkRecent.Kind.WRITING, WorkRecent.Kind.TO_REVIEW -> c.accent
        WorkRecent.Kind.SAVED -> c.inkSecondary
        WorkRecent.Kind.READY -> c.success
        WorkRecent.Kind.NEEDS_YOU -> c.warning
    }
}

/**
 * A waveform of bars for one recording. The heights come from the recording's id, so a row keeps its shape from one
 * visit to the next. Active rows (writing, recording) draw their bars in full colour; the rest are faint.
 */
@Composable
private fun Waveform(seed: String, color: Color, active: Boolean) {
    val bars = remember(seed) { waveHeights(seed) }
    Canvas(Modifier.size(width = 56.dp, height = 28.dp)) {
        val n = bars.size
        val gap = size.width / (n * 2f)
        val barW = gap
        bars.forEachIndexed { i, h ->
            val x = gap / 2f + i * gap * 2f
            val bh = size.height * h
            drawRoundRect(
                color = if (active) color else color.copy(alpha = 0.45f),
                topLeft = Offset(x, (size.height - bh) / 2f),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

/** Bar heights, 0.2 to 1, for a seed. Pure, so the same recording always draws the same shape. */
internal fun waveHeights(seed: String, count: Int = 12): List<Float> {
    var h = seed.hashCode()
    return List(count) {
        h = h * 1103515245 + 12345
        0.2f + ((h ushr 8) and 0xFF) / 255f * 0.8f
    }
}
