package com.craftflowtechnologies.meetingmind.feature.learn.world

import org.json.JSONArray
import org.json.JSONObject

/*
 * The study island as plain data (design/learning-world/). Pure: WorldViewModel gathers the inputs from the
 * Learning tables, this turns them into what the world shows, and the page only draws it.
 */

data class WorldCourseInput(val id: String, val name: String, val code: String?, val examDays: Int?)

data class WorldLectureInput(
    val noteId: String,
    val courseId: String?,
    val sessionId: String?,
    val title: String,
    val durationSeconds: Long,
    /** "YouTube", "Recorded", "Imported" or "Notes". */
    val source: String,
    val day: String,
    val isLesson: Boolean,
    val ready: Boolean,
    val chaptersRead: Int,
    val chapterCount: Int,
    /** The chapter to carry on with, 0 based. */
    val nextChapter: Int,
    val openedAt: Long,
    val updatedAt: Long
)

enum class WorldMastery(val key: String) { SOLID("solid"), GETTING("getting"), NEW("new"), LOOK("look") }

data class WorldIdea(val id: String, val name: String, val mastery: WorldMastery, val sessionId: String, val courseId: String?)

/** One chapter of the lecture being read now: its title and roughly how long it takes to read. */
data class WorldChapter(val title: String, val minutes: Int)

data class WorldInput(
    val courses: List<WorldCourseInput>,
    val lectures: List<WorldLectureInput>,
    val ideas: List<WorldIdea>,
    /** Cards due now. */
    val due: Int,
    /** Answers given today. */
    val answeredToday: Int,
    /** Chapters of the current lecture ([currentLecture]); empty while it has no lesson. */
    val currentChapters: List<WorldChapter>,
    val readToday: Boolean,
    val explainedToday: Boolean,
    val budgetMinutes: Int,
    val calm: Boolean = false,
    val dark: Boolean = false
)

data class WorldStep(val key: String, val title: String, val sub: String, val minutes: Int, val done: Boolean)

object WorldModel {
    /** Lectures not filed in a course still get a shelf. */
    const val LOOSE_ID = "loose"
    val Budgets = listOf(10, 25, 45)
    private val Spines = listOf("#2f8f6b", "#3d6fd0", "#b5562f", "#7b3a50", "#c99a2f", "#4f6fa0", "#6a5aa8")

    /** The lecture to carry on with: the one opened last, else the newest lesson. */
    fun currentLecture(lectures: List<WorldLectureInput>): WorldLectureInput? {
        val lessons = lectures.filter { it.isLesson && it.ready }
        return lessons.filter { it.openedAt > 0 }.maxByOrNull { it.openedAt } ?: lessons.maxByOrNull { it.updatedAt }
    }

    /** Which idea to explain: one worth a look first, then one still settling. */
    fun teachList(ideas: List<WorldIdea>): List<WorldIdea> =
        ideas.filter { it.mastery != WorldMastery.SOLID }
            .sortedBy { listOf(WorldMastery.LOOK, WorldMastery.GETTING, WorldMastery.NEW).indexOf(it.mastery) }
            .ifEmpty { ideas }
            .take(12)

    fun roundMinutes(cards: Int): Int = if (cards <= 0) 0 else maxOf(1, (cards * 4 + 2) / 5)

    /** Today's steps, sized to the time the person has. A long lecture is read a few chapters at a time. */
    fun plan(input: WorldInput): List<WorldStep> {
        val budget = input.budgetMinutes
        val steps = mutableListOf<WorldStep>()
        val cards = minOf(input.due, if (budget <= 10) 3 else if (budget <= 25) 6 else 8)
        val lecture = currentLecture(input.lectures)
        if (lecture != null && lecture.chaptersRead < maxOf(lecture.chapterCount, 1)) {
            val chapters = input.currentChapters
            val first = lecture.nextChapter.coerceIn(0, maxOf(chapters.size - 1, 0))
            var last = first
            var minutes = chapters.getOrNull(first)?.minutes ?: 5
            val room = budget - roundMinutes(cards) - (if (budget <= 10) 0 else 3)
            while (last + 1 < chapters.size && minutes + chapters[last + 1].minutes <= room) {
                last++
                minutes += chapters[last].minutes
            }
            val sub = when {
                chapters.isEmpty() -> "Your latest lecture"
                last > first -> "Chapters ${first + 1} to ${last + 1} of ${chapters.size}"
                else -> "Chapter ${first + 1} of ${chapters.size}: ${chapters[first].title}"
            }
            steps += WorldStep("read", "Read ${lecture.title}", sub, minutes, input.readToday)
        }
        if (cards > 0 || input.answeredToday > 0) {
            steps += WorldStep(
                "round",
                if (cards > 0) "Practise $cards ${if (cards == 1) "card" else "cards"}" else "Practise",
                "The ones that need you most",
                roundMinutes(cards),
                input.answeredToday > 0
            )
        }
        val teach = teachList(input.ideas).firstOrNull()
        if (budget > 10 && teach != null) {
            steps += WorldStep("teach", "Explain ${teach.name}", "Saying it shows the gaps", 3, input.explainedToday)
        }
        return steps
    }

