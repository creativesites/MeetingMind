package com.craftflowtechnologies.meetingmind.feature.work.town

import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectPictureRepository
import com.craftflowtechnologies.meetingmind.core.work.picture.ProjectState
import com.craftflowtechnologies.meetingmind.core.work.picture.RowKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** What the town shows, as the JSON its page reads (assets/town/data.js). Nothing here leaves the phone. */
object TownSnapshot {
    const val MAX_PROJECTS = 12
    const val MAX_TASKS = 80
    const val MAX_NOTES = 5

    suspend fun load(
        database: MeetMindDatabase,
        repository: ProjectPictureRepository = ProjectPictureRepository(database),
        zone: ZoneId = ZoneId.systemDefault(),
        now: Long = System.currentTimeMillis()
    ): JSONObject = withContext(Dispatchers.IO) {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val states = repository.projects().take(MAX_PROJECTS).mapNotNull { repository.state(it.id) }
        // The houses have room for four: what changed comes first, then the most recently used.
        val ordered = states.sortedWith(compareByDescending<ProjectState> { it.news?.seen == false }.thenByDescending { it.project.updatedAt })
        val ids = states.map { it.project.id }.toSet()
        val people = database.workDao().allPeople().associate { it.id to it.name }
        fun day(at: Long) = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()

        val all = database.taskDao().exportAll().filter { it.deletedAt == null && (it.listId in ids || it.space == "WORK") }
        val open = all.filter { it.doneAt == null }.sortedBy { it.dueAt ?: Long.MAX_VALUE }.take(MAX_TASKS)
        val done = all.filter { t -> t.doneAt != null && day(t.doneAt).isAfter(today.minusDays(30)) }
        val tasks = JSONArray()
        (open + done).forEach { t ->
            tasks.put(
                JSONObject().put("id", t.id).put("title", t.title).put("project", t.listId.orEmpty())
                    .put("person", if (t.waitingOn) t.personId ?: "someone" else JSONObject.NULL)
                    .put("due", t.dueAt?.let { day(it).toString() } ?: JSONObject.NULL)
                    .put("done", t.doneAt != null)
                    .put("doneAt", t.doneAt?.let { day(it).toString() } ?: JSONObject.NULL)
            )
        }

        val owing = open.filter { it.waitingOn }.mapNotNull { it.personId }.distinct()
        val notes = states.flatMap { s -> s.notes.map { it to s.project.id } }.sortedByDescending { it.first.updatedAt }

        JSONObject()
            .put("projects", JSONArray().also { a -> ordered.forEach { a.put(project(it, today, zone)) } })
            .put("tasks", tasks)
            .put("people", JSONArray().also { a ->
                (owing + "someone").filter { it == "someone" && open.any { t -> t.waitingOn && t.personId == null } || it in people }
                    .forEach { id -> a.put(JSONObject().put("id", id).put("name", people[id] ?: "Someone")) }
            })
            .put("notes", JSONArray().also { a ->
                notes.take(MAX_NOTES).forEach { (n, projectId) ->
                    a.put(
                        JSONObject().put("id", n.id).put("title", ProjectPictureRepository.title(n)).put("project", projectId)
                            .put("words", n.plainText.split(Regex("\\s+")).count { it.isNotBlank() })
                    )
                }
            })
            .put("noteCount", notes.size)
            .put("streak", streak(done.mapNotNull { it.doneAt }.map(::day).toSet(), today))
    }

    /** Days in a row with something finished, ending today or yesterday. */
    fun streak(days: Set<LocalDate>, today: LocalDate): Int {
        var d = if (today in days) today else today.minusDays(1)
        var n = 0
        while (d in days) { n++; d = d.minusDays(1) }
        return n
    }

    private fun project(s: ProjectState, today: LocalDate, zone: ZoneId): JSONObject {
        val work = s.rows.filter { it.kind == RowKind.TASK || it.kind == RowKind.PROMISE }
        val done = work.count { it.done }
        val overdue = work.count { !it.done && it.dueAt != null && Instant.ofEpochMilli(it.dueAt).atZone(zone).toLocalDate().isBefore(today) }
        val clash = s.picture.disagreements
        val risks = s.rows.count { it.kind == RowKind.RISK && !it.done }
        val news = s.news?.takeIf { !it.seen }
        val (health, why) = when {
            overdue > 0 -> "late" to "$overdue overdue"
            clash > 0 -> "risk" to if (clash == 1) "your notes disagree" else "$clash disagreements"
            risks > 0 -> "risk" to if (risks == 1) "1 risk" else "$risks risks"
            else -> "good" to ""
        }
        return JSONObject()
            .put("id", s.project.id).put("name", s.project.name).put("short", short(s.project.name))
            .put("color", s.project.colorHex ?: JSONObject.NULL)
            .put("done", done).put("total", work.size).put("pct", if (work.isEmpty()) 0.0 else done.toDouble() / work.size)
            .put("health", health).put("why", why).put("locked", s.locked)
            .put("added", news?.added ?: 0).put("settled", news?.settled ?: 0).put("clash", clash).put("fresh", news != null)
    }

    /** The sign on a house: the first word, short enough to read. */
    fun short(name: String): String = name.trim().substringBefore(' ').take(10).uppercase()
}
