package com.craftflowtechnologies.meetingmind.core.circles2

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** What the composer sends. There is deliberately no uid or name field: the Worker knows the caller from the token. */
data class CreatePostRequest(
    val circleId: String,
    val type: PostType,
    val body: String,
    val verseRef: String? = null,
    val anonymous: Boolean = false,
    /** Photos on the post. Each was uploaded through the Worker first. */
    val attachments: List<MediaAttachment> = emptyList(),
    val requestId: String? = null,
    val meta: PostMeta? = null
)

val MediaAttachment.w: Int? get() = null
val MediaAttachment.h: Int? get() = null

data class CreatedPost(val postId: String, val pending: Boolean)
data class CreateCircleRequest(val name: String, val template: String, val vocab: String, val displayName: String, val settings: CircleSettings, val requestId: String = java.util.UUID.randomUUID().toString(), val description: String = "", val space: String = "faith")

/** The Worker's endpoints (server/circles-api). Every call returns a result: nothing here throws to the UI. */
interface CirclesApi {
    /** False when no base URL is configured: the UI shows "Circles isn't connected yet". */
    val isConfigured: Boolean

    suspend fun createCircle(req: CreateCircleRequest): CirclesResult<String>
    suspend fun updateCircle(circleId: String, name: String?, vocab: String?, settings: CircleSettings?, description: String? = null, coverPath: String? = null): CirclesResult<Unit>
    suspend fun myCircles(): CirclesResult<List<String>>
    /** Moves the circles of the guest account [guestToken] belongs to over to the caller. Returns the circle ids moved. */
    suspend fun adoptGuestCircles(guestToken: String): CirclesResult<List<String>>
    /**
     * Tells the Worker this phone is signed in as the caller (docs/CIRCLES_ACCOUNT_RECOVERY.md). When the phone last
     * belonged to another account that still has circles, the answer says how to get back to it.
     */
    suspend fun registerDevice(ids: DeviceIds): CirclesResult<DeviceCheck> = CirclesFailure.notConnected.asResult()
    suspend fun createInvite(circleId: String, expiresInDays: Int = 7, maxUses: Int = 50): CirclesResult<Invite>
    suspend fun createEmailInvite(circleId: String, email: String, expiresInDays: Int = 7, maxUses: Int = 50): CirclesResult<Invite>
    suspend fun revokeInvite(code: String): CirclesResult<Unit>
    /** [pasted] is whatever the person pasted; the Worker extracts the code. Returns the circle id. */
    suspend fun join(pasted: String, displayName: String): CirclesResult<JoinOutcome>
    suspend fun leave(circleId: String): CirclesResult<Unit>
    suspend fun removeMember(circleId: String, targetUid: String): CirclesResult<Unit>
    suspend fun setRole(circleId: String, targetUid: String, role: Role): CirclesResult<Unit>
    suspend fun setMute(circleId: String, muted: Boolean): CirclesResult<Unit>
    /** Let a waiting person in (approve) or turn them away. Admins only. */
    suspend fun decideJoin(circleId: String, uid: String, approve: Boolean): CirclesResult<Unit>
    /** A display title such as "Pastor". Null clears it. Admins only. */
    suspend fun setTitle(circleId: String, targetUid: String, title: String?): CirclesResult<Unit>
    /** Pin a post to the top, or unpin with null. Admins only. */
    suspend fun pinPost(circleId: String, postId: String?): CirclesResult<Unit>
    suspend fun createEvent(circleId: String, draft: EventDraft): CirclesResult<String>
    suspend fun updateEvent(circleId: String, eventId: String, draft: EventDraft): CirclesResult<Unit>
    suspend fun cancelEvent(circleId: String, eventId: String): CirclesResult<Unit>
    suspend fun rsvp(circleId: String, eventId: String, answer: RsvpAnswer): CirclesResult<Unit>

    suspend fun createPost(req: CreatePostRequest): CirclesResult<CreatedPost>
    suspend fun approvePost(circleId: String, postId: String): CirclesResult<Unit>
    suspend fun rejectPost(circleId: String, postId: String): CirclesResult<Unit>
    suspend fun editPost(circleId: String, postId: String, body: String): CirclesResult<Unit>
    suspend fun addUpdate(circleId: String, postId: String, body: String): CirclesResult<Unit>
    suspend fun markAnswered(circleId: String, postId: String): CirclesResult<Unit>
    suspend fun setWorkStatus(circleId: String, postId: String, status: WorkStatus): CirclesResult<Unit> = CirclesFailure.notConnected.asResult()
    suspend fun claimTask(circleId: String, postId: String): CirclesResult<Unit> = CirclesFailure.notConnected.asResult()
    suspend fun toggleChecklistItem(circleId: String, postId: String, itemId: String, done: Boolean? = null): CirclesResult<Unit> = CirclesFailure.notConnected.asResult()
    suspend fun deletePost(circleId: String, postId: String): CirclesResult<Unit>
    /** Returns true if this person had already prayed. */
    suspend fun prayed(circleId: String, postId: String): CirclesResult<Boolean>
    suspend fun react(circleId: String, postId: String, kind: ReactionKind?): CirclesResult<Unit>
    suspend fun syncCounts(circleId: String, postId: String): CirclesResult<Unit>
    suspend fun report(circleId: String, postId: String, reason: String): CirclesResult<Unit>
    suspend fun reportMessage(circleId: String, messageId: String, reason: String): CirclesResult<Unit>

