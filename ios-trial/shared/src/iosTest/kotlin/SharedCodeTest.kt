package trial.app

import com.craftflowtechnologies.meetingmind.ai.cloud.AudioTranscriptionConfig
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiChunkPlanner
import com.craftflowtechnologies.meetingmind.ai.cloud.GeminiRequest
import com.craftflowtechnologies.meetingmind.ai.common.AiResult
import com.craftflowtechnologies.meetingmind.core.database.NoteEntity
import com.craftflowtechnologies.meetingmind.core.model.MeetingStatus
import com.craftflowtechnologies.meetingmind.core.notes.InlineStyle
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.HttpRequestData
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import platform.Foundation.NSTemporaryDirectory
import trial.shim.format

private fun newFolder() = File(File(NSTemporaryDirectory().trimEnd('/')), UUID.randomUUID().toString()).apply { mkdirs() }

/** Raw AAC with real frame headers (44.1 kHz) and filler sound. [frames] × 23.2 ms long. */
private fun adts(frames: Int, frameBytes: Int = 100): ByteArray {
    val out = ByteArray(frames * frameBytes)
    for (f in 0 until frames) {
        val at = f * frameBytes
        byteArrayOf(0xFF.toByte(), 0xF1.toByte(), 0x50, (0x80 or (frameBytes shr 11)).toByte(), (frameBytes shr 3).toByte(), (((frameBytes and 7) shl 5) or 0x1F).toByte(), 0xFC.toByte())
            .copyInto(out, at)
        out[at + 7] = (f and 0x7F).toByte()
    }
    return out
}

private class FakeRecorder(val bytes: ByteArray?, val refusal: String? = null) : Recorder {
    override fun start(path: String, onResult: (String?) -> Unit) {
        if (refusal == null && bytes != null) File(path).writeBytes(bytes)
        onResult(refusal)
    }
    override fun stop() = Unit
    override fun recordedMs() = 0L
    override fun level() = 0f
    override fun isInterrupted() = false
    override fun failure(): String? = null
}

/** Stands in for the proxy: accepts uploads, then answers with the sample transcript. */
private class FakeProxy(private val transcribeAnswers: MutableList<Pair<Int, String>> = mutableListOf()) {
    val requests = mutableListOf<HttpRequestData>()
    val uploads = mutableListOf<ByteArray>()
    val client = HttpClient(MockEngine { request ->
        requests += request
        val path = request.url.encodedPath
        when {
            path == "/upload/v1beta/files" -> respond("{}", headers = headersOf("X-Goog-Upload-URL", "https://proxy.test/session/1"))
            path == "/session/1" -> {
                uploads += request.body.toByteArray()
                respond("""{"file":{"uri":"https://files.test/abc","name":"files/abc"}}""")
            }
            path == "/v1beta/files/abc" -> respond("""{"state":"ACTIVE"}""")
            else -> {
                val (code, body) = transcribeAnswers.removeFirstOrNull() ?: (200 to serviceAnswer())
                respond(body, HttpStatusCode.fromValue(code))
            }
        }
    }) { install(HttpTimeout) }

    fun transport(folder: File, planId: String = "") =
        ProxyTransport(client, installId = "install-1", planId = { planId }, workFolder = folder.path, baseUrl = "https://proxy.test", retryDelayMs = 1, pollMs = 1)

    fun transcribeCalls() = requests.filter { it.url.encodedPath.endsWith(":generateContent") }

    private fun serviceAnswer(): String {
        val parts = JSONArray()
        val turns = JSONObject(sampleAnswer()).getJSONArray("turns")
        for (i in 0 until turns.length()) parts.put(JSONObject().put("audioTranscription", turns.getJSONObject(i)))
        return JSONObject().put("candidates", JSONArray().put(JSONObject().put("content", JSONObject().put("parts", parts)))).toString()
    }
}

