package com.craftflowtechnologies.meetingmind.core.circles2

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CircleShareTest {

    private val devotional = SharedThing.Devotional(
        title = "Peace that guards",
        day = "2026-12-09",
        scripture = listOf("Philippians 4:6–7"),
        keyText = null,
        reflection = listOf("First paragraph.", "Second paragraph."),
        application = listOf("Name one worry."),
        liveItToday = "Pray before the meeting.",
        prayer = "Lord, guard my heart.",
        motivation = "Peace is a guard, not a feeling.",
        question = "What will you hand over?",
        label = "Written with AI",
        origin = "CLOUD_AI",
        voice = SharedVoice("WARM_PASTOR", "FEMALE", 0.9f, true)
    )

    @Test fun `a devotional survives the round trip, voice settings included`() {
        val back = SharePayload.decode(SharePayload.encode(devotional))
        assertEquals(devotional, back)
    }

    @Test fun `a meeting survives the round trip with actions and transcript`() {
        val m = SharedThing.Meeting(
            "Launch review", date = 1_765_000_000_000, minutes = 42,
            summary = listOf("We ship Friday."), actions = listOf(SharedAction("Write release notes", false, "Ana"), SharedAction("Book the room", true)),
            transcript = "Ana: Friday works.\n\nBen: Agreed."
        )
        assertEquals(m, SharePayload.decode(SharePayload.encode(m)))
    }

    @Test fun `a note survives the round trip and keeps block kinds`() {
        val n = SharedThing.Written(ShareKind.Note, "Shopping", listOf(SharedBlock("h", "Today"), SharedBlock("todo", "Bread", true), SharedBlock("p", "Ask Sam.")))
        assertEquals(n, SharePayload.decode(SharePayload.encode(n)))
    }

    @Test fun `a file from a newer app is refused plainly, not half shown`() {
        val newer = """{"v":2,"kind":"note","title":"x","blocks":[]}""".toByteArray()
        try { SharePayload.decode(newer); throw AssertionError("expected TooNew") } catch (e: SharePayload.TooNew) { assertTrue(e.message!!.contains("newer")) }
    }

    @Test fun `garbage and unknown kinds are unreadable, never a crash`() {
        listOf("not json", "{}", """{"v":1,"kind":"journal","title":"x"}""", "[1,2]").forEach { raw ->
            try { SharePayload.decode(raw.toByteArray()); throw AssertionError("expected Unreadable for $raw") } catch (_: SharePayload.Unreadable) {}
        }
    }

    @Test fun `a byte order mark and unknown fields are tolerated`() {
        val raw = "﻿" + """{"v":1,"kind":"prayer","title":"For Mum","blocks":[{"t":"p","text":"Surgery Tuesday"},{"t":"p","text":"  "}],"future":true}"""
        val t = SharePayload.decode(raw.toByteArray()) as SharedThing.Written
        assertEquals(ShareKind.Prayer, t.kind)
        assertEquals(listOf(SharedBlock("p", "Surgery Tuesday")), t.blocks)
    }

    @Test fun `a long transcript is cut to stay under the file limit`() {
        val long = SharedThing.Meeting("Long", transcript = "word ".repeat(200_000))
        val bytes = SharePayload.encode(long)
        assertTrue(bytes.size < SharePayload.MAX_BYTES)
        val kept = (SharePayload.decode(bytes) as SharedThing.Meeting).transcript!!.length
        assertTrue(kept in SharePayload.MAX_TRANSCRIPT - 1..SharePayload.MAX_TRANSCRIPT)
    }

    @Test fun `what each kind of circle takes matches the Worker`() {
        assertEquals(listOf(ShareKind.Meeting, ShareKind.Note), ShareKind.forSpace("work"))
        assertEquals(listOf(ShareKind.Meeting, ShareKind.Cards, ShareKind.Lesson, ShareKind.Plan, ShareKind.Note), ShareKind.forSpace("learning"))
        assertEquals(ShareKind.forSpace("faith"), ShareKind.forSpace("general"))
        assertEquals(ShareKind.forSpace("faith"), ShareKind.forSpace(null))
        assertFalse(ShareKind.allowedIn(ShareKind.Devotional, "work"))
        assertFalse(ShareKind.allowedIn(ShareKind.Meeting, "faith"))
    }

    @Test fun `the card stays within the Worker's limits`() {
        val info = ShareInfo(ShareKind.Devotional, "t".repeat(500), "s".repeat(1000), minutes = 9999, count = -4, voice = true)
        val j = info.toJson()
        assertEquals(ShareInfo.MAX_TITLE, j.getString("title").length)
        assertEquals(ShareInfo.MAX_SUMMARY, j.getString("summary").length)
        assertEquals(600, j.getInt("minutes"))
        assertEquals(0, j.getInt("count"))
        assertTrue(j.getBoolean("voice"))
        assertEquals(1, j.getInt("v"))
    }

    @Test fun `a card reads back from the post's meta and refuses a bad one`() {
        val m = mapOf<String, Any?>("kind" to "meeting", "title" to "Standup", "summary" to "", "minutes" to 15L, "count" to 3L)
        val info = ShareInfo.from(m)!!
        assertEquals(ShareKind.Meeting, info.kind)
        assertNull(info.summary)
        assertEquals("15 min · 3 actions", info.detail())
        assertNull(ShareInfo.from(mapOf("kind" to "seeds", "title" to "x")))
        assertNull(ShareInfo.from(mapOf("kind" to "note", "title" to "  ")))
    }

    @Test fun `the card for a devotional carries its passage and reading time`() {
        val info = SharePayload.infoFor(devotional, withRecording = true)
        assertEquals("Peace that guards", info.title)
        assertTrue(info.summary!!.startsWith("Philippians 4:6–7 · Peace is a guard"))
        assertEquals(1, info.minutes)
        assertTrue(info.voice)
    }

    @Test fun `shared is never offered as a post type to pick`() {
        assertFalse(PostType.Shared.pickable)
        assertTrue(CircleTemplate.faithTemplates.flatMap { it.types }.none { it == PostType.Shared })
        assertEquals(PostType.Shared, PostType.from("shared"))
    }

    @Test fun `a shared post's meta is sent with its card`() {
        val json = CirclesJson.postMeta(PostMeta(share = ShareInfo(ShareKind.Note, "Hello")))
        val share = json.getJSONObject("share")
        assertEquals("note", share.getString("kind"))
        assertEquals("Hello", share.getString("title"))
        assertFalse(PostMeta(share = ShareInfo(ShareKind.Note, "Hello")).isEmpty)
    }

    @Test fun `a share file is a share media kind of at most two megabytes`() {
        assertTrue(MediaKind.Share.accepts("application/json"))
        assertFalse(MediaKind.Share.accepts("application/pdf"))
        assertEquals(2_000_000L, MediaKind.Share.maxBytes)
        assertEquals(MessageKind.Share, MessageKind.from("share"))
    }

    @Test fun `an older Worker's refusal reads as coming soon, other failures pass through`() {
        val oldTicket = CirclesFailure(FailureKind.Rejected, "kind must be image, video, voice or file.", "bad_request")
        val oldPost = CirclesFailure(FailureKind.Rejected, "Unknown post type", "bad_request")
        assertEquals("coming_soon", comingSoonOr(oldTicket).code)
        assertEquals("coming_soon", comingSoonOr(oldPost).code)
        val newTicket = CirclesFailure(FailureKind.Rejected, "kind must be image, video, voice, file or share.", "bad_request")
        assertEquals(newTicket, comingSoonOr(newTicket))
        val offline = CirclesFailure(FailureKind.Offline, "You're offline.")
        assertEquals(offline, comingSoonOr(offline))
    }

    @Suppress("unused") private fun j(s: String) = JSONObject(s)
}
