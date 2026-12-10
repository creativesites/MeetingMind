package com.craftflowtechnologies.meetingmind.core.circles2

import androidx.compose.runtime.Immutable
import org.json.JSONObject

/**
 * Circles notification settings, as stored on `users/{uid}.notify` (written only by the Worker, readable by the owner).
 * The Worker checks these before every push (server/circles-api/src/notify.js). This class mirrors that model so the
 * app can show it and explain it; it never decides delivery itself.
 *
 * Four separate things, never mixed up:
 * 1. Android permission and channels (the phone's switches; nothing here can override them),
 * 2. [enabled] and [cats]: all Circles pushes and each category,
 * 3. [circles]: one circle's own setting (all, custom, muted),
 * 4. in-app unread counts: always shown, whatever the push settings (see [CircleUnread]).
 */
enum class NotifyCat(val wire: String, val label: String, val detail: String, val canBreakThrough: Boolean) {
    Messages("messages", "Chat messages", "New messages in a circle's chat", false),
    Mentions("mentions", "Mentions", "When someone @mentions you", true),
    Replies("replies", "Replies to you", "Replies to your messages, and comments on your posts", true),
    Posts("posts", "New posts", "Posts, testimonies, requests and shares in Updates", false),
    Comments("comments", "Other comments", "Comments on posts you haven't joined in on", false),
    Prayer("prayer", "Prayer updates", "Answered prayers and the daily prayer summary", false),
    Important("important", "Announcements", "Announcements, and anything waiting for your approval", true);

    companion object {
        fun from(wire: String?): NotifyCat? = entries.firstOrNull { it.wire == wire }
    }
}

enum class CircleNotifyMode(val wire: String, val label: String) {
    All("all", "Everything"), Custom("custom", "Custom"), Muted("muted", "Muted");

    companion object {
        fun from(wire: String?): CircleNotifyMode = entries.firstOrNull { it.wire == wire } ?: All
    }
}

@Immutable
data class CircleNotify(val mode: CircleNotifyMode, val cats: Map<NotifyCat, Boolean>)

/** Times are minutes since midnight in [tz]. start == end means no window. */
@Immutable
data class QuietHours(val on: Boolean = false, val start: Int = 22 * 60, val end: Int = 7 * 60, val tz: String = "UTC") {
    fun contains(minutesOfDay: Int): Boolean {
        if (!on || start == end) return false
        return if (start < end) minutesOfDay in start until end else minutesOfDay >= start || minutesOfDay < end
    }

    companion object {
        fun hhmm(min: Int): String = "%02d:%02d".format((min / 60) % 24, min % 60)
        fun parse(v: Any?): Int? {
            val s = v as? String ?: return null
            val m = Regex("^([01][0-9]|2[0-3]):([0-5][0-9])$").matchEntire(s) ?: return null
            return m.groupValues[1].toInt() * 60 + m.groupValues[2].toInt()
        }
    }
}

