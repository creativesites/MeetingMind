package com.craftflowtechnologies.meetingmind.core.work.stats

import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import java.time.ZoneId

/*
 * Plain inputs for the Work stats brain (S5a). The pure calculators in this package take these,
 * never Room rows, so every rule can be tested with hand-made data. [WorkStatsRepository] maps the
 * rows into them. Nothing here reads the calendar or the network.
 */

/** Label for a task or item with no owner: the app's own user. */
const val YOU_LABEL = "You"

/** Label for an owner id that no longer resolves to a person. */
const val UNKNOWN_OWNER_LABEL = "Someone"

/** Severity words, highest first. Anything else (or none) counts as MEDIUM. */
val SEVERITY_ORDER: List<String> = listOf("HIGH", "MEDIUM", "LOW")

internal fun StatItem.severityLevel(): String =
    severity?.uppercase()?.takeIf { it in SEVERITY_ORDER } ?: "MEDIUM"

/** A Work project: a notebook of kind PROJECT that is not in the Trash or archived. */
data class StatProject(
    val id: String,
    val name: String,
    /** The project's own status word from its properties. "Active" when unset. */
    val status: String = "Active",
    /** Confidential projects are counted on this phone but never leave it (Friday wrap omits them when shared). */
    val confidential: Boolean = false,
    val createdAt: Long
)

/** A task, with its project ([projectId] is the task's list) and its owner. */
data class StatTask(
    val id: String,
    val projectId: String?,
    val title: String,
    /** The person who owns it. Null means the app's own user. */
    val ownerId: String?,
    val createdAt: Long,
    val doneAt: Long?,
    val dueAt: Long?
)

/** A durable work item (decision, commitment, question, risk, deadline, dependency...). */
data class StatItem(
    val id: String,
    val kind: ItemKind,
    val status: ItemStatus,
    val text: String,
    val projectId: String?,
    /** Who holds it (commitments, risks). Null means the app's own user. */
    val ownerId: String?,
    val direction: Direction?,
    val severity: String?,
    val createdAt: Long,
    val dueAt: Long?,
    /** The item this one replaced (a decision that supersedes an earlier one). */
    val supersedesId: String?,
    /** The app's own task this item is tied to, if any. */
    val taskId: String?
)

/** A recording that finished, with its length. Used for time-in-meetings. */
data class StatMeeting(val id: String, val startMs: Long, val durationMs: Long)

/** A stretch of the calendar that is taken (a meeting). Passed in by the caller; never read here. */
data class BusyInterval(val startMs: Long, val endMs: Long)

/** Everything the stats read, loaded once. [personNames] maps person id to name, excluding the app's own user. */
data class StatsSnapshot(
    val now: Long,
    val zone: ZoneId,
    val projects: List<StatProject>,
    val tasks: List<StatTask>,
    val items: List<StatItem>,
    val meetings: List<StatMeeting>,
    val personNames: Map<String, String>
)
