package com.craftflowtechnologies.meetingmind.core.integrations.handoff

import com.craftflowtechnologies.meetingmind.core.database.ActionItemEntity
import com.craftflowtechnologies.meetingmind.core.database.DecisionEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.database.PersonEntity
import com.craftflowtechnologies.meetingmind.core.database.SpeakerEntity
import com.craftflowtechnologies.meetingmind.core.database.TranscriptSegmentEntity
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

class MeetingHandoffTest {
    private val zone = ZoneId.of("Africa/Lusaka")
    private val start = 1_764_662_400_000L // 2025-12-02T08:00:00Z

    private fun input(includeTranscript: Boolean = false, confidential: Boolean = false) = MeetingHandoff.Input(
        meeting = MeetingEntity(
            id = "m1", title = "Pricing call", createdAt = start, durationMs = 40 * 60_000L, source = "LOCAL_RECORDING",
            audioFilePath = null, status = "READY", participantCount = 3, language = "en", summaryText = "Talked pricing.",
            recordingType = "CLIENT_CALL",
        ),
        speakers = listOf(
            SpeakerEntity(id = "s0", meetingId = "m1", speakerIndex = 0, originalLabel = "Speaker 1", customName = "", colorHex = "#000000", personId = "p-me"),
            SpeakerEntity(id = "s1", meetingId = "m1", speakerIndex = 1, originalLabel = "Speaker 2", customName = "", colorHex = "#000000", personId = "p-chanda"),
            SpeakerEntity(id = "s2", meetingId = "m1", speakerIndex = 2, originalLabel = "Speaker 3", customName = "", colorHex = "#000000"),
        ),
        people = mapOf(
            "p-me" to PersonEntity(id = "p-me", name = "Winston", relationship = null, notes = "", createdAt = 0, updatedAt = 0, isSelf = true),
            "p-chanda" to PersonEntity(id = "p-chanda", name = "Chanda Mwale", relationship = null, notes = "", createdAt = 0, updatedAt = 0,
                phonesJson = "[\"+260971000000\"]", emailsJson = "[\"chanda@example.com\"]", confidential = confidential),
        ),
        segments = listOf(
            TranscriptSegmentEntity(id = "g1", meetingId = "m1", speakerId = "s0", speakerName = null, startMs = 1000, endMs = 3000,
                text = "I'll send the quote by Friday", confidence = null),
        ),
        actionItems = listOf(
            ActionItemEntity(id = "a1", meetingId = "m1", task = "Send the quote", assigneeSpeakerId = "s0", deadline = "2025-12-05",
                isCompleted = false, sourceSegmentIdsJson = "[\"g1\"]"),
            ActionItemEntity(id = "a2", meetingId = "m1", task = "Share logo files", assigneeName = "chanda mwale", deadline = "next week",
                isCompleted = true),
        ),
        decisions = listOf(DecisionEntity(id = "d1", meetingId = "m1", text = "Go annual")),
        includeTranscript = includeTranscript,
        appPackage = "com.example.mm",
        versionName = "1.1",
        zone = zone,
    )

    @Test fun buildsTheV1Envelope() {
        val json = MeetingHandoff.buildJson(input())
        assertEquals(MeetingHandoff.SCHEMA, json.getString("schema"))
        val m = json.getJSONObject("meeting")
        assertEquals("m1", m.getString("id"))
        assertEquals("client_call", m.getString("type"))
        assertEquals("2025-12-02T10:00:00+02:00", m.getString("startedAt"))
        assertEquals("2025-12-02T10:40:00+02:00", m.getString("endedAt"))
        assertTrue(m.isNull("transcript"))
    }

    @Test fun namedSpeakersBecomeAttendeesAndGenericLabelsAreDropped() {
        val att = MeetingHandoff.buildJson(input()).getJSONObject("meeting").getJSONArray("attendees")
        assertEquals(2, att.length())
        assertTrue(att.getJSONObject(0).getBoolean("isMe"))
        val chanda = att.getJSONObject(1)
        assertEquals("Chanda Mwale", chanda.getString("name"))
        assertEquals("+260971000000", chanda.getString("phone"))
        assertEquals("chanda@example.com", chanda.getString("email"))
    }

    @Test fun confidentialPeopleKeepTheirPhoneAndEmail() {
        val chanda = MeetingHandoff.buildJson(input(confidential = true)).getJSONObject("meeting").getJSONArray("attendees").getJSONObject(1)
        assertTrue(chanda.isNull("phone"))
        assertTrue(chanda.isNull("email"))
    }

    @Test fun actionItemsCarryOwnerDueDateAndEvidence() {
        val actions = MeetingHandoff.buildJson(input()).getJSONObject("meeting").getJSONArray("actionItems")
        val mine = actions.getJSONObject(0)
        assertTrue(mine.getJSONObject("owner").getBoolean("isMe"))
        assertEquals("2025-12-05T00:00+02:00", mine.getString("dueAt").replace(":00+", "+"))
        assertEquals("I'll send the quote by Friday", mine.getString("evidence"))
        val theirs = actions.getJSONObject(1)
        assertEquals("Chanda Mwale", theirs.getJSONObject("owner").getString("name"))
        assertTrue(theirs.isNull("dueAt"))
        assertEquals("next week", theirs.getString("dueText"))
        assertTrue(theirs.getBoolean("done"))
    }

    @Test fun transcriptOnlyWhenAsked() {
        val t = MeetingHandoff.buildJson(input(includeTranscript = true)).getJSONObject("meeting").getJSONArray("transcript")
        assertEquals(1, t.length())
        assertEquals("Winston", t.getJSONObject(0).getString("speaker"))
        assertEquals(1.0, t.getJSONObject(0).getDouble("startSec"), 0.0)
    }

    @Test fun plainTextFallbackListsActions() {
        val text = MeetingHandoff.plainText(MeetingHandoff.buildJson(input()).getJSONObject("meeting"))
        assertTrue(text.startsWith("Pricing call"))
        assertTrue(text.contains("• Send the quote"))
        assertFalse(text.contains("null"))
    }

    @Test fun payloadRoundTrips() {
        val s = MeetingHandoff.buildJson(input()).toString()
        assertEquals("Pricing call", JSONObject(s).getJSONObject("meeting").getString("title"))
    }
}