class StandInsTest {
    @Test fun jsonFollowsAndroidsRules() {
        val json = JSONObject("""{"a":"text","n":3,"d":1.5,"b":true,"nothing":null,"list":[1,"two",{"x":9}]}""")
        assertEquals("text", json.getString("a"))
        assertEquals(3L, json.getLong("n"))
        assertEquals("", json.optString("missing"))
        assertEquals("else", json.optString("missing", "else"))
        assertTrue(json.isNull("nothing") && json.has("nothing"))
        assertFalse(json.has("missing"))
        assertNull(json.optJSONObject("a"))
        assertEquals(9, json.getJSONArray("list").getJSONObject(2).getInt("x"))
        assertIs<Number>(json.opt("d"))
        assertEquals("text", JSONObject(json.toString()).getString("a"))
        assertTrue(runCatching { json.getString("missing") }.exceptionOrNull() is JSONException)
        assertTrue(runCatching { JSONObject("not json") }.exceptionOrNull() is JSONException)
    }

    @Test fun webAddressesAreEncodedLikeJava() {
        val text = "a b&c=é/🙂~*"
        assertEquals("a+b%26c%3D%C3%A9%2F%F0%9F%99%82%7E*", URLEncoder.encode(text, "UTF-8"))
        assertEquals(text, URLDecoder.decode(URLEncoder.encode(text, "UTF-8"), "UTF-8"))
    }

    @Test fun decimalsAreFormatted() {
        assertEquals("2.5", "%.1f".format(2.46))
        assertEquals("0.07", "%.2f".format(0.07))
        assertEquals("-1.0", "%.1f".format(-0.96))
        assertEquals("10.0", "%.1f".format(9.99))
    }

    @Test fun clockReadsNaturally() {
        assertEquals("0:05", clock(5_000))
        assertEquals("12:05", clock(725_000))
        assertEquals("1:00:05", clock(3_605_000))
    }

    @Test fun formattedNotesSplitIntoRunsInOrder() {
        val text = RichText.plain("one two").applyStyle(InlineStyle.BOLD, 4, 7)
        assertEquals(listOf("one ", "two"), text.runs().map { it.text })
    }
}

class AdtsTest {
    private val folder = newFolder()
    private fun file(bytes: ByteArray) = File(folder, "${UUID.randomUUID()}.aac").apply { writeBytes(bytes) }

    @Test fun lengthComesFromTheFrames() {
        val info = Adts.inspect(file(adts(4307)))
        assertEquals(4307, info.frames)
        assertEquals(44_100, info.sampleRate)
        assertEquals(100_008, info.durationMs)
        assertFalse(info.hasBrokenTail)
    }

    @Test fun aRecordingCutOffMidFrameKeepsEverythingBeforeIt() {
        val whole = adts(50)
        val file = file(whole + adts(1).copyOf(40))
        val info = Adts.repair(file)
        assertEquals(50, info.frames)
        assertContentEquals(whole, file.readBytes())
    }

    @Test fun anEmptyOrDamagedFileHasNoFrames() {
        assertEquals(0, Adts.inspect(file(ByteArray(0))).frames)
        assertEquals(0, Adts.inspect(file(ByteArray(5000) { 7 })).frames)
        assertEquals(0, Adts.inspect(File(folder, "missing.aac")).frames)
    }

    @Test fun partsStartAndEndOnWholeFramesAndCoverTheRecording() {
        val source = file(adts(1000))
        val first = File(folder, "first.aac")
        val second = File(folder, "second.aac")
        assertTrue(Adts.cut(source, 0, 10_000, first))
        assertTrue(Adts.cut(source, 10_000, 60_000, second))
        assertContentEquals(source.readBytes(), first.readBytes() + second.readBytes())
        assertEquals(10_007, Adts.inspect(first).durationMs)
        assertFalse(Adts.cut(source, 60_000, 70_000, File(folder, "none.aac")))
    }
}

private fun assertWorked(result: AiResult<String>): String = assertIs<AiResult.Success<String>>(result, result.toString()).value

class ProxyTransportTest {
    private val folder = newFolder()
    private val audio = File(folder, "audio.aac").apply { writeBytes(adts(500)) }
    private fun request(whole: Boolean = true) = GeminiRequest(
        modelId = "model-x", systemInstruction = "", prompt = "", audioFile = audio, audioStartMs = 2_000, audioEndMs = 5_000,
        transcription = AudioTranscriptionConfig(), uploadWholeFile = whole
    )

