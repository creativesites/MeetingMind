package com.craftflowtechnologies.meetingmind.core.integrations.handoff

import android.app.BroadcastOptions
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import com.craftflowtechnologies.meetingmind.BuildConfig
import com.craftflowtechnologies.meetingmind.core.database.ActionItemEntity
import com.craftflowtechnologies.meetingmind.core.database.DecisionEntity
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.MeetingEntity
import com.craftflowtechnologies.meetingmind.core.database.PersonEntity
import com.craftflowtechnologies.meetingmind.core.database.SpeakerEntity
import com.craftflowtechnologies.meetingmind.core.database.TranscriptSegmentEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Hands a finished meeting to another app on the phone as structured data
 * (`meetingmind.meeting.v1`). Generic on purpose: any app can receive it, and
 * nothing leaves MeetingMind unless the person sends it. Spec:
 * docs/MEETING_HANDOFF.md.
 *
 * What goes out: title, time, named attendees, summary, decisions, action items
 * (owner, due, the line they came from). The transcript only when the person
 * asks for it. A confidential person's phone and email never go out.
 */
object MeetingHandoff {
    const val SCHEMA = "meetingmind.meeting.v1"
    const val MIME = "application/vnd.meetingmind.meeting+json"

    /** Explicit broadcast used for automatic sending to a chosen app (no UI to show). */
    const val ACTION_AUTO = "com.craftflowtechnologies.meetingmind.action.MEETING_HANDOFF"

    private val GENERIC_LABEL = Regex("""^(speaker|spk|person|unknown)\s*[-_#]?\s*\d*$""", RegexOption.IGNORE_CASE)
    private val ISO_DATE = Regex("""^\d{4}-\d{2}-\d{2}$""")
    private const val MAX_TRANSCRIPT_SEGMENTS = 10_000

    data class Input(
        val meeting: MeetingEntity,
        val speakers: List<SpeakerEntity>,
        val people: Map<String, PersonEntity>,
        val segments: List<TranscriptSegmentEntity>,
        val actionItems: List<ActionItemEntity>,
        val decisions: List<DecisionEntity>,
        val includeTranscript: Boolean,
        val appPackage: String,
        val versionName: String?,
        val zone: ZoneId,
        val draftRecap: Boolean = false,
    )

    private data class Attendee(val name: String, val isMe: Boolean, val email: String?, val phone: String?)

    /** Pure: everything needed is in [input]. */
    fun buildJson(input: Input): JSONObject {
        val m = input.meeting
        val iso = DateTimeFormatter.ISO_OFFSET_DATE_TIME
        fun at(ms: Long) = Instant.ofEpochMilli(ms).atZone(input.zone).toOffsetDateTime().format(iso)

        // Named speakers become attendees, one per person or name.
        val bySpeaker = HashMap<String, Attendee>()
        val attendees = LinkedHashMap<String, Attendee>()
        for (s in input.speakers.sortedBy { it.speakerIndex }) {
            val person = s.personId?.let { input.people[it] }
            val name = (person?.name ?: s.customName.ifBlank { s.originalLabel }).trim()
            if (name.isEmpty() || (person == null && GENERIC_LABEL.matches(name))) continue
            val share = person != null && !person.confidential
            val a = Attendee(
                name = name,
                isMe = person?.isSelf == true,
                email = if (share) firstOf(person!!.emailsJson) else null,
                phone = if (share) firstOf(person!!.phonesJson) else null,
            )
            val key = person?.id ?: name.lowercase()
            attendees.putIfAbsent(key, a)
            bySpeaker[s.id] = attendees.getValue(key)
        }

        val segmentText = input.segments.associate { it.id to it.text }
        fun evidence(json: String): String? = idsOf(json).firstNotNullOfOrNull { segmentText[it] }?.trim()?.take(300)

        val actions = JSONArray()
        for (a in input.actionItems) {
            val owner = a.assigneeSpeakerId?.let { bySpeaker[it] }
                ?: a.assigneeName?.trim()?.takeIf { it.isNotEmpty() }?.let { n ->
                    attendees.values.firstOrNull { it.name.equals(n, ignoreCase = true) } ?: Attendee(n, false, null, null)
                }
            val deadline = a.deadline?.trim()?.takeIf { it.isNotEmpty() }
            actions.put(JSONObject().apply {
                put("id", a.id)
                put("text", a.task)
                put("owner", owner?.let { personJson(it) } ?: JSONObject.NULL)
                if (deadline != null && ISO_DATE.matches(deadline)) {
                    put("dueAt", LocalDate.parse(deadline).atStartOfDay(input.zone).toOffsetDateTime().format(iso))
                } else {
                    put("dueAt", JSONObject.NULL)
                }
                put("dueText", deadline ?: JSONObject.NULL)
                put("done", a.isCompleted)
                put("evidence", evidence(a.sourceSegmentIdsJson) ?: JSONObject.NULL)
            })
        }

        val decisions = JSONArray()
        for (d in input.decisions) {
            decisions.put(JSONObject().apply {
                put("text", d.text)
                put("evidence", evidence(d.sourceSegmentIdsJson) ?: JSONObject.NULL)
            })
        }

        val transcript: Any = if (input.includeTranscript) {
            JSONArray().apply {
                input.segments.sortedBy { it.startMs }.take(MAX_TRANSCRIPT_SEGMENTS).forEach { s ->
                    val who = s.speakerId?.let { bySpeaker[it]?.name } ?: s.speakerName
                    put(JSONObject().apply {
                        put("speaker", who ?: JSONObject.NULL)
                        put("text", s.text)
                        put("startSec", s.startMs / 1000.0)
                    })
                }
            }
        } else JSONObject.NULL

        return JSONObject().apply {
            put("schema", SCHEMA)
            put("app", JSONObject().apply {
                put("package", input.appPackage)
                put("versionName", input.versionName ?: JSONObject.NULL)
            })
            put("meeting", JSONObject().apply {
                put("id", m.id)
                put("title", m.title.ifBlank { "Recording" })
                put("type", m.recordingType.lowercase())
                put("startedAt", at(m.createdAt))
                put("endedAt", if (m.durationMs > 0) at(m.createdAt + m.durationMs) else JSONObject.NULL)
                put("language", m.language.ifBlank { null } ?: JSONObject.NULL)
                put("attendees", JSONArray().apply { attendees.values.forEach { put(personJson(it)) } })
                put("summary", m.summaryText ?: JSONObject.NULL)
                put("decisions", decisions)
                put("actionItems", actions)
                put("keyQuotes", JSONArray())
                put("transcript", transcript)
            })
            put("options", JSONObject().apply { put("draftRecap", input.draftRecap) })
        }
    }

