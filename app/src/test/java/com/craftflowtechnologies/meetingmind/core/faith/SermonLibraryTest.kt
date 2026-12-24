package com.craftflowtechnologies.meetingmind.core.faith

import com.craftflowtechnologies.meetingmind.ai.faith.SermonShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SermonLibraryTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun sermon(id: String, at: Long, church: String = "", preacher: String = "", shape: SermonShape? = null) =
        SermonEntry(id, "Title $id", at, church = church, preacher = preacher, shape = shape, languages = listOf("Shona", "English"))

    private val all = listOf(
        sermon("a", 1, "Living Waters", "Pastor Moyo", SermonShape.PASSAGE),
        sermon("b", 3, "living waters", "Pastor Moyo", SermonShape.PASSAGE),
        sermon("c", 2, "Grace Chapel", "Ruth Daniels", SermonShape.STORY),
        sermon("d", 4)
    )

    @Test fun `sermons stand by church, newest first, with the unnamed last`() {
        val groups = SermonShelf.group(all, SermonGroupBy.CHURCH)
        assertEquals(listOf("living waters", "Grace Chapel", "No church named"), groups.map { it.name })
        assertEquals(listOf("b", "a"), groups.first().sermons.map { it.noteId })
        assertEquals(listOf("c"), SermonShelf.search(all, "ruth grace").map { it.noteId })
    }

    @Test fun `what is usual is read from the sermons, and forgetting stops the hints`() {
        val p = ChurchProfile.of("Living Waters", all)
        assertEquals(2, p.sermons)
        assertEquals(SermonShape.PASSAGE, p.usualShape)
        assertTrue(p.hintLines().contains("Preachers here: Pastor Moyo"))
        // One story at a church is not yet a habit.
        assertNull(ChurchProfile.of("Grace Chapel", all).usualShape)
        assertTrue(ChurchProfile.of("Living Waters", all, ChurchChoices(forgotten = true)).hintLines().isEmpty())
    }

    @Test fun `choices are kept by church whatever the capitals`() {
        val store = ChurchChoiceStore.inFilesDir(tmp.root)
        store.set("Living Waters", ChurchChoices(shape = SermonShape.CALL, names = "Moyo, Ngosa"))
        assertEquals(ChurchChoices(shape = SermonShape.CALL, names = "Moyo, Ngosa"), ChurchChoiceStore.inFilesDir(tmp.root).get("living waters "))
        assertEquals(ChurchChoices(), store.get("Elsewhere"))
    }
}
