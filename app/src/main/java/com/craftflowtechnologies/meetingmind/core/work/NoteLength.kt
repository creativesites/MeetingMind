package com.craftflowtechnologies.meetingmind.core.work

/**
 * One recording of a note, in the note's own order. [markersMs] are the person's marks in this recording, on the
 * recording's own clock (the same clock as [com.craftflowtechnologies.meetingmind.core.database.RecordingMarkerEntity.timestampMs]).
 */
data class NoteRecordingPart(val durationMs: Long, val markersMs: List<Long>)

/**
 * What a Work note card says about the recording behind the note. [durationMs] is null when there is no recording or
 * its length is not known yet. [keyMoments] are positions as fractions 0..1 of the whole note, sorted.
 */
data class NoteLength(
    val durationMs: Long?,
    val keyMoments: List<Float>,
    val decisions: Int,
    val promises: Int
) {
    companion object {
        val NONE = NoteLength(durationMs = null, keyMoments = emptyList(), decisions = 0, promises = 0)
    }
}

/** Pure arithmetic for a note's recording length and key moments. */
object NoteLengths {
    /** The most key-moment ticks one card draws. */
    const val MAX_KEY_MOMENTS = 8

    /** The length of all parts together, or null when no part has a length. */
    fun totalDurationMs(parts: List<NoteRecordingPart>): Long? =
        parts.sumOf { it.durationMs.coerceAtLeast(0L) }.takeIf { it > 0L }

    /**
     * Each mark as a fraction 0..1 of the whole note. A part's marks are offset by the length of the parts before it, so
     * a note with two recordings places its second recording's marks after the first. Marks outside their part's length
     * are dropped. The result is sorted and distinct. When there are more than [max], they are spread evenly across the
     * sorted list, so the ticks still cover the whole recording.
     */
    fun keyMomentFractions(parts: List<NoteRecordingPart>, max: Int = MAX_KEY_MOMENTS): List<Float> {
        require(max >= 2) { "max must be at least 2" }
        val total = totalDurationMs(parts) ?: return emptyList()
        val positions = ArrayList<Long>()
        var offset = 0L
        for (part in parts) {
            val length = part.durationMs.coerceAtLeast(0L)
            if (length > 0L) part.markersMs.filter { it in 0L..length }.forEach { positions += offset + it }
            offset += length
        }
        val distinct = positions.distinct().sorted()
        val picked = if (distinct.size <= max) distinct
        else List(max) { i -> distinct[Math.round(i.toDouble() * (distinct.size - 1) / (max - 1)).toInt()] }
        return picked.map { (it.toDouble() / total.toDouble()).toFloat().coerceIn(0f, 1f) }
    }
}
