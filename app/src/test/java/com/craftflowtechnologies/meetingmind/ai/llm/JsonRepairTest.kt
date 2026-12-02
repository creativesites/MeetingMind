package com.craftflowtechnologies.meetingmind.ai.llm

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class JsonRepairTest {

    /** Gemma 4 E2B's real answer to the extraction prompt (LiteRT-LM 0.16.1, 2026-12-02). */
    private val gemmaAnswer = """{"briefSummary": "The discussion focused on securing a venue for the youth camp in April.", "decisions": [{"text": "Let's go with Chilanga.", "type": "DECISION", "sourceSegmentIds": ["L3"]}]}, "actionItems": [{"task": "Pay the deposit", "assigneeName": "Grace", "deadline": "Friday", "sourceSegmentIds": ["L4"]}, {"task": "Send the sign-up link to the parents' group", "assigneeName": "Speaker 3", "deadline": null, "sourceSegmentIds": ["L7"]}]}, "questions": [{"question": "Do we still need a second bus, or is one enough?", "askedBy": "Speaker 2", "sourceSegmentIds": ["L5"]}]}"""

    @Test
    fun `an extra brace after a list no longer drops the later lists`() {
        val json = JSONObject(JsonRepair.dropStrayClosers(gemmaAnswer))
        assertEquals(1, json.getJSONArray("decisions").length())
        assertEquals(2, json.getJSONArray("actionItems").length())
        assertEquals(1, json.getJSONArray("questions").length())
    }

    @Test
    fun `the parser keeps every list from that answer`() {
        val ids = setOf("L1", "L2", "L3", "L4", "L5", "L6", "L7")
        val extraction = MeetingIntelligenceJsonParser.parseExtraction(gemmaAnswer, "m1", ids)
        assertEquals(1, extraction.decisions.size)
        assertEquals(2, extraction.actionItems.size)
        assertEquals(1, extraction.questions.size)
        assertEquals(listOf("L4"), extraction.actionItems.first().sourceSegmentIds)
    }

    @Test
    fun `valid json and brackets inside strings are left alone`() {
        val valid = """{"a":[1,{"b":"x}]y"}],"c":{"d":[]}}"""
        assertEquals(valid, JsonRepair.dropStrayClosers(valid))
    }

    @Test
    fun `a closer that matches nothing is dropped`() {
        assertEquals("""{"a":[1]}""", JsonRepair.dropStrayClosers("""{"a":[1}]}"""))
    }
}