    suspend fun createPoll(circleId: String, question: String, options: List<String>, multi: Boolean, closesAt: Long? = null, correctOptionIndex: Int? = null, explanation: String? = null): CirclesResult<Unit>
    suspend fun closePoll(circleId: String, pollId: String): CirclesResult<Unit>
    suspend fun startChain(circleId: String, title: String, postId: String?): CirclesResult<Unit>
    suspend fun celebrate(circleId: String, kind: CelebrationKind, text: String, companion: String?, postId: String? = null): CirclesResult<Unit>

    /** A comment by the hidden author of my own anonymous request. The Worker writes it with no uid. */
    suspend fun commentAsAuthor(circleId: String, postId: String, body: String, parentId: String?): CirclesResult<Unit>

    /** Pin a message to the top of the chat, or unpin with null. Admins only. */
    suspend fun pinMessage(circleId: String, messageId: String?): CirclesResult<Unit>
    /** Step one of an upload: the Worker checks the member, kind, mime and size, and returns a 15-minute ticket. */
    suspend fun createUploadTicket(circleId: String, kind: MediaKind, mime: String, bytes: Long, durationMs: Long?, name: String?): CirclesResult<UploadTicket>
    /** Step two: the raw bytes. Returns the stored path. */
    suspend fun uploadMedia(ticketId: String, mime: String, bytes: ByteArray): CirclesResult<String>
    /** Member only. The bytes of one stored file. */
    suspend fun downloadMedia(circleId: String, path: String): CirclesResult<ByteArray>
    /** Deletes an uploaded media object (uploader or admin). */
    suspend fun deleteMedia(circleId: String, path: String): CirclesResult<Unit>
    /** An image, video, voice or file message, from an upload the caller made. The Worker writes it. */
    suspend fun sendMessage(circleId: String, kind: MediaKind, uploadPath: String, text: String, replyTo: String?, durationMs: Long?, name: String?, requestId: String? = null): CirclesResult<Unit>
    suspend fun registerToken(token: String): CirclesResult<Unit>
    suspend fun unregisterToken(token: String): CirclesResult<Unit>
    /**
     * After a chat message is written: the Worker pushes it to members whose settings allow. [messageId] lets it
     * find who was mentioned or replied to (they hear even a muted circle); without it older behaviour applies.
     */
    suspend fun notifyChat(circleId: String, hasMentions: Boolean, messageId: String? = null): CirclesResult<Unit> = CirclesResult.Ok(Unit)
    /** My Circles notification settings (users/{uid}.notify), with defaults filled in. */
    suspend fun getNotifyPrefs(): CirclesResult<NotifyPrefs> = CirclesFailure.notConnected.asResult()
    /** Saves the global part of [prefs] (not the per-circle settings). Returns what was stored. */
    suspend fun setNotifyPrefs(prefs: NotifyPrefs): CirclesResult<NotifyPrefs> = CirclesFailure.notConnected.asResult()
    /** One circle's setting. [cats] is used with [CircleNotifyMode.Custom]. Returns the stored settings. */
    suspend fun setCircleNotify(circleId: String, mode: CircleNotifyMode, cats: Map<NotifyCat, Boolean>? = null): CirclesResult<NotifyPrefs> = CirclesFailure.notConnected.asResult()

    /** Sets my profile photo. Returns the new avatar version, which the Worker writes onto each of my member docs. */
    suspend fun uploadAvatar(bytes: ByteArray, mime: String): CirclesResult<Long> = CirclesFailure.notConnected.asResult()
    /** Removes my profile photo everywhere. */
    suspend fun removeAvatar(): CirclesResult<Unit> = CirclesFailure.notConnected.asResult()
    /** A member's profile photo, for members of [circleId] only. */
    suspend fun downloadAvatar(circleId: String, uid: String): CirclesResult<ByteArray> = CirclesFailure.notConnected.asResult()

    /** Marks a member external (or not). Owner and admins only, work circles only. The Worker writes members/{uid}.external. */
    suspend fun setExternal(circleId: String, uid: String, external: Boolean): CirclesResult<Unit> = CirclesFailure.notConnected.asResult()
    /** Sets a decision's status. The post's author, an admin or a moderator may. Decision posts only. */
    suspend fun setDecisionStatus(circleId: String, postId: String, status: DecisionStatus): CirclesResult<Unit> = CirclesFailure.notConnected.asResult()
    /** What an invite code leads to, before joining. Changes nothing. [code] is the bare code (see InviteCodes). */
    suspend fun previewInvite(code: String): CirclesResult<InvitePreview> = CirclesFailure.notConnected.asResult()
    /** The Table: claim an unclaimed bring item, or release it (release is for the holder, or an admin). */
    suspend fun claimBringItem(circleId: String, eventId: String, itemId: String, claim: Boolean): CirclesResult<Unit> = CirclesFailure.notConnected.asResult()
}

