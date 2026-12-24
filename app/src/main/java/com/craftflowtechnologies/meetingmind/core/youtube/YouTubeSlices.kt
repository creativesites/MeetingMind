package com.craftflowtechnologies.meetingmind.core.youtube

/**
 * How a video is read in time slices. One request can only return so much text, so a long video
 * is asked for a quarter of an hour at a time and the answers are joined. Pure.
 */
object YouTubeSlices {

    const val SLICE_SECONDS = 15 * 60L

    /** Sixteen slices is four hours: the most one note reads. */
    const val MAX_SLICES = 16

    /** A slice whose words stop this far before its end means the video ended inside it. */
    private const val QUIET_TAIL_SECONDS = 120L

    data class Slice(val index: Int) {
        val startSeconds: Long get() = index * SLICE_SECONDS
        val endSeconds: Long get() = startSeconds + SLICE_SECONDS
    }

    /**
     * Whether another slice should be asked for. [reachedEnd] is what the model said about this
     * slice; when it said nothing, [lastEndSeconds] (where its words stopped) decides.
     */
    fun hasMore(slice: Slice, segments: Int, reachedEnd: Boolean?, lastEndSeconds: Long): Boolean = when {
        slice.index + 1 >= MAX_SLICES -> false
        segments == 0 -> false
        reachedEnd != null -> !reachedEnd
        else -> lastEndSeconds >= slice.endSeconds - QUIET_TAIL_SECONDS
    }

    /**
     * A time the model gave, as seconds from the start of the video. A clipped request can come
     * back timed from the start of the clip; [clipRelative] says so for the whole slice.
     */
    fun absolute(seconds: Long, slice: Slice, clipRelative: Boolean): Long =
        (if (clipRelative) seconds + slice.startSeconds else seconds).coerceAtLeast(0L)

    /** True when a later slice's times can only be counted from the start of the clip. */
    fun isClipRelative(slice: Slice, firstStartSeconds: Long): Boolean =
        slice.index > 0 && firstStartSeconds < slice.startSeconds - 60L
}
