package com.craftflowtechnologies.meetingmind.ai.vad

import com.craftflowtechnologies.meetingmind.ai.transcript.SpeechRegion

/**
 * Region arithmetic for making sure nothing audible is skipped. Speech models only hear the
 * regions the voice detector returns, so a detector miss used to be a silent hole in the
 * transcript. Pure, for tests.
 */
object SpeechCoverage {

    fun speechMs(regions: List<SpeechRegion>): Long = merge(regions).sumOf { it.durationMs }

    /** All regions of both lists, merged where they touch or overlap. */
    fun union(a: List<SpeechRegion>, b: List<SpeechRegion>): List<SpeechRegion> = merge(a + b)

    /**
     * [regions] plus every loud stretch in [energetic] (ms ranges) that they do not already
     * cover by at least half, clamped to [audioMs].
     */
    fun withMissedEnergy(regions: List<SpeechRegion>, energetic: List<LongRange>, audioMs: Long): List<SpeechRegion> {
        val merged = merge(regions)
        val missed = energetic.mapNotNull { range ->
            val start = range.first.coerceIn(0L, audioMs)
            val end = (range.last + 1).coerceIn(start, audioMs)
            if (end - start <= 0) return@mapNotNull null
            val covered = merged.sumOf { r -> (minOf(r.endMs, end) - maxOf(r.startMs, start)).coerceAtLeast(0L) }
            if (covered * 2 >= end - start) null else SpeechRegion(start, end)
        }
        return merge(merged + missed)
    }

    fun merge(regions: List<SpeechRegion>): List<SpeechRegion> {
        val sorted = regions.filter { it.endMs > it.startMs }.sortedBy { it.startMs }
        val out = mutableListOf<SpeechRegion>()
        for (r in sorted) {
            val last = out.lastOrNull()
            if (last != null && r.startMs <= last.endMs) {
                out[out.lastIndex] = last.copy(endMs = maxOf(last.endMs, r.endMs), confidence = null)
            } else {
                out += r
            }
        }
        return out
    }
}