/** Used when CIRCLES_API_URL is empty. Every call says so plainly. */
object NotConfiguredCirclesApi : CirclesApi {
    override val isConfigured = false
    private fun <T> no(): CirclesResult<T> = CirclesFailure.notConnected.asResult()
    override suspend fun createCircle(req: CreateCircleRequest) = no<String>()
    override suspend fun updateCircle(circleId: String, name: String?, vocab: String?, settings: CircleSettings?, description: String?, coverPath: String?) = no<Unit>()
    override suspend fun pinMessage(circleId: String, messageId: String?) = no<Unit>()
    override suspend fun createUploadTicket(circleId: String, kind: MediaKind, mime: String, bytes: Long, durationMs: Long?, name: String?) = no<UploadTicket>()
    override suspend fun uploadMedia(ticketId: String, mime: String, bytes: ByteArray) = no<String>()
    override suspend fun downloadMedia(circleId: String, path: String) = no<ByteArray>()
    override suspend fun deleteMedia(circleId: String, path: String) = no<Unit>()
    override suspend fun sendMessage(circleId: String, kind: MediaKind, uploadPath: String, text: String, replyTo: String?, durationMs: Long?, name: String?, requestId: String?) = no<Unit>()
    override suspend fun myCircles() = no<List<String>>()
    override suspend fun adoptGuestCircles(guestToken: String) = no<List<String>>()
    override suspend fun createInvite(circleId: String, expiresInDays: Int, maxUses: Int) = no<Invite>()
    override suspend fun createEmailInvite(circleId: String, email: String, expiresInDays: Int, maxUses: Int) = no<Invite>()
    override suspend fun revokeInvite(code: String) = no<Unit>()
    override suspend fun join(pasted: String, displayName: String) = no<JoinOutcome>()
    override suspend fun decideJoin(circleId: String, uid: String, approve: Boolean) = no<Unit>()
    override suspend fun setTitle(circleId: String, targetUid: String, title: String?) = no<Unit>()
    override suspend fun pinPost(circleId: String, postId: String?) = no<Unit>()
    override suspend fun createEvent(circleId: String, draft: EventDraft) = no<String>()
    override suspend fun updateEvent(circleId: String, eventId: String, draft: EventDraft) = no<Unit>()
    override suspend fun cancelEvent(circleId: String, eventId: String) = no<Unit>()
    override suspend fun rsvp(circleId: String, eventId: String, answer: RsvpAnswer) = no<Unit>()
    override suspend fun leave(circleId: String) = no<Unit>()
    override suspend fun removeMember(circleId: String, targetUid: String) = no<Unit>()
    override suspend fun setRole(circleId: String, targetUid: String, role: Role) = no<Unit>()
    override suspend fun setMute(circleId: String, muted: Boolean) = no<Unit>()
    override suspend fun createPost(req: CreatePostRequest) = no<CreatedPost>()
    override suspend fun approvePost(circleId: String, postId: String) = no<Unit>()
    override suspend fun rejectPost(circleId: String, postId: String) = no<Unit>()
    override suspend fun editPost(circleId: String, postId: String, body: String) = no<Unit>()
    override suspend fun addUpdate(circleId: String, postId: String, body: String) = no<Unit>()
    override suspend fun markAnswered(circleId: String, postId: String) = no<Unit>()
    override suspend fun setWorkStatus(circleId: String, postId: String, status: WorkStatus) = no<Unit>()
    override suspend fun claimTask(circleId: String, postId: String) = no<Unit>()
    override suspend fun toggleChecklistItem(circleId: String, postId: String, itemId: String, done: Boolean?) = no<Unit>()
    override suspend fun deletePost(circleId: String, postId: String) = no<Unit>()
    override suspend fun prayed(circleId: String, postId: String) = no<Boolean>()
    override suspend fun react(circleId: String, postId: String, kind: ReactionKind?) = no<Unit>()
    override suspend fun syncCounts(circleId: String, postId: String) = no<Unit>()
    override suspend fun report(circleId: String, postId: String, reason: String) = no<Unit>()
    override suspend fun reportMessage(circleId: String, messageId: String, reason: String) = no<Unit>()
    override suspend fun createPoll(circleId: String, question: String, options: List<String>, multi: Boolean, closesAt: Long?, correctOptionIndex: Int?, explanation: String?) = no<Unit>()
    override suspend fun closePoll(circleId: String, pollId: String) = no<Unit>()
    override suspend fun startChain(circleId: String, title: String, postId: String?) = no<Unit>()
    override suspend fun celebrate(circleId: String, kind: CelebrationKind, text: String, companion: String?, postId: String?) = no<Unit>()
    override suspend fun commentAsAuthor(circleId: String, postId: String, body: String, parentId: String?) = no<Unit>()
    override suspend fun registerToken(token: String) = no<Unit>()
    override suspend fun unregisterToken(token: String) = no<Unit>()
    override suspend fun notifyChat(circleId: String, hasMentions: Boolean, messageId: String?) = no<Unit>()
    override suspend fun setExternal(circleId: String, uid: String, external: Boolean) = no<Unit>()
    override suspend fun setDecisionStatus(circleId: String, postId: String, status: DecisionStatus) = no<Unit>()
    override suspend fun previewInvite(code: String) = no<InvitePreview>()
    override suspend fun claimBringItem(circleId: String, eventId: String, itemId: String, claim: Boolean) = no<Unit>()
}