    /** Reads everything for one meeting. Null when it doesn't exist. */
    suspend fun load(context: Context, meetingId: String, includeTranscript: Boolean, draftRecap: Boolean = false): Input? {
        val db = MeetMindDatabase.getInstance(context)
        val meeting = db.meetingDao().getMeetingById(meetingId) ?: return null
        val speakers = db.speakerDao().getSpeakersForMeetingDirect(meetingId)
        val people = speakers.mapNotNull { it.personId }.distinct()
            .mapNotNull { id -> db.peopleDao().getById(id)?.takeIf { it.deletedAt == null } }
            .associateBy { it.id }
        return Input(
            meeting = meeting,
            speakers = speakers,
            people = people,
            segments = db.transcriptDao().getSegmentsForMeetingDirect(meetingId),
            actionItems = db.actionItemDao().getActionItemsForMeetingDirect(meetingId),
            decisions = db.decisionDao().getDecisionsForMeetingDirect(meetingId),
            includeTranscript = includeTranscript,
            appPackage = context.packageName,
            versionName = BuildConfig.VERSION_NAME,
            zone = ZoneId.systemDefault(),
            draftRecap = draftRecap,
        )
    }

    /** Writes the payload where the FileProvider may share it (cacheDir/exports/). */
    fun writeFile(context: Context, json: JSONObject): File {
        val dir = File(context.cacheDir, "exports/handoff").apply { mkdirs() }
        val id = json.getJSONObject("meeting").getString("id").replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(dir, "meeting-$id.json").apply { writeText(json.toString()) }
    }

    /** The share intent: a chooser target list filtered to apps that understand the format. */
    fun sendIntent(context: Context, file: File, json: JSONObject, targetPackage: String? = null): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val meeting = json.getJSONObject("meeting")
        return Intent(Intent.ACTION_SEND).apply {
            type = MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, meeting.getString("title"))
            putExtra(Intent.EXTRA_TEXT, plainText(meeting))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            targetPackage?.let { setPackage(it) }
        }
    }

    /** Apps on this phone that accept the format. */
    fun receivers(context: Context): List<Pair<String, String>> {
        val pm = context.packageManager
        val probe = Intent(Intent.ACTION_SEND).apply { type = MIME }
        return pm.queryIntentActivities(probe, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != context.packageName }
            .distinctBy { it.first }
    }

    /**
     * Sends without any UI to an app the person chose earlier: an explicit
     * broadcast with a read grant on the file. Returns false if nothing to send.
     */
    suspend fun sendAutomatically(context: Context, meetingId: String, targetPackage: String, includeTranscript: Boolean): Boolean {
        val input = load(context, meetingId, includeTranscript) ?: return false
        val json = buildJson(input)
        val file = writeFile(context, json)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.grantUriPermission(targetPackage, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        val intent = Intent(ACTION_AUTO).apply {
            setPackage(targetPackage)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            // Lets the receiver check getSentFromPackage() and ignore anyone pretending to be us.
            val options = BroadcastOptions.makeBasic().setShareIdentityEnabled(true)
            context.sendBroadcast(intent, null, options.toBundle())
        } else {
            context.sendBroadcast(intent)
        }
        return true
    }

    fun plainText(meeting: JSONObject): String = buildString {
        append(meeting.getString("title"))
        meeting.optString("summary").takeIf { it.isNotBlank() && it != "null" }?.let { append("\n\n").append(it) }
        val actions = meeting.optJSONArray("actionItems")
        if (actions != null && actions.length() > 0) {
            append("\n\nAction items:")
            for (i in 0 until actions.length()) append("\n• ").append(actions.getJSONObject(i).getString("text"))
        }
    }

    private fun personJson(a: Attendee) = JSONObject().apply {
        put("name", a.name)
        put("isMe", a.isMe)
        put("email", a.email ?: JSONObject.NULL)
        put("phone", a.phone ?: JSONObject.NULL)
    }

    private fun firstOf(jsonArray: String): String? =
        runCatching { JSONArray(jsonArray).optString(0).takeIf { it.isNotBlank() } }.getOrNull()

    private fun idsOf(json: String): List<String> =
        runCatching { JSONArray(json).let { arr -> (0 until arr.length()).map { arr.getString(it) } } }.getOrDefault(emptyList())
}
