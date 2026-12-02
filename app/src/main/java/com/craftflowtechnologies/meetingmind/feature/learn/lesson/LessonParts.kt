package com.craftflowtechnologies.meetingmind.feature.learn.lesson

import com.craftflowtechnologies.meetingmind.feature.learn.ConceptCard
import com.craftflowtechnologies.meetingmind.feature.learn.LessonSection
import com.craftflowtechnologies.meetingmind.feature.learn.PartState
import com.craftflowtechnologies.meetingmind.feature.learn.StarState
import com.craftflowtechnologies.meetingmind.feature.learn.StressedMoment

/*
 * Pure rules for the study studio's "The lecture in N parts" map and the stressed moments inside it.
 * No Compose here: these are unit-tested directly (LessonPartsTest).
 */

/** The concept ids a section touches: its terms, its checks and its recall question. */
fun sectionConceptIds(section: LessonSection): Set<String> =
    buildSet {
        section.terms.forEach { add(it.conceptId) }
        section.checks.forEach { check -> check.conceptId?.let(::add) }
        section.quickCheck?.conceptId?.let(::add)
    }

/**
 * Where the learner stopped: the last section (by position) that starts at or before [playheadMs].
 * Null before any playback (playhead at 0), or when no section has a start time.
 */
fun currentSectionIndex(sections: List<LessonSection>, playheadMs: Long): Int? {
    if (playheadMs <= 0L) return null
    return sections.indices
        .filter { i -> (sections[i].startMs ?: return@filter false) <= playheadMs }
        .maxOrNull()
}

/**
 * The state of one section on the parts map. Order of precedence:
 * - [PartState.CURRENT] when [isCurrent]: "You're here" wins over the section's own stars.
 * - [PartState.SOLID] when the section has concepts and every one is a solid star.
 * - [PartState.SHAKY] when any of its concepts is still getting there or worth a look.
 * - [PartState.NEW] otherwise, including a section whose concepts are all new or unknown.
 */
fun partStateOf(section: LessonSection, concepts: List<ConceptCard>, isCurrent: Boolean): PartState {
    if (isCurrent) return PartState.CURRENT
    val stars = sectionConceptIds(section).mapNotNull { id -> concepts.firstOrNull { it.id == id }?.star }
    return when {
        stars.isNotEmpty() && stars.all { it == StarState.SHINING } -> PartState.SOLID
        stars.any { it == StarState.GROWING || it == StarState.WORTH_A_LOOK } -> PartState.SHAKY
        else -> PartState.NEW
    }
}

/** One [PartState] per section, in section order. */
fun partStates(sections: List<LessonSection>, concepts: List<ConceptCard>, playheadMs: Long): List<PartState> {
    val current = currentSectionIndex(sections, playheadMs)
    return sections.mapIndexed { i, section -> partStateOf(section, concepts, isCurrent = i == current) }
}

/**
 * Splits the stressed moments by section. A section owns the moments that start inside its time range: from its
 * start to its end, or, when it has no end, to the next section's start (or the end of time). Moments that fall
 * in no section (or when no section has a start) come back in [unplaced], so the page can still show them.
 */
data class StressedBySection(val bySection: List<List<StressedMoment>>, val unplaced: List<StressedMoment>)

fun stressedBySection(sections: List<LessonSection>, moments: List<StressedMoment>): StressedBySection {
    val starts = sections.map { it.startMs }
    val ranges = sections.mapIndexed { i, section ->
        val start = section.startMs ?: return@mapIndexed null
        val nextStart = starts.drop(i + 1).filterNotNull().firstOrNull { it > start }
        start to (section.endMs ?: nextStart ?: Long.MAX_VALUE)
    }
    val placed = mutableSetOf<StressedMoment>()
    val bySection = ranges.map { range ->
        if (range == null) emptyList()
        else moments.filter { it.startMs >= range.first && it.startMs < range.second }.onEach { placed += it }
    }
    return StressedBySection(bySection, moments.filter { it !in placed })
}