/** JSON bodies, kept pure so tests can assert exactly what leaves the phone. */
object CirclesJson {
    fun settings(s: CircleSettings): JSONObject = JSONObject()
        .put("allowedTypes", JSONArray(s.allowedTypes.map { it.wire }))
        .put("whoCanInvite", s.whoCanInvite.wire)
        .put("prayerApproval", s.prayerApproval)
        .put("joinApproval", s.joinApproval)
        .put("reactions", JSONArray(s.reactions.map { it.wire }))
        .put("guidelines", s.guidelines)
        .put("space", s.space)

    /** Always sends the bring list: the draft's list replaces the event's list (an empty list clears it). */
    fun event(circleId: String, d: EventDraft): JSONObject = JSONObject()
        .put("circleId", circleId).put("title", d.title).put("description", d.description)
        .put("location", d.location).put("onlineUrl", d.onlineUrl ?: "")
        .put("startsAt", d.startsAt).put("endsAt", d.endsAt).put("timeZone", d.timeZone)
        .put("bringList", JSONArray(d.bringList))

    fun postMeta(m: PostMeta): JSONObject = JSONObject().apply {
        if (!m.sourceKind.isNullOrBlank()) put("sourceKind", m.sourceKind)
        if (!m.sourceId.isNullOrBlank()) put("sourceId", m.sourceId)
        if (!m.assigneeUid.isNullOrBlank()) put("assigneeUid", m.assigneeUid)
        if (!m.assigneeName.isNullOrBlank()) put("assigneeName", m.assigneeName)
        if (!m.dueText.isNullOrBlank()) put("dueText", m.dueText)
        if (m.dueAt != null) put("dueAt", m.dueAt)
        if (m.priority != null) put("priority", m.priority.wire)
        if (!m.blockedOn.isNullOrBlank()) put("blockedOn", m.blockedOn)
        if (!m.decisionOwner.isNullOrBlank()) put("decisionOwner", m.decisionOwner)
        if (!m.meetingDate.isNullOrBlank()) put("meetingDate", m.meetingDate)
        if (m.tags.isNotEmpty()) put("tags", JSONArray(m.tags))
        m.decisionStatus?.let { put("decisionStatus", it.wire) }
        if (!m.replacesPostId.isNullOrBlank()) put("replacesPostId", m.replacesPostId)
        m.share?.let { put("share", it.toJson()) }
        if (m.checklist.isNotEmpty()) {
            put("checklist", JSONArray(m.checklist.map { item ->
                JSONObject()
                    .put("id", item.id)
                    .put("text", item.text)
                    .put("done", item.done)
            }))
        }
    }

    fun createPost(r: CreatePostRequest): JSONObject = JSONObject()
        .put("circleId", r.circleId).put("type", r.type.wire).put("body", r.body)
        .put("anonymous", r.anonymous)
        .apply { if (!r.verseRef.isNullOrBlank()) put("verseRef", r.verseRef) }
        .apply { if (!r.requestId.isNullOrBlank()) put("requestId", r.requestId) }
        .apply {
            if (r.attachments.isNotEmpty()) {
                put("attachments", JSONArray(r.attachments.map { a ->
                    JSONObject().put("path", a.path).put("mime", a.mime).put("bytes", a.bytes).apply {
                        if (a.durationMs != null) put("durationMs", a.durationMs)
                        if (a.w != null) put("w", a.w)
                        if (a.h != null) put("h", a.h)
                        if (a.name != null) put("name", a.name)
                    }
                }))
            }
        }
        .apply {
            val m = r.meta
            if (m != null && !m.isEmpty) {
                put("meta", postMeta(m))
            }
        }

    fun commentAsAuthor(circleId: String, postId: String, body: String, parentId: String?): JSONObject = JSONObject()
        .put("circleId", circleId).put("postId", postId).put("body", body.take(2000))
        .apply { if (parentId != null) put("parentId", parentId) }

    fun createCircle(r: CreateCircleRequest): JSONObject = JSONObject()
        .put("name", r.name).put("template", r.template).put("vocab", r.vocab)
        .put("displayName", r.displayName).put("settings", settings(r.settings)).put("requestId", r.requestId)
        .put("description", r.description).put("space", r.space)

    fun emailInvite(circleId: String, email: String, expiresInDays: Int, maxUses: Int): JSONObject = JSONObject()
        .put("circleId", circleId).put("email", email).put("expiresInDays", expiresInDays).put("maxUses", maxUses)
}

/**
 * HTTP client for the Worker. [tokenProvider] returns a fresh Firebase ID token; the Worker verifies it.
 * Errors from the Worker (`{ok:false,error:{code,message}}`) become [CirclesFailure] with the Worker's
 * own plain-English message.
 */
