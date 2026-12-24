package com.craftflowtechnologies.meetingmind.core.circles2

import java.util.UUID

/** A devotional's own recording, sent with it when the person turns "My recording" on. */
class SharedRecording(val bytes: ByteArray, val mime: String, val durationMs: Long?)

/** How one circle's share went. */
data class ShareOutcome(val circleId: String, val result: CirclesResult<Unit>)

/** Where a share lands: the circle's Updates (a post others can keep) or its Chat (a card in the conversation). */
enum class ShareTarget { Updates, Chat }

/**
 * Shares [thing] with each of [circleIds], one after another: the words go up as one JSON file (SharePayload), then
 * a "shared" post (or chat card) points at it. A circle that doesn't take this kind is skipped with a plain line,
 * not sent: the Worker would refuse it anyway. Each circle's outcome is reported, so one failure doesn't hide the
 * others. [note] is what the person wrote with it (may be empty).
 */
suspend fun CirclesRepository.share(
    circles: List<Circle>,
    thing: SharedThing,
    note: String,
    recording: SharedRecording? = null,
    target: ShareTarget = ShareTarget.Updates
): List<ShareOutcome> {
    if (!isConfigured) return circles.map { ShareOutcome(it.id, CirclesFailure.notConnected.asResult()) }
    val bytes = SharePayload.encode(thing)
    if (bytes.size > SharePayload.MAX_BYTES) {
        val tooBig = CirclesFailure(FailureKind.Rejected, "That's too long to share in one go. Try leaving the transcript out.", "too_large").asResult<Unit>()
        return circles.map { ShareOutcome(it.id, tooBig) }
    }
    val withVoice = recording != null && target == ShareTarget.Updates && thing is SharedThing.Devotional
    val info = SharePayload.infoFor(thing, withRecording = withVoice)
    val text = note.trim().take(2000)
    return circles.map { circle ->
        if (!ShareKind.allowedIn(thing.kind, circle.shareSpace)) {
            return@map ShareOutcome(circle.id, CirclesFailure(FailureKind.Rejected, "${circle.name} doesn't take ${thing.kind.label.lowercase()}s.", "type_not_allowed").asResult())
        }
        val file = when (val up = uploadAttachment(circle.id, MediaKind.Share, bytes, SharePayload.MIME, info.title, null)) {
            is CirclesResult.Ok -> up.value
            is CirclesResult.Err -> return@map ShareOutcome(circle.id, CirclesResult.Err(comingSoonOr(up.failure)))
        }
        val requestId = UUID.randomUUID().toString()
        val result: CirclesResult<Unit> = if (target == ShareTarget.Chat) {
            when (val sent = api.sendMessage(circle.id, MediaKind.Share, file.path, text, null, null, info.title, requestId)) {
                is CirclesResult.Ok -> CirclesResult.Ok(Unit)
                is CirclesResult.Err -> sent
            }
        } else {
            val voice = if (withVoice) {
                when (val v = uploadAttachment(circle.id, MediaKind.Voice, recording!!.bytes, recording.mime, "Recording: ${info.title}".take(120), recording.durationMs)) {
                    is CirclesResult.Ok -> v.value
                    is CirclesResult.Err -> return@map ShareOutcome(circle.id, CirclesResult.Err(v.failure))
                }
            } else null
            val req = CreatePostRequest(
                circleId = circle.id, type = PostType.Shared, body = text,
                verseRef = when (thing) {
                    is SharedThing.Devotional -> thing.scripture.firstOrNull()
                    is SharedThing.Sermon -> thing.scripture.firstOrNull()
                    is SharedThing.Written -> thing.verseRef
                    is SharedThing.Meeting -> null
                },
                attachments = listOfNotNull(file, voice), requestId = requestId,
                meta = PostMeta(share = info)
            )
            when (val r = createPost(req)) {
                is CirclesResult.Ok -> CirclesResult.Ok(Unit)
                is CirclesResult.Err -> CirclesResult.Err(comingSoonOr(r.failure))
            }
        }
        ShareOutcome(circle.id, result)
    }
}

/** The shared file on a post, and its recording if it has one. */
val Post.shareFile: MediaAttachment? get() = attachments.firstOrNull { it.mime == SharePayload.MIME }
val Post.shareRecording: MediaAttachment? get() = attachments.firstOrNull { MediaKind.Voice.accepts(it.mime) }

/** Opens a shared file: downloads it (members only) and reads it. A failure is a plain line, never a crash. */
suspend fun CirclesRepository.openShared(circleId: String, file: MediaAttachment, fetch: (suspend (String, String) -> ByteArray?)? = null): CirclesResult<SharedThing> {
    val bytes = if (fetch != null) fetch(circleId, file.path) ?: return CirclesFailure(FailureKind.Offline, "Couldn't download it. Check your connection and try again.").asResult()
    else when (val d = api.downloadMedia(circleId, file.path)) {
        is CirclesResult.Ok -> d.value
        is CirclesResult.Err -> return d
    }
    return try {
        CirclesResult.Ok(SharePayload.decode(bytes))
    } catch (e: SharePayload.TooNew) {
        CirclesFailure(FailureKind.Rejected, e.message ?: "Update the app to open this.", "too_new").asResult()
    } catch (e: SharePayload.Unreadable) {
        CirclesFailure(FailureKind.Rejected, e.message ?: "This shared item couldn't be opened.", "unreadable").asResult()
    }
}

/**
 * A Worker from before sharing refuses the share file ("kind must be image, video, voice or file") or the post type
 * ("Unknown post type"). Until the new Worker is deployed that reads as "coming soon", not as an error.
 */
internal fun comingSoonOr(f: CirclesFailure): CirclesFailure {
    val m = f.message.lowercase()
    val old = f.kind == FailureKind.Rejected && (("kind must be" in m && "share" !in m) || "unknown post type" in m || "unknown share kind" in m)
    return if (old) CirclesFailure(FailureKind.Rejected, "Sharing to circles is coming soon. It turns on when Circles is updated.", "coming_soon") else f
}