@Immutable
data class NotifyPrefs(
    val enabled: Boolean = true,
    val cats: Map<NotifyCat, Boolean> = DEFAULT_CATS,
    val breakThrough: Boolean = true,
    val quiet: QuietHours = QuietHours(),
    val previewHidden: Boolean = false,
    val circles: Map<String, CircleNotify> = emptyMap()
) {
    fun isOn(cat: NotifyCat): Boolean = cats[cat] ?: DEFAULT_CATS.getValue(cat)

    /** This circle's setting. [legacyMuted] is the old per-member mute, used until the person picks a setting here. */
    fun forCircle(circleId: String, legacyMuted: Boolean = false): CircleNotify =
        circles[circleId] ?: CircleNotify(if (legacyMuted) CircleNotifyMode.Muted else CircleNotifyMode.All, cats)

    /**
     * Whether a push of [cat] about [circleId] would be sent, quiet hours aside. Mirrors the Worker's pushDecision so
     * the settings screens can say plainly what will reach you.
     */
    fun wouldPush(circleId: String?, cat: NotifyCat, legacyMuted: Boolean = false): Boolean {
        if (!enabled) return false
        val c = circleId?.let { forCircle(it, legacyMuted) }
        return when (c?.mode) {
            CircleNotifyMode.Muted -> breakThrough && cat.canBreakThrough && isOn(cat)
            CircleNotifyMode.Custom -> c.cats[cat] == true
            else -> isOn(cat)
        }
    }

    /** One line for a circle's row in settings, and for the circle's own menu. */
    fun circleSummary(circleId: String, legacyMuted: Boolean = false): String {
        if (!enabled) return "Off for all circles"
        val c = forCircle(circleId, legacyMuted)
        return when (c.mode) {
            CircleNotifyMode.All -> "Everything you get from Circles"
            CircleNotifyMode.Muted ->
                if (breakThrough && NotifyCat.entries.any { it.canBreakThrough && isOn(it) }) "Muted, except mentions and replies to you" else "Muted"
            CircleNotifyMode.Custom -> {
                val on = NotifyCat.entries.filter { c.cats[it] == true }
                when {
                    on.isEmpty() -> "Nothing (custom)"
                    on.size <= 2 -> on.joinToString(" and ") { it.label.lowercase() }.replaceFirstChar { it.uppercase() } + " only"
                    else -> "${on.size} kinds of updates"
                }
            }
        }
    }

    /** The patch the Worker's setNotifyPrefs takes, for the global part only. */
    fun globalPatch(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("breakThrough", breakThrough)
        .put("preview", if (previewHidden) "hidden" else "names")
        .put("cats", JSONObject().apply { NotifyCat.entries.forEach { put(it.wire, isOn(it)) } })
        .put("quiet", JSONObject().put("on", quiet.on).put("start", QuietHours.hhmm(quiet.start)).put("end", QuietHours.hhmm(quiet.end)).put("tz", quiet.tz))

    companion object {
        val DEFAULT_CATS: Map<NotifyCat, Boolean> = mapOf(
            NotifyCat.Messages to true, NotifyCat.Mentions to true, NotifyCat.Replies to true, NotifyCat.Posts to true,
            NotifyCat.Comments to false, NotifyCat.Prayer to true, NotifyCat.Important to true
        )
        val DEFAULT = NotifyPrefs()

        private fun cats(raw: Any?, base: Map<NotifyCat, Boolean>): Map<NotifyCat, Boolean> {
            val m = raw as? Map<*, *>
            return NotifyCat.entries.associateWith { (m?.get(it.wire) as? Boolean) ?: base.getValue(it) }
        }

        /** From the Firestore map (or a JSON response turned into one). Anything missing or odd falls back to defaults. */
        fun fromMap(raw: Map<*, *>?): NotifyPrefs {
            if (raw == null) return DEFAULT
            val q = raw["quiet"] as? Map<*, *>
            val circles = (raw["circles"] as? Map<*, *>).orEmpty().mapNotNull { (k, v) ->
                val id = k as? String ?: return@mapNotNull null
                val c = v as? Map<*, *> ?: return@mapNotNull null
                id to CircleNotify(CircleNotifyMode.from(c["mode"] as? String), cats(c["cats"], DEFAULT_CATS))
            }.toMap()
            return NotifyPrefs(
                enabled = raw["enabled"] as? Boolean ?: true,
                cats = cats(raw["cats"], DEFAULT_CATS),
                breakThrough = raw["breakThrough"] as? Boolean ?: true,
                quiet = QuietHours(
                    on = q?.get("on") as? Boolean ?: false,
                    start = QuietHours.parse(q?.get("start")) ?: 22 * 60,
                    end = QuietHours.parse(q?.get("end")) ?: 7 * 60,
                    tz = (q?.get("tz") as? String)?.takeIf { it.isNotBlank() } ?: "UTC"
                ),
                previewHidden = raw["preview"] == "hidden",
                circles = circles
            )
        }

        fun fromJson(o: JSONObject?): NotifyPrefs = fromMap(o?.let { jsonToMap(it) })

        private fun jsonToMap(o: JSONObject): Map<String, Any?> = o.keys().asSequence().associateWith { k ->
            when (val v = o.opt(k)) { is JSONObject -> jsonToMap(v); JSONObject.NULL -> null; else -> v }
        }
    }
}
