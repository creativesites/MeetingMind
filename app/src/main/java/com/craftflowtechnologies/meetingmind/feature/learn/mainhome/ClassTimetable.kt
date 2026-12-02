package com.craftflowtechnologies.meetingmind.feature.learn.mainhome

import android.content.Context
import android.content.SharedPreferences
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

/**
 * A weekly class time for one course. [day] is ISO: 1 = Monday … 7 = Sunday. [startMinute] and
 * [endMinute] count minutes from local midnight. [place] is free text ("Hall B"), possibly empty.
 */
data class WeeklySlot(
    val day: Int,
    val startMinute: Int,
    val endMinute: Int,
    val place: String = ""
) {
    val isValid: Boolean
        get() = day in 1..7 && startMinute in 0 until MINUTES_PER_DAY && endMinute in (startMinute + 1)..MINUTES_PER_DAY

    companion object {
        const val MINUTES_PER_DAY = 24 * 60
    }
}

/** Weekly class times keyed by course id. A course with no slots has no entry. */
typealias ClassTimetable = Map<String, List<WeeklySlot>>

/** JSON for the timetable: `{ "<courseId>": [ {"day":1,"start":540,"end":600,"place":"Hall B"} ] }`. */
object ClassTimetableCodec {

    fun encode(timetable: ClassTimetable): String {
        val root = JSONObject()
        timetable.forEach { (courseId, slots) ->
            val valid = slots.filter { it.isValid }
            if (valid.isEmpty()) return@forEach
            val array = JSONArray()
            valid.forEach { slot ->
                array.put(
                    JSONObject()
                        .put("day", slot.day)
                        .put("start", slot.startMinute)
                        .put("end", slot.endMinute)
                        .put("place", slot.place)
                )
            }
            root.put(courseId, array)
        }
        return root.toString()
    }

    /** Reads what [encode] wrote. Anything unreadable gives an empty timetable, never a crash. */
    fun decode(json: String?): ClassTimetable {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(json)
            val out = LinkedHashMap<String, List<WeeklySlot>>()
            root.keys().forEach { courseId ->
                val array = root.optJSONArray(courseId) ?: return@forEach
                val slots = (0 until array.length()).mapNotNull { i ->
                    array.optJSONObject(i)?.let { o ->
                        WeeklySlot(
                            day = o.optInt("day"),
                            startMinute = o.optInt("start"),
                            endMinute = o.optInt("end"),
                            place = o.optString("place", "")
                        )
                    }
                }.filter { it.isValid }
                if (slots.isNotEmpty()) out[courseId] = slots
            }
            out
        }.getOrDefault(emptyMap())
    }
}

/**
 * The phone's copy of the weekly class times, in SharedPreferences. It never leaves the phone.
 */
class ClassTimetableStore(private val prefs: SharedPreferences) {

    constructor(context: Context) : this(context.getSharedPreferences(PREFS, Context.MODE_PRIVATE))

    fun read(): ClassTimetable = ClassTimetableCodec.decode(prefs.getString(KEY, null))

    fun write(timetable: ClassTimetable) {
        prefs.edit().putString(KEY, ClassTimetableCodec.encode(timetable)).apply()
    }

    /** Replaces one course's weekly slots. An empty list removes the course's times. */
    fun setSlots(courseId: String, slots: List<WeeklySlot>) {
        val next = read().toMutableMap()
        val valid = slots.filter { it.isValid }
        if (valid.isEmpty()) next.remove(courseId) else next[courseId] = valid
        write(next)
    }

    /** Adds slots to a course, keeping the ones it already has. */
    fun addSlots(courseId: String, slots: List<WeeklySlot>) {
        setSlots(courseId, read()[courseId].orEmpty() + slots)
    }

    companion object {
        const val PREFS = "learn_class_timetable"
        const val KEY = "weekly_slots"
    }
}

/** A course as the class-day merge needs it. */
data class CourseRef(val id: String, val code: String?, val name: String)

/** Where a class on today's list came from. */
enum class ClassSource { TIMETABLE, CALENDAR, BOTH }

/** One class today. Times are epoch milliseconds in the phone's zone. */
data class ClassSession(
    val courseId: String,
    val courseCode: String?,
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val place: String?,
    val source: ClassSource
)

/** Finds which course a calendar event belongs to, by course code first and then by name. */
object CourseMatch {

    fun find(title: String, courses: List<CourseRef>): CourseRef? {
        val text = title.trim().lowercase()
        if (text.isEmpty()) return null
        courses.firstOrNull { c -> codePattern(c.code)?.containsMatchIn(text) == true }?.let { return it }
        return courses.firstOrNull { c ->
            val name = c.name.trim().lowercase()
            name.length >= MIN_NAME_LENGTH && text.contains(name)
        }
    }

    /** "BIOC 201" matches "BIOC201", "bioc-201" and "BIOC 201 lab", but not "BIOC 2010". */
    internal fun codePattern(code: String?): Regex? {
        val parts = code.orEmpty().trim().lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        if (parts.isEmpty()) return null
        return Regex("\\b" + parts.joinToString("[^a-z0-9]*") { Regex.escape(it) } + "\\b")
    }

    private const val MIN_NAME_LENGTH = 4
}

/** Today's classes: the weekly timetable merged with the calendar events that name a course. */
object ClassDay {

    /** Two starts this close (minutes) are the same class, seen in the timetable and the calendar. */
    private const val SAME_CLASS_MS = 15 * 60_000L

    /**
     * Classes on the local day of [now], sorted by start. A calendar event counts only if its title
     * names one of [courses]; it is merged into a timetable class of the same course and start.
     * Calendar events are passed in already filtered to the permission the learner granted.
     */
    fun today(
        now: Long,
        zone: ZoneId,
        courses: List<CourseRef>,
        timetable: ClassTimetable,
        events: List<CalendarEvent>
    ): List<ClassSession> {
        val date = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val isoDay = date.dayOfWeek.value
        fun at(minute: Int) = date.atStartOfDay(zone).plusMinutes(minute.toLong()).toInstant().toEpochMilli()

        val merged = mutableListOf<ClassSession>()
        courses.forEach { c ->
            timetable[c.id].orEmpty().filter { it.day == isoDay && it.isValid }.forEach { slot ->
                merged += ClassSession(
                    courseId = c.id,
                    courseCode = c.code,
                    title = c.name,
                    startMs = at(slot.startMinute),
                    endMs = at(slot.endMinute),
                    place = slot.place.ifBlank { null },
                    source = ClassSource.TIMETABLE
                )
            }
        }

        val dayStart = at(0)
        val dayEnd = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        events.asSequence()
            .filter { !it.allDay && it.begin >= dayStart && it.begin < dayEnd }
            .forEach { e ->
                val course = CourseMatch.find(e.title, courses) ?: return@forEach
                val i = merged.indexOfFirst {
                    it.courseId == course.id && kotlin.math.abs(it.startMs - e.begin) <= SAME_CLASS_MS
                }
                if (i >= 0) {
                    val existing = merged[i]
                    merged[i] = existing.copy(
                        source = ClassSource.BOTH,
                        place = existing.place ?: e.location
                    )
                } else {
                    merged += ClassSession(
                        courseId = course.id,
                        courseCode = course.code,
                        title = course.name,
                        startMs = e.begin,
                        endMs = e.end,
                        place = e.location,
                        source = ClassSource.CALENDAR
                    )
                }
            }
        return merged.sortedBy { it.startMs }
    }
}
