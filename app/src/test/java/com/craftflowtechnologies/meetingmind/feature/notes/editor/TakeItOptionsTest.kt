package com.craftflowtechnologies.meetingmind.feature.notes.editor

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TakeItOptionsTest {

    @Test fun `the note offers copy, the three documents, text and a picture`() {
        assertEquals(
            listOf(TakeHow.COPY, TakeHow.PDF, TakeHow.WORD, TakeHow.MARKDOWN, TakeHow.TEXT, TakeHow.PICTURE),
            TakeItOptions.formatsFor(TakeWhat.NOTE, hasRecording = false, hasAudioFile = false, isPrivate = false)
        )
    }

    @Test fun `a private note never offers a picture`() {
        val formats = TakeItOptions.formatsFor(TakeWhat.NOTE, hasRecording = true, hasAudioFile = true, isPrivate = true)
        assertFalse(TakeHow.PICTURE in formats)
        assertTrue(TakeHow.COPY in formats)
    }

    @Test fun `the transcript offers subtitles and adds the recording only when there is an audio file`() {
        val without = TakeItOptions.formatsFor(TakeWhat.TRANSCRIPT, hasRecording = true, hasAudioFile = false, isPrivate = false)
        assertEquals(listOf(TakeHow.COPY, TakeHow.TEXT, TakeHow.PDF, TakeHow.WORD, TakeHow.SRT, TakeHow.VTT), without)
        val with = TakeItOptions.formatsFor(TakeWhat.TRANSCRIPT, hasRecording = true, hasAudioFile = true, isPrivate = false)
        assertEquals(without + TakeHow.AUDIO, with)
    }

    @Test fun `the combined take offers the note formats without picture, subtitles or audio`() {
        assertEquals(
            listOf(TakeHow.COPY, TakeHow.PDF, TakeHow.WORD, TakeHow.MARKDOWN, TakeHow.TEXT),
            TakeItOptions.formatsFor(TakeWhat.BOTH, hasRecording = true, hasAudioFile = true, isPrivate = false)
        )
    }

    @Test fun `transcript kinds need a recording`() {
        assertTrue(TakeItOptions.formatsFor(TakeWhat.TRANSCRIPT, hasRecording = false, hasAudioFile = true, isPrivate = false).isEmpty())
        assertTrue(TakeItOptions.formatsFor(TakeWhat.BOTH, hasRecording = false, hasAudioFile = true, isPrivate = false).isEmpty())
    }

    @Test fun `kinds offered follow the recording`() {
        assertEquals(listOf(TakeWhat.NOTE), TakeItOptions.whatsFor(hasRecording = false))
        assertEquals(TakeWhat.entries, TakeItOptions.whatsFor(hasRecording = true))
    }

    @Test fun `labels are the words the sheet shows`() {
        assertEquals("The note", TakeWhat.NOTE.label)
        assertEquals("Just the transcript", TakeWhat.TRANSCRIPT.label)
        assertEquals("Note + transcript", TakeWhat.BOTH.label)
        assertEquals("Copy", TakeHow.COPY.label)
        assertEquals("The recording", TakeHow.AUDIO.label)
        assertEquals("As a picture", TakeHow.PICTURE.label)
    }

    @Test fun `every format has a subtitle line`() {
        TakeHow.entries.forEach { how ->
            val line = TakeItOptions.subtitle(how)
            assertTrue("$how has a blank subtitle", line.isNotBlank())
            assertFalse("$how subtitle is not one line", line.contains('\n'))
        }
        assertEquals("The original audio file", TakeItOptions.subtitle(TakeHow.AUDIO))
    }
}