    private fun hoursAndMinutes(seconds: Long): String? {
        if (seconds <= 0) return null
        val h = seconds / 3600
        val m = (seconds % 3600 + 30) / 60
        return if (h > 0) "$h h ${"%02d".format(m)} min" else "${maxOf(1, m)} min"
    }

    fun code(course: WorldCourseInput): String =
        course.code?.takeIf { it.isNotBlank() } ?: course.name.split(' ').first().uppercase().take(10)

    fun snapshot(input: WorldInput): JSONObject {
        val known = input.courses.map { it.id }.toSet()
        fun shelf(courseId: String?) = courseId?.takeIf { it in known } ?: LOOSE_ID
        val loose = input.lectures.any { shelf(it.courseId) == LOOSE_ID } || input.ideas.any { shelf(it.courseId) == LOOSE_ID }
        val courses = input.courses + if (loose) listOf(WorldCourseInput(LOOSE_ID, "Other lectures", "OTHER", null)) else emptyList()
        val current = currentLecture(input.lectures)
        val exam = input.courses.filter { it.examDays != null && it.examDays >= 0 }.minByOrNull { it.examDays!! }

        return JSONObject()
            .put("loading", false)
            .put("calm", input.calm)
            .put("dark", input.dark)
            .put("budget", input.budgetMinutes)
            .put("due", input.due)
            .put("practised", input.answeredToday)
            .put("current", current?.noteId ?: JSONObject.NULL)
            .put("courses", JSONArray(courses.mapIndexed { i, c ->
                JSONObject().put("id", c.id).put("name", c.name).put("code", code(c)).put("c", Spines[i % Spines.size])
                    .put("examDays", c.examDays ?: JSONObject.NULL)
            }))
            .put("lectures", JSONArray(input.lectures.sortedByDescending { it.updatedAt }.map { l ->
                val progress = if (l.chapterCount <= 0) 0.0 else l.chaptersRead.coerceAtMost(l.chapterCount).toDouble() / l.chapterCount
                JSONObject().put("id", l.noteId).put("course", shelf(l.courseId)).put("title", l.title)
                    .put("dur", l.durationSeconds).put("progress", progress)
                    .put("lesson", l.isLesson).put("ready", l.ready)
                    .put("meta", listOfNotNull(l.source, l.day, hoursAndMinutes(l.durationSeconds), l.chapterCount.takeIf { it > 1 }?.let { "$it chapters" }).joinToString(" · "))
                    .put(
                        "where",
                        if (l.noteId == current?.noteId && input.currentChapters.isNotEmpty()) {
                            val i = l.nextChapter.coerceIn(0, input.currentChapters.size - 1)
                            "Chapter ${i + 1} of ${input.currentChapters.size} · ${input.currentChapters[i].title}"
                        } else JSONObject.NULL
                    )
            }))
            .put("plan", JSONArray(plan(input).map {
                JSONObject().put("key", it.key).put("title", it.title).put("sub", it.sub).put("min", it.minutes).put("done", it.done)
            }))
            .put("ideas", JSONArray(input.ideas.map {
                JSONObject().put("id", it.id).put("name", it.name).put("state", it.mastery.key).put("course", shelf(it.courseId))
            }))
            .put("teach", JSONArray(teachList(input.ideas).map { JSONObject().put("id", it.id).put("name", it.name) }))
            .put("making", input.lectures.firstOrNull { it.isLesson && !it.ready }?.let { JSONObject().put("id", it.noteId).put("title", it.title) } ?: JSONObject.NULL)
            .put(
                "exam",
                exam?.let { e ->
                    JSONObject().put("course", e.id).put("code", code(e)).put("days", e.examDays)
                        .put("open", input.ideas.count { it.courseId == e.id && it.mastery != WorldMastery.SOLID })
                } ?: JSONObject.NULL
            )
    }
}