    @Test fun uploadsThenAsksAsTheProxyExpects() = runBlocking {
        val proxy = FakeProxy()
        val result = proxy.transport(folder, planId = " plan-9 ").execute(request())
        assertEquals(4, JSONObject(assertWorked(result)).getJSONArray("turns").length())
        assertContentEquals(audio.readBytes(), proxy.uploads.single())
        assertTrue(proxy.requests.all { it.headers["X-Install-Id"] == "install-1" && it.headers["X-RC-User"] == "plan-9" })
        val start = proxy.requests.first()
        assertEquals("start", start.headers["X-Goog-Upload-Command"])
        assertEquals("50000", start.headers["X-Goog-Upload-Header-Content-Length"])
        assertEquals("upload, finalize", proxy.requests[1].headers["X-Goog-Upload-Command"])
        val ask = proxy.transcribeCalls().single()
        assertEquals("/v1beta/models/model-x:generateContent", ask.url.encodedPath)
        val body = JSONObject(ask.body.toByteArray().decodeToString())
        assertEquals("https://files.test/abc", body.getJSONArray("contents").getJSONObject(0).getJSONArray("parts").getJSONObject(0).getJSONObject("fileData").getString("fileUri"))
        assertTrue(body.getJSONObject("generationConfig").getJSONObject("audioTranscriptionConfig").getBoolean("diarization"))
    }

    @Test fun aPartOfALongRecordingIsCutAndCleanedUp() = runBlocking {
        val proxy = FakeProxy()
        assertWorked(proxy.transport(folder).execute(request(whole = false)))
        assertEquals(13_000.0, proxy.uploads.single().size.toDouble(), absoluteTolerance = 200.0)
        assertFalse(File(folder, "part_2000.aac").exists())
        assertTrue(proxy.requests.none { it.headers.contains("X-RC-User") })
    }

    @Test fun aBusyServiceIsAskedAgainAndCountedOnce() = runBlocking {
        val proxy = FakeProxy(mutableListOf(503 to "{}"))
        assertWorked(proxy.transport(folder).execute(request()))
        val ids = proxy.transcribeCalls().map { assertNotNull(it.headers["X-Operation-Id"]) }
        assertEquals(2, ids.size)
        assertEquals(1, ids.distinct().size)
    }

    @Test fun aUsedUpAllowanceIsExplained() = runBlocking {
        val proxy = FakeProxy(mutableListOf(402 to """{"error":"allowance_used_up"}"""))
        val result = proxy.transport(folder).execute(request())
        assertIs<AiResult.Failed>(result)
        assertTrue("RevenueCat ID" in result.message, result.message)
        assertNull(result.cause)
    }
}

/** The whole path on the real iPhone database, with a pretend microphone and a pretend proxy. */
class TrialFlowTest {
    private val folder = newFolder()
    private val database = openDatabase(File(folder, "test.db").path)
    private fun trial(recorder: Recorder, proxy: FakeProxy = FakeProxy()) =
        Trial(database, recorder, proxy.transport(folder), folder.path, CoroutineScope(Dispatchers.Default))

    private suspend fun Trial.waitForStatus(status: MeetingStatus) =
        withTimeout(20_000) { meetings.first { list -> list.any { it.status == status.name } } }.first()

    @Test fun recordSaveTranscribeRead() = runBlocking {
        val trial = trial(FakeRecorder(adts(1000)))
        trial.startRecording()
        withTimeout(20_000) { trial.activity.first { it.recordingId != null } }
        trial.waitForStatus(MeetingStatus.RECORDING)
        while (true) { trial.stopRecording(); if (trial.activity.value.recordingId == null) break; kotlinx.coroutines.delay(20) }
        val saved = trial.waitForStatus(MeetingStatus.SAVED)
        assertEquals(23_219, saved.durationMs)
        trial.transcribe(saved.id)
        val ready = trial.waitForStatus(MeetingStatus.READY)
        assertEquals(2, ready.participantCount)
        val segments = trial.transcript(saved.id).first()
        assertEquals(listOf("Speaker 1", "Speaker 2", "Speaker 1", "Speaker 2"), segments.map { it.speakerName })
        assertTrue(segments.first().text.startsWith("Good morning. Shall we start"))
        assertEquals(16, JSONArray(segments.first().wordsJson).length())
    }

