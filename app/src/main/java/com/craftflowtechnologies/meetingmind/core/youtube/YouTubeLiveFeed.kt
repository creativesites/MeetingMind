package com.craftflowtechnologies.meetingmind.core.youtube

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** One line heard in the video. */
data class YouTubeLine(val startMs: Long, val text: String)

/** What the engine has really received so far. Every number the watching screen shows comes from here. */
data class YouTubeLive(
    val title: String? = null,
    val channel: String? = null,
    /** The latest lines, newest last; [lineCount] is how many have arrived in all. */
    val lines: List<YouTubeLine> = emptyList(),
    val lineCount: Int = 0,
    val moments: List<YouTubeMoment> = emptyList(),
    val toTry: List<String> = emptyList(),
    /** How far into the video the words have got. */
    val heardMs: Long = 0L,
    /** Which quarter of an hour is being read, from 1. */
    val part: Int = 1
)

/**
 * The live view of running imports, by recording id. In memory only: the work runs in this
 * process, and a screen opened after a restart simply has nothing live to show.
 */
object YouTubeLiveFeed {
    /** How many lines are kept for the screen. */
    const val KEPT_LINES = 40

    private val _all = MutableStateFlow<Map<String, YouTubeLive>>(emptyMap())
    val all: StateFlow<Map<String, YouTubeLive>> = _all.asStateFlow()

    fun publish(meetingId: String, live: YouTubeLive) = _all.update { it + (meetingId to live) }
    fun clear(meetingId: String) = _all.update { it - meetingId }
}
