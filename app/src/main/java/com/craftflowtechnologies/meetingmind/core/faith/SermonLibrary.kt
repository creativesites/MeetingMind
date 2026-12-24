package com.craftflowtechnologies.meetingmind.core.faith

import com.craftflowtechnologies.meetingmind.ai.faith.SermonShape
import com.craftflowtechnologies.meetingmind.core.model.Note
import org.json.JSONObject
import java.io.File

/** Note metadata keys for a sermon. "speaker" and "church" are the ones Sermon details already writes. */
object SermonKeys {
    const val PREACHER = "speaker"
    const val CHURCH = "church"
    const val GATHERING = "gathering"
    const val SERIES = "series"
    const val SHAPE = "sermonShape"
}

/** The gatherings offered before someone types their own. */
val GATHERINGS = listOf("Sunday service", "Midweek", "Home cell", "Prayer meeting", "Youth", "Conference")

/** One sermon on the church wall. Empty strings are "not said", never a made-up name. */
data class SermonEntry(
    val noteId: String,
    val title: String,
    val heldAt: Long,
    val church: String = "",
    val gathering: String = "",
    val preacher: String = "",
    val series: String = "",
    val shape: SermonShape? = null,
    /** The book of the main passage, such as "John". */
    val book: String = "",
    val reference: String = "",
    val languages: List<String> = emptyList()
) {
    companion object {
        fun of(note: Note, reference: String = "", book: String = "", languages: List<String> = emptyList()) = SermonEntry(
            noteId = note.id,
            title = note.title.ifBlank { "Sermon" },
            heldAt = note.eventDate ?: note.createdAt,
            church = note.metadata[SermonKeys.CHURCH].orEmpty().trim(),
            gathering = note.metadata[SermonKeys.GATHERING].orEmpty().trim(),
            preacher = note.metadata[SermonKeys.PREACHER].orEmpty().trim(),
            series = note.metadata[SermonKeys.SERIES].orEmpty().trim(),
            shape = SermonShape.parse(note.metadata[SermonKeys.SHAPE]),
            book = book, reference = reference, languages = languages
        )
    }
}

enum class SermonGroupBy(val title: String, val none: String) {
    CHURCH("Church", "No church named"), GATHERING("Gathering", "No gathering named"), PREACHER("Preacher", "No preacher named"),
    SERIES("Series", "Not in a series"), BOOK("Bible book", "No passage found");

    fun of(e: SermonEntry): String = when (this) {
        CHURCH -> e.church; GATHERING -> e.gathering; PREACHER -> e.preacher; SERIES -> e.series; BOOK -> e.book
    }
}

data class SermonGroup(val name: String, val sermons: List<SermonEntry>)

object SermonShelf {
    /** Groups newest first; spelling differences in case are one group; the unnamed go last. */
    fun group(sermons: List<SermonEntry>, by: SermonGroupBy): List<SermonGroup> =
        sermons.sortedByDescending { it.heldAt }
            .groupBy { by.of(it).lowercase() }
            .map { (key, list) -> SermonGroup(if (key.isEmpty()) by.none else by.of(list.first()), list) }
            .sortedWith(compareBy<SermonGroup> { it.name == by.none }.thenByDescending { it.sermons.first().heldAt })

    fun search(sermons: List<SermonEntry>, query: String): List<SermonEntry> {
        val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (words.isEmpty()) return sermons
        return sermons.filter { e ->
            val hay = listOf(e.title, e.church, e.gathering, e.preacher, e.series, e.reference).joinToString(" ").lowercase()
            words.all { it in hay }
        }
    }
}

/** What the person has told us about a church. Everything else is read from their sermons, so forgetting is real. */
data class ChurchChoices(val shape: SermonShape? = null, val names: String = "", val forgotten: Boolean = false)

/** What is usually true at one church: hints for reading its sermons, never facts to report. */
data class ChurchProfile(
    val church: String,
    val sermons: Int,
    val gatherings: List<String>,
    val preachers: List<String>,
    val languages: List<String>,
    val usualShape: SermonShape?,
    val choices: ChurchChoices = ChurchChoices()
) {
    fun hintLines(): List<String> {
        if (choices.forgotten) return emptyList()
        return buildList {
            add("Church: $church")
            if (preachers.isNotEmpty()) add("Preachers here: ${preachers.joinToString()}")
            if (languages.isNotEmpty()) add("Languages usually heard: ${languages.joinToString()}")
            if (choices.names.isNotBlank()) add("Names and words to spell like this: ${choices.names}")
        }
    }

    companion object {
        fun of(church: String, all: List<SermonEntry>, choices: ChurchChoices = ChurchChoices()): ChurchProfile {
            val here = all.filter { it.church.equals(church, ignoreCase = true) }.sortedByDescending { it.heldAt }
            fun common(pick: (SermonEntry) -> List<String>) =
                here.flatMap(pick).filter { it.isNotBlank() }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(4).map { it.key }
            // "Usually" needs more than one: a single sermon is not a habit.
            val shape = here.mapNotNull { it.shape }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.takeIf { it.value >= 2 }?.key
            return ChurchProfile(church, here.size, common { listOf(it.gathering) }, common { listOf(it.preacher) }, common { it.languages }, shape, choices)
        }
    }
}

/** The choices, in one small file. The app's backup takes the files directory, so they travel with the notes. */
class ChurchChoiceStore(private val file: File) {
    private fun read() = runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject())

    fun get(church: String): ChurchChoices {
        val o = read().optJSONObject(church.trim().lowercase()) ?: return ChurchChoices()
        return ChurchChoices(SermonShape.parse(o.optString("shape")), o.optString("names"), o.optBoolean("forgotten"))
    }

    fun set(church: String, choices: ChurchChoices) {
        val all = read().put(
            church.trim().lowercase(),
            JSONObject().put("shape", choices.shape?.key ?: "").put("names", choices.names.trim().take(300)).put("forgotten", choices.forgotten)
        )
        runCatching { file.parentFile?.mkdirs(); file.writeText(all.toString()) }
    }

    companion object {
        fun inFilesDir(filesDir: File) = ChurchChoiceStore(File(filesDir, "sermons/churches.json"))
    }
}
