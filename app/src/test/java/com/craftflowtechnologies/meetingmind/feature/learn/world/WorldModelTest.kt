package com.craftflowtechnologies.meetingmind.feature.learn.world

import com.craftflowtechnologies.meetingmind.feature.learn.lesson.LessonReading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldModelTest {
    private fun lecture(id: String, course: String? = "c1", read: Int = 0, count: Int = 4, opened: Long = 0, ready: Boolean = true) =
        WorldLectureInput(id, course, "s-$id", "Lecture $id", 7080, "Recorded", "Tue 12 Nov", true, ready, read, count, read, opened, 1L)

    private fun idea(id: String, mastery: WorldMastery, course: String? = "c1") = WorldIdea(id, "Idea $id", mastery, "s", course)

    private fun input(
        lectures: List<WorldLectureInput> = listOf(lecture("a", opened = 5)),
        ideas: List<WorldIdea> = listOf(idea("1", WorldMastery.NEW), idea("2", WorldMastery.LOOK)),
        due: Int = 20,
        budget: Int = 25,
        courses: List<WorldCourseInput> = listOf(WorldCourseInput("c1", "Biochemistry", "BIO 201", 9))
    ) = WorldInput(
        courses, lectures, ideas, due, answeredToday = 0,
        currentChapters = listOf(WorldChapter("One", 6), WorldChapter("Two", 7), WorldChapter("Three", 12), WorldChapter("Four", 5)),
        readToday = false, explainedToday = false, budgetMinutes = budget
    )

    @Test
    fun `the plan reads as many chapters as the time allows`() {
        val short = WorldModel.plan(input(budget = 10)).first()
        val long = WorldModel.plan(input(budget = 45)).first()
        assertEquals("Chapter 1 of 4: One", short.sub)
        assertEquals("Chapters 1 to 4 of 4", long.sub)
        assertEquals(30, long.minutes)
    }

    @Test
    fun `a short day has no explaining step, a longer one explains what is worth a look`() {
        assertEquals(listOf("read", "round"), WorldModel.plan(input(budget = 10)).map { it.key })
        assertEquals("Explain Idea 2", WorldModel.plan(input()).last().title)
    }

    @Test
    fun `a new person gets no steps and no invented content`() {
        val empty = WorldInput(emptyList(), emptyList(), emptyList(), 0, 0, emptyList(), false, false, 25)
        val json = WorldModel.snapshot(empty)
        assertEquals(0, json.getJSONArray("plan").length())
        assertEquals(0, json.getJSONArray("courses").length())
        assertTrue(json.isNull("exam"))
        assertTrue(json.isNull("current"))
    }

    @Test
    fun `one lecture is one book, and loose lectures get their own shelf`() {
        val json = WorldModel.snapshot(input(lectures = listOf(lecture("a"), lecture("b", course = null))))
        assertEquals(2, json.getJSONArray("courses").length())
        assertEquals("Other lectures", json.getJSONArray("courses").getJSONObject(1).getString("name"))
        assertEquals(2, json.getJSONArray("lectures").length())
    }

    @Test
    fun `a long lecture says its full length and how far the reader got`() {
        val book = WorldModel.snapshot(input(lectures = listOf(lecture("a", read = 1, opened = 5)))).getJSONArray("lectures").getJSONObject(0)
        assertEquals("Recorded · Tue 12 Nov · 1 h 58 min · 4 chapters", book.getString("meta"))
        assertEquals(0.25, book.getDouble("progress"), 0.001)
        assertEquals("Chapter 2 of 4 · Two", book.getString("where"))
    }

    @Test
    fun `a lesson still being written is not the one to carry on with`() {
        val json = WorldModel.snapshot(input(lectures = listOf(lecture("a", ready = false, opened = 9), lecture("b"))))
        assertEquals("b", json.getString("current"))
        assertEquals("a", json.getJSONObject("making").getString("id"))
    }

    @Test
    fun `no exam date means no summit countdown`() {
        assertNull(WorldModel.snapshot(input(courses = listOf(WorldCourseInput("c1", "Law", null, null)))).optJSONObject("exam"))
    }

    @Test
    fun `the reader carries on from the first unfinished chapter`() {
        assertEquals(2, LessonReading(chapter = 1, chapterCount = 4, read = setOf(0, 1)).nextChapter)
        assertEquals(3, LessonReading(chapter = 3, chapterCount = 4, read = setOf(0)).nextChapter)
        assertEquals(0.5f, LessonReading(chapterCount = 4, read = setOf(0, 1)).progress)
    }
}
