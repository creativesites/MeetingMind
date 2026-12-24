package com.craftflowtechnologies.meetingmind.core.work

import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

/** A past meeting's title and the project its note is in. */
data class FiledMeeting(val meetingId: String, val title: String, val projectId: String?)

/**
 * Which project a meeting that keeps happening belongs to. It is worked out from where the person put the last ones,
 * so there is nothing to set up, and moving one to another project is all it takes to change it.
 */
object RepeatMeetings {
    /** How many in a row must have gone to the same project before it is offered. */
    const val NEEDED = 2
    private val months = "jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec"
    private val dates = Regex("""\b(\d{1,4}([/.:-]\d{1,4})*(st|nd|rd|th)?|($months)[a-z]*|(mon|tues|wednes|thurs|fri|satur|sun)day|week|wk|no|part)\b""")

    /** "Weekly sync · 14 May" and "Weekly sync #12" are the same meeting. */
    fun key(title: String): String = title.substringAfter(" · ", title).ifBlank { title }.let { kept ->
        // A title of the form "Kind · Title" keeps its second half, unless that half is only a date.
        val plain = clean(kept)
        if (plain.length >= 3) plain else clean(title)
    }

    private fun clean(s: String) = s.lowercase(Locale.ROOT).replace(dates, " ").replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    /** [past] is newest first. Null unless the last [NEEDED] with this name all went to one project. */
    fun projectFor(title: String, past: List<FiledMeeting>, exceptId: String? = null): String? {
        val key = key(title).takeIf { it.length >= 3 } ?: return null
        val last = past.filter { it.meetingId != exceptId && it.projectId != null && key(it.title) == key }.take(NEEDED)
        return if (last.size < NEEDED) null else last.map { it.projectId }.distinct().singleOrNull()
    }

    /** The project's id and name, for a meeting that is not in one yet. */
    suspend fun suggest(database: MeetMindDatabase, title: String, meetingId: String? = null): Pair<String, String>? = withContext(Dispatchers.IO) {
        projectFor(title, database.workDao().filedMeetings(PAST), meetingId)?.let { id -> database.notebookDao().getById(id)?.let { id to it.name } }
    }

    private const val PAST = 300
}
