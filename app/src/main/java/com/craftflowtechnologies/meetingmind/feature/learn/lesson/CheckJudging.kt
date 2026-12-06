package com.craftflowtechnologies.meetingmind.feature.learn.lesson

import com.craftflowtechnologies.meetingmind.feature.learn.MarkResult
import kotlin.math.abs

/*
 * Pure judging for the study studio's checks: a typed number (WORKED), an ordering (ORDER). Written answers are
 * marked by the AnswerMarker in the view model, not here.
 */

/** What a typed number is worth against the model answer. */
sealed interface NumberJudgement {
    /** Nothing typed yet. */
    data object Empty : NumberJudgement

    /** Typed, but not a number ("6 mM" is read as nothing; the unit field carries the unit). */
    data object NotANumber : NumberJudgement

    data class Right(val value: Double) : NumberJudgement

    data class Wrong(val value: Double) : NumberJudgement
}

/**
 * Reads a learner's number. Accepts a comma as the decimal mark and spaces as thousands separators ("1 200,5").
 * Returns null when the text is not, wholly, a number.
 */
fun parseNumber(input: String): Double? {
    val cleaned = input.trim().replace(" ", "").replace(',', '.')
    if (cleaned.isEmpty()) return null
    if (!cleaned.matches(Regex("""[+-]?(\d+\.?\d*|\.\d+)"""))) return null
    return cleaned.toDoubleOrNull()
}

/**
 * Checks [input] against [expected]. Right when within [tolerance] of it (an exact match when no tolerance is
 * given, to within floating-point noise).
 */
fun judgeNumber(input: String, expected: Double, tolerance: Double?): NumberJudgement {
    if (input.isBlank()) return NumberJudgement.Empty
    val value = parseNumber(input) ?: return NumberJudgement.NotANumber
    val allowed = tolerance ?: 1e-9
    return if (abs(value - expected) <= allowed) NumberJudgement.Right(value) else NumberJudgement.Wrong(value)
}

/**
 * Checks a learner's ordering. [shown] is the list as the learner saw it (shuffled), [picked] the indices into
 * [shown] in the order the learner tapped them, and [correct] the right order. True only when every item is
 * placed and each position matches.
 */
fun judgeOrder(shown: List<String>, picked: List<Int>, correct: List<String>): Boolean {
    if (picked.size != correct.size || picked.size != shown.size) return false
    return picked.mapIndexed { position, index -> shown.getOrNull(index) == correct[position] }.all { it }
}

/** Reads the saved order ("2,0,1") back into indices. Anything out of range or repeated is dropped. */
fun parseOrder(saved: String, size: Int): List<Int> {
    val seen = mutableSetOf<Int>()
    return saved.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it in 0 until size && seen.add(it) }
}

/** The saved form of an order, for rememberSaveable. */
fun encodeOrder(picked: List<Int>): String = picked.joinToString(",")

/** Where a marking stands for one written check. [selfCheck] is set when no marker is wired: the rubric is the check. */
data class CheckMarkState(
    val loading: Boolean = false,
    val result: MarkResult? = null,
    val error: String? = null,
    val selfCheck: Boolean = false
)