    @Test fun anHourGoesUpInPartsThatFitTheService() = runBlocking {
        val frames = 60 * 60 * 44_100 / 1024
        val hour = adts(frames, frameBytes = 16)
        val proxy = FakeProxy()
        val trial = trial(FakeRecorder(hour), proxy)
        val meetingId = trial.addSample()
        File(File(folder, "recordings"), "$meetingId.aac").writeBytes(hour)
        val info = Adts.inspect(File(File(folder, "recordings"), "$meetingId.aac"))
        database.meetingDao().updateMeeting(database.meetingDao().getMeetingById(meetingId)!!.copy(status = "SAVED", durationMs = info.durationMs))
        trial.transcribe(meetingId)
        trial.waitForStatus(MeetingStatus.READY)
        assertEquals(GeminiChunkPlanner.plan(info.durationMs).size, proxy.uploads.size)
        assertTrue(proxy.uploads.size > 1)
        assertTrue(proxy.uploads.sumOf { it.size } >= hour.size)
    }

    @Test fun aRecordingLeftByACrashComesBack() = runBlocking {
        val before = trial(FakeRecorder(adts(1000) + adts(1).copyOf(30)))
        before.startRecording()
        before.waitForStatus(MeetingStatus.RECORDING)
        val audio = database.meetingDao().getMeetingsWithStatus("RECORDING").single().audioFilePath!!
        withTimeout(20_000) { while (!File(File(folder, "recordings"), audio).exists()) kotlinx.coroutines.delay(20) }
        val after = trial(FakeRecorder(null))
        after.recover()
        val saved = after.waitForStatus(MeetingStatus.SAVED)
        assertEquals(23_219, saved.durationMs)
        assertTrue(saved.title.endsWith("(recovered)"))
    }

    @Test fun aRefusedMicrophoneLeavesNothingBehind() = runBlocking {
        val trial = trial(FakeRecorder(null, refusal = "No microphone"))
        trial.startRecording()
        withTimeout(20_000) { trial.activity.first { it.problem == "No microphone" } }
        assertEquals(emptyList(), trial.meetings.first())
    }

    @Test fun aFailedTranscriptKeepsTheRecording() = runBlocking {
        val proxy = FakeProxy(mutableListOf(402 to """{"error":"allowance_used_up"}"""))
        val trial = trial(FakeRecorder(null), proxy)
        val id = trial.addSample()
        File(File(folder, "recordings"), "$id.aac").writeBytes(adts(500))
        trial.transcribe(id)
        withTimeout(20_000) { trial.activity.first { it.problem != null } }
        assertEquals(MeetingStatus.SAVED, MeetingStatus.valueOf(trial.waitForStatus(MeetingStatus.SAVED).status))
        assertTrue(File(File(folder, "recordings"), "$id.aac").exists())
    }

    @Test fun noteSearchWorksOnThePhonesDatabase() = runBlocking {
        // Search needs SQLite's full-text module, which has to be part of the iPhone build.
        fun note(id: String, title: String, text: String) = NoteEntity(
            id = id, title = title, workflow = "GENERAL", notebookId = null, createdAt = 1, updatedAt = 1, eventDate = null,
            pinned = false, isPrivate = false, status = "ACTIVE", answeredAt = null, metadataJson = "{}", archivedAt = null, plainText = text
        )
        database.noteDao().upsert(note("a", "Budget", "We agreed the budget for spring"))
        database.noteDao().upsert(note("b", "Garden", "Plant the tomatoes"))
        val found = database.noteDao().librarySearch(
            mode = 0, notebookId = null, spaceAny = 0, inWork = 0, inFaith = 0, inBible = 0, onlyRecordings = 0, onlyPinned = 0,
            anyType = 0, types = emptyList(), tagId = null, hideLocked = 0, workTypes = emptyList(), faithTypes = emptyList(),
            hideJournal = 0, journalTypes = emptyList(), match = "budg*", withTranscripts = 1, limit = 10, offset = 0
        )
        assertEquals(listOf("a"), found.map { it.id })
    }
}
