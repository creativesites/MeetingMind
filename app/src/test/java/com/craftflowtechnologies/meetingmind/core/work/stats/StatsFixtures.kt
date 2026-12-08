package com.craftflowtechnologies.meetingmind.core.work.stats

import com.craftflowtechnologies.meetingmind.core.work.Direction
import com.craftflowtechnologies.meetingmind.core.work.ItemKind
import com.craftflowtechnologies.meetingmind.core.work.ItemStatus
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/** Shared fixtures. Tuesday 8 December 2026, noon UTC, so weeks start on Monday 7 December. */
internal val UTC_ZONE: ZoneId = ZoneOffset.UTC
internal val TODAY: LocalDate = LocalDate.of(2026, 12, 8)
internal val NOW: Long = ms(TODAY, 12)

internal fun day(month: Int, dayOfMonth: Int): LocalDate = LocalDate.of(2026, month, dayOfMonth)

internal fun ms(date: LocalDate, hour: Int = 12): Long =
    date.atTime(hour, 0).atZone(UTC_ZONE).toInstant().toEpochMilli()

internal fun project(
    id: String = "p",
    name: String = "Atlas",
    status: String = "Active",
    confidential: Boolean = false,
    createdAt: Long = ms(day(11, 1))
) = StatProject(id, name, status, confidential, createdAt)

internal fun task(
    id: String,
    projectId: String? = "p",
    ownerId: String? = null,
    createdAt: Long = ms(day(11, 20)),
    doneAt: Long? = null,
    dueAt: Long? = null
) = StatTask(id, projectId, id, ownerId, createdAt, doneAt, dueAt)

internal fun item(
    id: String,
    kind: ItemKind,
    status: ItemStatus = ItemStatus.OPEN,
    text: String = id,
    projectId: String? = "p",
    ownerId: String? = null,
    direction: Direction? = null,
    severity: String? = null,
    createdAt: Long = ms(day(11, 20)),
    dueAt: Long? = null,
    supersedesId: String? = null,
    taskId: String? = null
) = StatItem(id, kind, status, text, projectId, ownerId, direction, severity, createdAt, dueAt, supersedesId, taskId)

/** A hand-made [ProjectStats] for the health and skyline rules. Percent is derived from done / scope. */
internal fun stats(
    projectId: String = "p",
    name: String = "Atlas",
    status: String = "Active",
    scope: Int = 10,
    done: Int = 5,
    overdue: Int = 0,
    settled: Int = 0,
    high: Int = 0,
    questionAgeDays: Int? = null,
    ageDays: Int = 60,
    recentActivity: Int = 0
): ProjectStats = ProjectStats(
    projectId = projectId,
    name = name,
    status = status,
    confidential = false,
    ageDays = ageDays,
    scope = scope,
    done = done,
    percent = if (scope == 0) 0 else Math.round(done * 100.0 / scope).toInt(),
    openTasks = scope - done,
    overdue = overdue,
    settledButOpen = settled,
    decisionsThisWeek = 0,
    risksBySeverity = mapOf("HIGH" to high, "MEDIUM" to 0, "LOW" to 0),
    openQuestions = questionAgeDays?.let { listOf(OpenQuestion("q", "Why?", it)) } ?: emptyList(),
    owners = emptyList(),
    weekly = emptyList(),
    nextDeadline = null,
    recentActivity = recentActivity
)
