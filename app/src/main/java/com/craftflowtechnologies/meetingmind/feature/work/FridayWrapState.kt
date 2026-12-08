package com.craftflowtechnologies.meetingmind.feature.work

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

import com.craftflowtechnologies.meetingmind.core.work.stats.Momentum
import com.craftflowtechnologies.meetingmind.core.work.stats.ProjectProgress
import com.craftflowtechnologies.meetingmind.core.work.stats.Streak
import com.craftflowtechnologies.meetingmind.core.work.stats.WeekWrap

/** One project's line in the Friday sweep card: whether it is opted in, and how many updates wait for review. */
data class FridaySweepRow(val projectId: String, val name: String, val enabled: Boolean, val pending: Int)

/** Everything the Friday wrap screen draws. Built from the stats, never from the screen. */
data class FridayWrapState(
    val weekStartLabel: String,
    val done: Int,
    val doneCopy: String,
    val meetingMinutes: Int,
    val otherMinutes: Int?,
    val projects: List<ProjectProgress>,
    val overdueTrend: List<Int>,
    val decisions: List<String>,
    val momentumCopy: String?,
    val streak: Int,
    val locked: Boolean,
    val sweeps: List<FridaySweepRow>
) {
    val overdueStart: Int get() = overdueTrend.firstOrNull() ?: 0
    val overdueEnd: Int get() = overdueTrend.lastOrNull() ?: 0
}

object FridayWrapStateBuilder {
    fun build(
        wrap: WeekWrap,
        momentum: Momentum,
        streak: Streak,
        locked: Boolean,
        projects: List<Pair<String, String>>,
        sweepOn: Set<String>,
        pending: Map<String, Int>
    ): FridayWrapState {
        val names = projects.toMap()
        return FridayWrapState(
            weekStartLabel = "${short(wrap.weekStart)} – ${short(wrap.weekStart.plusDays(4))}",
            done = wrap.done,
            doneCopy = doneCopy(wrap.doneDelta),
            meetingMinutes = wrap.meetingMinutes,
            otherMinutes = wrap.otherMinutes,
            projects = wrap.projects,
            overdueTrend = wrap.overdueTrend,
            decisions = wrap.decisions.map { d ->
                d.projectId?.let { names[it] }?.let { "$it · ${d.text}" } ?: d.text
            },
            momentumCopy = momentumCopy(momentum.changePercent),
            streak = streak.length,
            locked = locked,
            sweeps = projects.map { (id, name) ->
                FridaySweepRow(projectId = id, name = name, enabled = id in sweepOn, pending = pending[id] ?: 0)
            }
        )
    }

    private fun short(day: LocalDate): String = day.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))

    fun doneCopy(delta: Int): String = when {
        delta > 0 -> "$delta more than last week"
        delta < 0 -> "${-delta} fewer than last week"
        else -> "Level with last week"
    }

    fun momentumCopy(changePercent: Int?): String? = when {
        changePercent == null -> null
        changePercent > 0 -> "Up $changePercent% on last week"
        changePercent < 0 -> "Down ${-changePercent}% on last week"
        else -> "Level with last week"
    }

    /** "1 h 30 min", "14 h", "45 min": the screen's time copy. */
    fun hoursCopy(minutes: Int): String = when {
        minutes >= 60 && minutes % 60 == 0 -> "${minutes / 60} h"
        minutes >= 60 -> "${minutes / 60} h ${minutes % 60} min"
        else -> "$minutes min"
    }
}
