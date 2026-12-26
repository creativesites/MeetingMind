package com.craftflowtechnologies.meetingmind.core.youtube

/** The rules of the video's world: what has been found, and what was being said there. Pure. */
object VideoWorld {

    /** How long after a moment starts its lines still belong to it. */
    private const val AFTER_MS = 45_000L
    private const val BEFORE_MS = 5_000L

    /** What was actually said around [atMs], at most [max] lines. */
    fun saidAround(spoken: List<Pair<Long, String>>, atMs: Long, max: Int = 4): List<Pair<Long, String>> =
        spoken.filter { it.first >= atMs - BEFORE_MS && it.first <= atMs + AFTER_MS }.take(max)

    /** The next moment not yet found, walking on from [from] and round to the start; null when all are. */
    fun nextUnfound(moments: List<YouTubeMoment>, found: Set<Long>, from: Int): Int? =
        (1..moments.size).map { (from + it) % moments.size }.firstOrNull { moments[it].startMs !in found }

    fun allFound(moments: List<YouTubeMoment>, found: Set<Long>): Boolean =
        moments.isNotEmpty() && moments.all { it.startMs in found }
}