class HttpCirclesApi(
    private val baseUrl: String,
    private val tokenProvider: suspend () -> CirclesResult<String>,
    private val client: OkHttpClient
) : CirclesApi {
    override val isConfigured: Boolean = baseUrl.isNotBlank()
    private val root = baseUrl.trim().trimEnd('/')
    private val json = "application/json; charset=utf-8".toMediaType()

    /** One request already built. Same error mapping as [post]; never throws. */
    private fun runRequest(request: Request): CirclesResult<JSONObject> = try {
        client.newCall(request).execute().use { res ->
            val text = res.body?.string().orEmpty()
            val obj = try { JSONObject(text) } catch (e: JSONException) { null }
            if (res.isSuccessful && obj != null && obj.optBoolean("ok", false)) CirclesResult.Ok(obj)
            else CirclesResult.Err(failureFrom(res.code, obj, res.header("X-Request-Id")))
        }
    } catch (e: IOException) {
        CirclesFailure.offline.asResult()
    } catch (e: RuntimeException) {
        CirclesFailure.server().asResult()
    }

    /** One POST. Never throws. */
    suspend fun call(endpoint: String, body: JSONObject = JSONObject()): CirclesResult<JSONObject> {
        if (!isConfigured) return CirclesFailure.notConnected.asResult()
        val token = when (val t = tokenProvider()) {
            is CirclesResult.Ok -> t.value
            is CirclesResult.Err -> return t
        }
        return withContext(Dispatchers.IO) { post(endpoint, body, token) }
    }

    private fun post(endpoint: String, body: JSONObject, token: String): CirclesResult<JSONObject> {
        val request = try {
            Request.Builder().url("$root/v1/$endpoint").header("Authorization", "Bearer $token")
                .post(body.toString().toRequestBody(json)).build()
        } catch (e: IllegalArgumentException) {
            return CirclesFailure.notConnected.asResult()
        }
        return try {
            client.newCall(request).execute().use { res ->
                val text = res.body?.string().orEmpty()
                val obj = try { JSONObject(text) } catch (e: JSONException) { null }
                if (res.isSuccessful && obj != null && obj.optBoolean("ok", false)) CirclesResult.Ok(obj)
                else CirclesResult.Err(failureFrom(res.code, obj, res.header("X-Request-Id") ?: obj?.optString("requestId")?.takeIf { it.isNotBlank() }))
            }
        } catch (e: IOException) {
            CirclesFailure.offline.asResult()
        } catch (e: RuntimeException) {
            CirclesFailure.server().asResult()
        }
    }

    private fun failureFrom(status: Int, obj: JSONObject?, requestId: String?): CirclesFailure {
        val err = obj?.optJSONObject("error")
        val rawCode = err?.optString("code")?.takeIf { it.isNotBlank() }
        val rawMessage = err?.optString("message")?.takeIf { it.isNotBlank() }
        // The Worker's router answers an endpoint it doesn't have yet (an older deploy) with a bare "Not found".
        // Say that plainly, and don't let it read as "that code or circle wasn't found".
        val routeMissing = status == 404 && rawCode == "not_found" && rawMessage == "Not found"
        val code = if (routeMissing) "unavailable" else rawCode
        val message = if (routeMissing) "This isn't available yet. Please try again later." else rawMessage
        val kind = when {
            status == 401 -> FailureKind.SignedOut
            status == 404 -> FailureKind.NotFound
            status == 429 -> FailureKind.RateLimited
            status in 400..499 -> FailureKind.Rejected
            else -> FailureKind.Server
        }
        val fallback = when (kind) {
            FailureKind.SignedOut -> CirclesFailure.signedOut.message
            FailureKind.RateLimited -> "You're doing that too fast. Please wait a bit and try again."
            else -> CirclesFailure.server().message
        }
        return CirclesFailure(kind, message ?: fallback, code, requestId, status)
    }

    private suspend fun unit(endpoint: String, body: JSONObject): CirclesResult<Unit> = call(endpoint, body).map { }

    override suspend fun createCircle(req: CreateCircleRequest): CirclesResult<String> =
        call("createCircle", CirclesJson.createCircle(req)).flatMap { str(it, "circleId") }

    override suspend fun updateCircle(circleId: String, name: String?, vocab: String?, settings: CircleSettings?, description: String?, coverPath: String?) =
        unit("updateCircle", JSONObject().put("circleId", circleId).apply {
            if (name != null) put("name", name)
            if (vocab != null) put("vocab", vocab)
            if (settings != null) put("settings", CirclesJson.settings(settings))
            if (description != null) put("description", description)
            if (coverPath != null) put("coverPath", coverPath)
        })

    override suspend fun adoptGuestCircles(guestToken: String): CirclesResult<List<String>> =
        call("adoptGuestCircles", JSONObject().put("guestToken", guestToken)).map { o ->
            val a = o.optJSONArray("moved") ?: JSONArray()
            (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() } }
        }

    override suspend fun registerDevice(ids: DeviceIds): CirclesResult<DeviceCheck> =
        call("registerDevice", JSONObject().apply {
            ids.androidId?.let { put("androidId", it) }
            ids.secret?.let { put("secret", it) }
        }).map { o -> DeviceCheck.parse(o) }

    override suspend fun myCircles(): CirclesResult<List<String>> = call("myCircles").map { o ->
        val a = o.optJSONArray("circleIds") ?: JSONArray()
        (0 until a.length()).mapNotNull { a.optString(it).takeIf { s -> s.isNotBlank() } }
    }

    override suspend fun createInvite(circleId: String, expiresInDays: Int, maxUses: Int) =
        call("createInvite", JSONObject().put("circleId", circleId).put("expiresInDays", expiresInDays).put("maxUses", maxUses))
            .flatMap { o ->
                val code = o.optString("code")
                if (code.isBlank()) CirclesFailure.server().asResult() else CirclesResult.Ok(Invite(code, o.optString("expiresAt").ifBlank { null }, if (o.has("maxUses")) o.optInt("maxUses") else null))
            }

    override suspend fun createEmailInvite(circleId: String, email: String, expiresInDays: Int, maxUses: Int): CirclesResult<Invite> =
        call("createEmailInvite", CirclesJson.emailInvite(circleId, email, expiresInDays, maxUses))
            .flatMap { o ->
                val code = o.optString("code")
                if (code.isBlank()) CirclesFailure.server().asResult() else CirclesResult.Ok(Invite(code, o.optString("expiresAt").ifBlank { null }, if (o.has("maxUses")) o.optInt("maxUses") else null))
            }

    override suspend fun revokeInvite(code: String) = unit("revokeInvite", JSONObject().put("code", code))
    override suspend fun join(pasted: String, displayName: String): CirclesResult<JoinOutcome> =
        call("join", JSONObject().put("code", pasted.take(2000)).put("displayName", displayName))
            .flatMap { o -> str(o, "circleId").map { JoinOutcome(it, o.optBoolean("pending", false)) } }
    override suspend fun leave(circleId: String) = unit("leave", JSONObject().put("circleId", circleId))
    override suspend fun removeMember(circleId: String, targetUid: String) = unit("removeMember", JSONObject().put("circleId", circleId).put("targetUid", targetUid))
    override suspend fun setRole(circleId: String, targetUid: String, role: Role) = unit("setRole", JSONObject().put("circleId", circleId).put("targetUid", targetUid).put("role", role.wire))
    override suspend fun setMute(circleId: String, muted: Boolean) = unit("setMute", JSONObject().put("circleId", circleId).put("muted", muted))
    override suspend fun decideJoin(circleId: String, uid: String, approve: Boolean) =
        unit("decideJoin", JSONObject().put("circleId", circleId).put("uid", uid).put("approve", approve))
    override suspend fun setTitle(circleId: String, targetUid: String, title: String?) =
        unit("setTitle", JSONObject().put("circleId", circleId).put("targetUid", targetUid).put("title", title ?: JSONObject.NULL))
    override suspend fun pinPost(circleId: String, postId: String?) =
        unit("pinPost", JSONObject().put("circleId", circleId).put("postId", postId ?: JSONObject.NULL))
    override suspend fun createEvent(circleId: String, draft: EventDraft): CirclesResult<String> =
        call("createEvent", CirclesJson.event(circleId, draft)).flatMap { str(it, "eventId") }
    override suspend fun updateEvent(circleId: String, eventId: String, draft: EventDraft) =
        unit("updateEvent", CirclesJson.event(circleId, draft).put("eventId", eventId))
    override suspend fun cancelEvent(circleId: String, eventId: String) =
        unit("cancelEvent", JSONObject().put("circleId", circleId).put("eventId", eventId))
    override suspend fun rsvp(circleId: String, eventId: String, answer: RsvpAnswer) =
        unit("rsvp", JSONObject().put("circleId", circleId).put("eventId", eventId).put("status", answer.wire))

    override suspend fun createPost(req: CreatePostRequest): CirclesResult<CreatedPost> =
        call("createPost", CirclesJson.createPost(req)).flatMap { o ->
            val id = o.optString("postId")
            if (id.isBlank()) CirclesFailure.server().asResult() else CirclesResult.Ok(CreatedPost(id, o.optString("status") == "pending"))
        }

    override suspend fun approvePost(circleId: String, postId: String) = unit("approvePost", post(circleId, postId))
    override suspend fun rejectPost(circleId: String, postId: String) = unit("rejectPost", post(circleId, postId))
    override suspend fun editPost(circleId: String, postId: String, body: String) = unit("editPost", post(circleId, postId).put("body", body))
    override suspend fun addUpdate(circleId: String, postId: String, body: String) = unit("addUpdate", post(circleId, postId).put("body", body))
    override suspend fun markAnswered(circleId: String, postId: String) = unit("markAnswered", post(circleId, postId))
    override suspend fun setWorkStatus(circleId: String, postId: String, status: WorkStatus) = unit("setWorkStatus", post(circleId, postId).put("status", status.wire))
    override suspend fun claimTask(circleId: String, postId: String) = unit("claimTask", post(circleId, postId))
    override suspend fun toggleChecklistItem(circleId: String, postId: String, itemId: String, done: Boolean?): CirclesResult<Unit> =
        unit("toggleChecklistItem", JSONObject().put("circleId", circleId).put("postId", postId).put("itemId", itemId).apply {
            if (done != null) put("done", done)
        })
    override suspend fun deletePost(circleId: String, postId: String) = unit("deletePost", post(circleId, postId))
    override suspend fun prayed(circleId: String, postId: String): CirclesResult<Boolean> = call("prayed", post(circleId, postId)).map { it.optBoolean("alreadyPrayed", false) }
    override suspend fun react(circleId: String, postId: String, kind: ReactionKind?) =
        unit("react", post(circleId, postId).put("kind", kind?.wire ?: JSONObject.NULL))
    override suspend fun syncCounts(circleId: String, postId: String) = unit("syncCounts", post(circleId, postId))
    override suspend fun report(circleId: String, postId: String, reason: String) = unit("report", post(circleId, postId).put("reason", reason))
    override suspend fun reportMessage(circleId: String, messageId: String, reason: String) = unit("reportMessage", JSONObject().put("circleId", circleId).put("messageId", messageId).put("reason", reason))

    override suspend fun createPoll(circleId: String, question: String, options: List<String>, multi: Boolean, closesAt: Long?, correctOptionIndex: Int?, explanation: String?) =
        unit("createPoll", JSONObject().put("circleId", circleId).put("question", question).put("options", JSONArray(options)).put("multi", multi).apply {
            if (closesAt != null) put("closesAt", closesAt)
            if (correctOptionIndex != null) put("correctIndex", correctOptionIndex)
            if (!explanation.isNullOrBlank()) put("explanation", explanation)
        })
    override suspend fun closePoll(circleId: String, pollId: String) = unit("closePoll", JSONObject().put("circleId", circleId).put("pollId", pollId))
    override suspend fun startChain(circleId: String, title: String, postId: String?) =
        unit("startChain", JSONObject().put("circleId", circleId).put("title", title).apply { if (postId != null) put("postId", postId) })
    override suspend fun celebrate(circleId: String, kind: CelebrationKind, text: String, companion: String?, postId: String?) =
        unit("celebrate", JSONObject().put("circleId", circleId).put("kind", kind.wire).put("text", text)
            .apply { if (companion != null) put("companion", companion); if (postId != null) put("postId", postId) })
    override suspend fun commentAsAuthor(circleId: String, postId: String, body: String, parentId: String?) =
        unit("commentAsAuthor", CirclesJson.commentAsAuthor(circleId, postId, body, parentId))
    override suspend fun pinMessage(circleId: String, messageId: String?) =
        unit("pinMessage", JSONObject().put("circleId", circleId).put("messageId", messageId ?: JSONObject.NULL))

    override suspend fun createUploadTicket(circleId: String, kind: MediaKind, mime: String, bytes: Long, durationMs: Long?, name: String?): CirclesResult<UploadTicket> =
        call("createUploadTicket", JSONObject().put("circleId", circleId).put("kind", kind.wire).put("mime", mime).put("bytes", bytes)
            .apply { durationMs?.let { put("durationMs", it) }; name?.let { put("name", it.take(120)) } })
            .flatMap { o -> str(o, "ticketId").flatMap { id -> str(o, "path").map { UploadTicket(id, it) } } }

    override suspend fun uploadMedia(ticketId: String, mime: String, bytes: ByteArray): CirclesResult<String> {
        if (!isConfigured) return CirclesFailure.notConnected.asResult()
        val token = when (val t = tokenProvider()) {
            is CirclesResult.Ok -> t.value
            is CirclesResult.Err -> return t
        }
        return withContext(Dispatchers.IO) {
            val request = try {
                Request.Builder().url("$root/v1/media/upload/$ticketId").header("Authorization", "Bearer $token")
                    .put(bytes.toRequestBody(mime.toMediaType())).build()
            } catch (e: IllegalArgumentException) {
                return@withContext CirclesFailure.notConnected.asResult()
            }
            runRequest(request).flatMap { o -> str(o, "path") }
        }
    }

    override suspend fun downloadMedia(circleId: String, path: String): CirclesResult<ByteArray> {
        if (!isConfigured) return CirclesFailure.notConnected.asResult()
        val uuid = path.substringAfterLast('/')
        if (uuid.isBlank() || path != "circles/$circleId/media/$uuid") return CirclesFailure(FailureKind.NotFound, "That file isn't in this circle.").asResult()
        val token = when (val t = tokenProvider()) {
            is CirclesResult.Ok -> t.value
            is CirclesResult.Err -> return t
        }
        return withContext(Dispatchers.IO) {
            val request = try {
                Request.Builder().url("$root/v1/media/$circleId/$uuid").header("Authorization", "Bearer $token").get().build()
            } catch (e: IllegalArgumentException) {
                return@withContext CirclesFailure.notConnected.asResult()
            }
            try {
                client.newCall(request).execute().use { res ->
                    if (res.isSuccessful) CirclesResult.Ok(res.body?.bytes() ?: ByteArray(0))
                    else CirclesResult.Err(failureFrom(res.code, null, res.header("X-Request-Id")))
                }
            } catch (e: IOException) {
                CirclesFailure.offline.asResult()
            } catch (e: RuntimeException) {
                CirclesFailure.server().asResult()
            }
        }
    }

    override suspend fun deleteMedia(circleId: String, path: String): CirclesResult<Unit> =
        unit("deleteMedia", JSONObject().put("circleId", circleId).put("path", path))

    override suspend fun sendMessage(circleId: String, kind: MediaKind, uploadPath: String, text: String, replyTo: String?, durationMs: Long?, name: String?, requestId: String?): CirclesResult<Unit> =
        unit("sendMessage", JSONObject().put("circleId", circleId).put("kind", kind.wire).put("uploadPath", uploadPath).put("text", text.take(2000))
            .apply { replyTo?.let { put("replyTo", it) }; durationMs?.let { put("durationMs", it) }; name?.let { put("name", it.take(120)) }; requestId?.let { put("requestId", it) } })

    override suspend fun registerToken(token: String) = unit("registerToken", JSONObject().put("token", token))
    override suspend fun unregisterToken(token: String) = unit("unregisterToken", JSONObject().put("token", token))
    override suspend fun notifyChat(circleId: String, hasMentions: Boolean, messageId: String?) =
        unit("notifyChat", JSONObject().put("circleId", circleId).put("hasMentions", hasMentions).apply { if (messageId != null) put("messageId", messageId) })
    override suspend fun getNotifyPrefs(): CirclesResult<NotifyPrefs> =
        call("getNotifyPrefs").map { NotifyPrefs.fromJson(it.optJSONObject("prefs")) }
    override suspend fun setNotifyPrefs(prefs: NotifyPrefs): CirclesResult<NotifyPrefs> =
        call("setNotifyPrefs", JSONObject().put("prefs", prefs.globalPatch())).map { NotifyPrefs.fromJson(it.optJSONObject("prefs")) }
    override suspend fun setCircleNotify(circleId: String, mode: CircleNotifyMode, cats: Map<NotifyCat, Boolean>?): CirclesResult<NotifyPrefs> =
        call("setCircleNotify", JSONObject().put("circleId", circleId).put("mode", mode.wire).apply {
            if (cats != null) put("cats", JSONObject().apply { cats.forEach { (k, v) -> put(k.wire, v) } })
        }).map { NotifyPrefs.fromJson(it.optJSONObject("prefs")) }

    override suspend fun setExternal(circleId: String, uid: String, external: Boolean): CirclesResult<Unit> =
        unit("setExternal", JSONObject().put("circleId", circleId).put("uid", uid).put("external", external))

    override suspend fun setDecisionStatus(circleId: String, postId: String, status: DecisionStatus): CirclesResult<Unit> =
        unit("setDecisionStatus", post(circleId, postId).put("status", status.wire))

    override suspend fun previewInvite(code: String): CirclesResult<InvitePreview> =
        call("previewInvite", JSONObject().put("code", code.take(2000))).flatMap { o ->
            val name = nullableText(o, "name")
            if (name == null) CirclesFailure.server().asResult<InvitePreview>()
            else CirclesResult.Ok(
                InvitePreview(
                    circleId = nullableText(o, "circleId"),
                    name = name,
                    space = nullableText(o, "space") ?: "faith",
                    template = nullableText(o, "template"),
                    memberCount = if (o.has("memberCount")) o.optInt("memberCount") else 0,
                    coverPath = nullableText(o, "coverPath"),
                    inviterName = nullableText(o, "inviterName")
                )
            )
        }

    override suspend fun claimBringItem(circleId: String, eventId: String, itemId: String, claim: Boolean): CirclesResult<Unit> =
        unit("claimBringItem", JSONObject().put("circleId", circleId).put("eventId", eventId).put("itemId", itemId).put("claim", claim))

    override suspend fun uploadAvatar(bytes: ByteArray, mime: String): CirclesResult<Long> {
        if (!isConfigured) return CirclesFailure.notConnected.asResult()
        val token = when (val t = tokenProvider()) {
            is CirclesResult.Ok -> t.value
            is CirclesResult.Err -> return t
        }
        return withContext(Dispatchers.IO) {
            val request = try {
                Request.Builder().url("$root/v1/avatar").header("Authorization", "Bearer $token")
                    .put(bytes.toRequestBody(mime.toMediaType())).build()
            } catch (e: IllegalArgumentException) {
                return@withContext CirclesFailure.notConnected.asResult()
            }
            runRequest(request).flatMap { o ->
                val version = o.optLong("avatarVersion", 0L)
                if (version > 0L) CirclesResult.Ok(version) else CirclesFailure.server().asResult()
            }
        }
    }

    override suspend fun removeAvatar(): CirclesResult<Unit> = unit("removeAvatar", JSONObject())

    override suspend fun downloadAvatar(circleId: String, uid: String): CirclesResult<ByteArray> {
        if (!isConfigured) return CirclesFailure.notConnected.asResult()
        val token = when (val t = tokenProvider()) {
            is CirclesResult.Ok -> t.value
            is CirclesResult.Err -> return t
        }
        return withContext(Dispatchers.IO) {
            val request = try {
                Request.Builder().url("$root/v1/avatar/$circleId/$uid").header("Authorization", "Bearer $token").get().build()
            } catch (e: IllegalArgumentException) {
                return@withContext CirclesFailure.notConnected.asResult()
            }
            try {
                client.newCall(request).execute().use { res ->
                    if (res.isSuccessful) CirclesResult.Ok(res.body?.bytes() ?: ByteArray(0))
                    else CirclesResult.Err(failureFrom(res.code, null, res.header("X-Request-Id")))
                }
            } catch (e: IOException) {
                CirclesFailure.offline.asResult()
            } catch (e: RuntimeException) {
                CirclesFailure.server().asResult()
            }
        }
    }

    private fun post(circleId: String, postId: String) = JSONObject().put("circleId", circleId).put("postId", postId)
    /** A text field, or null when it is missing, JSON null or blank. (optString would turn JSON null into "null".) */
    private fun nullableText(o: JSONObject, key: String): String? = if (o.isNull(key)) null else o.optString(key).takeIf { it.isNotBlank() }
    private fun str(o: JSONObject, key: String): CirclesResult<String> =
        o.optString(key).takeIf { it.isNotBlank() }?.let { CirclesResult.Ok(it) } ?: CirclesFailure.server().asResult()
}
