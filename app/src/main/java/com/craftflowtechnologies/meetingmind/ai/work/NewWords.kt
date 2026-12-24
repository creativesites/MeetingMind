package com.craftflowtechnologies.meetingmind.ai.work

import com.craftflowtechnologies.meetingmind.core.agent.Change
import com.craftflowtechnologies.meetingmind.core.work.picture.KnowledgeJson.norm

/**
 * Which words of a note are new since it was last read. A note is cut into sentences; a change is considered only when
 * the line it came from holds a sentence that was not there before. That one rule keeps a second reading from making
 * doubles, and leaves alone whatever the person deleted, renamed or corrected after the first. Pure.
 */
object NewWords {
    private val ENDS = Regex("(?<=[.!?;])\\s+|\\n+")

    fun units(text: String): List<String> = text.split(ENDS).map(::norm).filter { it.length > 1 }

    fun encode(units: List<String>): String = units.map { it.hashCode().toUInt().toString(36) }.distinct().joinToString(" ")

    /** The sentences of [text] that were not in the reading stored as [before]. */
    fun fresh(text: String, before: String): List<String> {
        val had = before.split(' ').toSet()
        return units(text).filter { it.hashCode().toUInt().toString(36) !in had }
    }

    /** Whether the line [change] was taken from holds something new. */
    fun isNew(change: Change, fresh: List<String>): Boolean {
        val line = norm(change.source.label)
        if (line.isEmpty()) return false
        val pieces = units(change.source.label).ifEmpty { listOf(line) }
        return fresh.any { f -> line in f || f in line || pieces.any { it == f } }
    }
}

/** Whether two short lines say the same thing. Pure. */
object SameThing {
    private val FILLER = setOf("the", "a", "an", "to", "of", "for", "on", "in", "at", "and", "with", "our", "my", "their", "is", "be", "will", "by", "it", "we", "i")

    fun words(s: String): Set<String> = TidyFinders.normalize(s).split(' ').filter { it.isNotEmpty() && it !in FILLER }.toSet()

    /** 0 to 1: how many of their words the two share. */
    fun alike(a: String, b: String): Double {
        val x = words(a)
        val y = words(b)
        if (x.isEmpty() || y.isEmpty()) return if (TidyFinders.normalize(a) == TidyFinders.normalize(b)) 1.0 else 0.0
        return x.intersect(y).size.toDouble() / x.union(y).size
    }

    /** A number, or a "not", in one and not the other makes them two things however alike the rest is. */
    fun same(a: String, b: String): Boolean {
        val x = words(a)
        val y = words(b)
        val apart = (x - y) + (y - x)
        if (apart.any { w -> w.any(Char::isDigit) || w == "not" || w == "no" }) return false
        return alike(a, b) >= ALIKE
    }

    const val ALIKE = 0.75
}
