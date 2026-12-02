package com.craftflowtechnologies.meetingmind.feature.navigation

import com.craftflowtechnologies.meetingmind.core.notes.NoteOpenView
import org.junit.Assert.assertEquals
import org.junit.Test

/** The note route carries an optional view; without one the route is unchanged. */
class NoteRouteTest {

    @Test
    fun `a view is added to the note route`() {
        assertEquals("note/abc?media=false&view=TRANSCRIPT", Routes.noteRoute("abc", view = NoteOpenView.TRANSCRIPT))
    }

    @Test
    fun `a null view leaves the existing route form unchanged`() {
        assertEquals("note/abc?media=false", Routes.noteRoute("abc"))
        assertEquals("note/abc?media=true", Routes.noteRoute("abc", openMediaPicker = true, view = null))
    }

    @Test
    fun `the view argument parses back to the same view`() {
        val arg = "TRANSCRIPT"
        assertEquals(NoteOpenView.TRANSCRIPT, NoteOpenView.entries.firstOrNull { it.name == arg })
        assertEquals(null, NoteOpenView.entries.firstOrNull { it.name == "nope" })
    }
}
