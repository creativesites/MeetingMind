package com.craftflowtechnologies.meetingmind.feature.learn.mainhome

import androidx.test.core.app.ApplicationProvider
import com.craftflowtechnologies.meetingmind.core.calendar.CalendarEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The weekly timetable: its JSON, the store in SharedPreferences, course matching and today's merge. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClassTimetableTest {

    private val zone = ZoneId.of("UTC")
    private val date = LocalDate.of(2026, 12, 2) // a Wednesday
    private val iso = date.dayOfWeek.value
    private fun at(hour: Int, minute: Int = 0): Long = date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    private fun clock(hour: Int, minute: Int = 0): Long = at(hour, minute)

    private val bioc = CourseRef("c-bioc", "BIOC 201", "Biochemistry")
    private val stat = CourseRef("c-stat", "STAT 110", "Statistics for scientists")
    private val courses = listOf(bioc, stat)

    private fun event(title: String, begin: Long, end: Long, location: String? = null, allDay: Boolean = false) = CalendarEvent(
        eventId = begin, begin = begin, end = end, title = title, location = location, allDay = allDay,
        calendarName = "Uni", color = null
    )

    // ── JSON ────────────────────────────────────────────────────────────────────────

    @Test fun codec_round_trips_slots_and_places() {
        val t = mapOf(
            "c-bioc" to listOf(WeeklySlot(day = 3, startMinute = 540, endMinute = 600, place = "Hall B")),
            "c-stat" to listOf(WeeklySlot(day = 1, startMinute = 780, endMinute = 830, place = ""))
        )
        assertEquals(t, ClassTimetableCodec.decode(ClassTimetableCodec.encode(t)))
    }

    @Test fun codec_drops_invalid_slots_and_empty_courses() {
        val t = mapOf(
            "c-bioc" to listOf(
                WeeklySlot(day = 8, startMinute = 540, endMinute = 600),   // no such day
                WeeklySlot(day = 2, startMinute = 600, endMinute = 540),   // ends before it starts
                WeeklySlot(day = 2, startMinute = 540, endMinute = 600, place = "A")
            ),
            "c-empty" to emptyList()
        )
        val back = ClassTimetableCodec.decode(ClassTimetableCodec.encode(t))
        assertEquals(mapOf("c-bioc" to listOf(WeeklySlot(2, 540, 600, "A"))), back)
    }

    @Test fun codec_reads_garbage_as_empty() {
        assertEquals(emptyMap<String, List<WeeklySlot>>(), ClassTimetableCodec.decode(null))
        assertEquals(emptyMap<String, List<WeeklySlot>>(), ClassTimetableCodec.decode("not json"))
        assertEquals(emptyMap<String, List<WeeklySlot>>(), ClassTimetableCodec.decode(""))
    }

    // ── store ───────────────────────────────────────────────────────────────────────

    private fun store() = ClassTimetableStore(ApplicationProvider.getApplicationContext<android.content.Context>().getSharedPreferences("test-timetable", 0).apply { edit().clear().commit() })

    @Test fun store_saves_and_reads_back() {
        val s = store()
        s.setSlots("c-bioc", listOf(WeeklySlot(3, 540, 600, "Hall B")))
        assertEquals(listOf(WeeklySlot(3, 540, 600, "Hall B")), s.read()["c-bioc"])
    }

    @Test fun store_add_keeps_existing_slots_and_empty_set_removes_course() {
        val s = store()
        s.setSlots("c-bioc", listOf(WeeklySlot(1, 540, 600)))
        s.addSlots("c-bioc", listOf(WeeklySlot(3, 540, 600)))
        assertEquals(2, s.read()["c-bioc"]!!.size)
        s.setSlots("c-bioc", emptyList())
        assertNull(s.read()["c-bioc"])
    }

    // ── course matching ─────────────────────────────────────────────────────────────

    @Test fun match_by_code_with_or_without_space_and_by_name() {
        assertEquals(bioc, CourseMatch.find("BIOC201 lab", courses))
        assertEquals(bioc, CourseMatch.find("bioc 201: enzymes", courses))
        assertEquals(stat, CourseMatch.find("Statistics for scientists, week 4", courses))
        assertNull(CourseMatch.find("BIOC 2010 seminar", courses))
        assertNull(CourseMatch.find("Dentist", courses))
    }

    // ── today's merge ───────────────────────────────────────────────────────────────

    @Test fun timetable_slot_today_becomes_a_class_with_its_place() {
        val timetable = mapOf("c-bioc" to listOf(WeeklySlot(iso, 540, 600, "Hall B")))
        val classes = ClassDay.today(clock(8, 35), zone, courses, timetable, emptyList())
        assertEquals(1, classes.size)
        assertEquals(at(9), classes[0].startMs)
        assertEquals(at(10), classes[0].endMs)
        assertEquals("Hall B", classes[0].place)
        assertEquals(ClassSource.TIMETABLE, classes[0].source)
    }

    @Test fun slots_on_other_days_are_not_today() {
        val other = (iso % 7) + 1
        val timetable = mapOf("c-bioc" to listOf(WeeklySlot(other, 540, 600)))
        assertTrue(ClassDay.today(clock(8), zone, courses, timetable, emptyList()).isEmpty())
    }

    @Test fun calendar_event_naming_a_course_is_a_class_and_merges_with_the_timetable() {
        val timetable = mapOf("c-bioc" to listOf(WeeklySlot(iso, 540, 600, "")))
        val events = listOf(event("BIOC 201 Metabolism", at(9, 5), at(10), location = "Room 4"))
        val classes = ClassDay.today(clock(8), zone, courses, timetable, events)
        assertEquals(1, classes.size)
        assertEquals(ClassSource.BOTH, classes[0].source)
        assertEquals("Room 4", classes[0].place) // the timetable had no place, so the calendar's fills it
    }

    @Test fun calendar_event_alone_is_a_class_and_unrelated_events_are_ignored() {
        val events = listOf(
            event("Statistics for scientists", at(11), at(12), location = "Hall 4"),
            event("Dentist", at(13), at(14)),
            event("All day: conference", at(0), at(23, 59), allDay = true)
        )
        val classes = ClassDay.today(clock(8), zone, courses, emptyMap(), events)
        assertEquals(listOf("c-stat"), classes.map { it.courseId })
        assertEquals(ClassSource.CALENDAR, classes[0].source)
        assertEquals("Hall 4", classes[0].place)
    }

    @Test fun classes_are_sorted_by_start() {
        val timetable = mapOf(
            "c-bioc" to listOf(WeeklySlot(iso, 900, 960)),
            "c-stat" to listOf(WeeklySlot(iso, 540, 600))
        )
        val classes = ClassDay.today(clock(7), zone, courses, timetable, emptyList())
        assertEquals(listOf("c-stat", "c-bioc"), classes.map { it.courseId })
    }
}
