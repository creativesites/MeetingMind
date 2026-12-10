package com.craftflowtechnologies.meetingmind.core.circles2

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.craftflowtechnologies.meetingmind.MainActivity
import com.craftflowtechnologies.meetingmind.R

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow

/** In-app alert emitted when a foreground push arrives for a Circle tab other than the active tab. */
data class ForegroundCircleAlert(
    val circleId: String,
    val destination: CircleDestination,
    val title: String,
    val body: String,
    val postId: String? = null
)

/**
 * Shows the Worker's pushes on the Circles channels. Text comes from the push itself (the Worker never puts a post's
 * words or an anonymous author in it); tapping opens the right circle or post through `meetingmind://c/open?...`.
 */
object CirclesNotifier {
    const val CHANNEL_ID = "circles"
    const val CHANNEL_HIGH_ID = "circles_posts"

    /** Set while the user is actively viewing a circle screen + tab so redundant foreground banners don't interrupt. */
    @Volatile var activeCircleId: String? = null
    @Volatile var activeDestination: CircleDestination? = null

    private val _foregroundAlerts = MutableSharedFlow<ForegroundCircleAlert>(extraBufferCapacity = 16)
    val foregroundAlerts: SharedFlow<ForegroundCircleAlert> = _foregroundAlerts

    /** True when the user is already looking at the exact Circle & tab this push targets. */
    internal fun shouldSuppressForeground(
        data: Map<String, String?>,
        currentCircleId: String? = activeCircleId,
        currentDestination: CircleDestination? = activeDestination
    ): Boolean {
        val circleId = data["circleId"] ?: return false
        if (circleId != currentCircleId) return false
        val target = PushRouting.fromData(data) ?: return true
        return currentDestination == null || currentDestination == target.destination
    }

    internal fun onForegroundMessage(context: Context, data: Map<String, String?>, title: String?, body: String?) {
        val target = PushRouting.fromData(data) ?: return
        val circleId = data["circleId"]
        if (!circleId.isNullOrBlank() && circleId == activeCircleId) {
            if (shouldSuppressForeground(data)) return
            // Different tab inside the same open Circle: surface a subtle in-app notice rather than interrupting.
            val kind = PushKind.from(data["kind"])
            val (fallbackTitle, fallbackBody) = PushRouting.fallbackText(kind)
            _foregroundAlerts.tryEmit(
                ForegroundCircleAlert(
                    circleId = circleId,
                    destination = target.destination,
                    title = title?.takeIf { it.isNotBlank() } ?: fallbackTitle,
                    body = body?.takeIf { it.isNotBlank() } ?: fallbackBody,
                    postId = target.postId
                )
            )
            return
        }
        show(context, data, title, body)
    }

    /** Circles' Android channels, one per kind of update, so people can tune them in the phone's settings too. */
    const val CHANNEL_CHAT_ID = "circles_chat"
    const val CHANNEL_MENTIONS_ID = "circles_mentions"
    const val CHANNEL_IMPORTANT_ID = "circles_important"
    private const val GROUP_ID = "circles_group"

    /** One channel as the phone sees it. [blocked] means the person turned it off in Android settings. */
    data class ChannelInfo(val id: String, val name: String, val blocked: Boolean)

    /** Which channel a push uses: the Worker's category when it sent one, else by kind (older Workers). */
    fun channelFor(data: Map<String, String?>): String = when (data["cat"]) {
        "messages" -> CHANNEL_CHAT_ID
        "mentions", "replies" -> CHANNEL_MENTIONS_ID
        "posts", "comments" -> CHANNEL_HIGH_ID
        "prayer" -> CHANNEL_ID
        "important" -> CHANNEL_IMPORTANT_ID
        else -> when (PushKind.from(data["kind"])) {
            PushKind.Digest, PushKind.Answered -> CHANNEL_ID
            PushKind.Chat, PushKind.Poll, PushKind.Celebration, PushKind.Chain -> CHANNEL_CHAT_ID
            PushKind.Pending, PushKind.Approved, PushKind.Rejected -> CHANNEL_IMPORTANT_ID
            else -> CHANNEL_HIGH_ID
        }
    }

    /**
     * The tag a notification is shown under. The Worker sends the same tag to Android (`android.notification.tag`),
     * so a push the system showed and one the app showed replace each other, and reading clears them.
     */
    fun tagFor(data: Map<String, String?>): String {
        data["tag"]?.takeIf { TAG.matches(it) }?.let { return it }
        val circle = data["circleId"] ?: "all"
        return when (PushKind.from(data["kind"])) {
            PushKind.Chat, PushKind.Poll, PushKind.Celebration -> "chat_$circle"
            PushKind.Post, PushKind.Comment -> data["postId"]?.let { "post_$it" } ?: "circle_$circle"
            else -> "${data["kind"] ?: "circles"}_$circle"
        }
    }
    private val TAG = Regex("^[A-Za-z0-9_-]{1,64}$")

    private val CHANNELS = listOf(
        Triple(CHANNEL_CHAT_ID, "Circle chat", "New messages in your circles' chats. Bursts are grouped into one."),
        Triple(CHANNEL_MENTIONS_ID, "Mentions and replies", "When someone mentions you, replies to you, or comments on your post."),
        Triple(CHANNEL_HIGH_ID, "Circle posts", "New posts, testimonies, prayer requests and comments in your circles."),
        Triple(CHANNEL_ID, "Prayer updates", "Answered prayers and the daily prayer summary."),
        Triple(CHANNEL_IMPORTANT_ID, "Circle announcements", "Announcements, and anything waiting for your approval.")
    )

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching { manager.createNotificationChannelGroup(android.app.NotificationChannelGroup(GROUP_ID, "Circles")) }
        // Creating a channel that exists only updates its name and description: the person's own choices (sound,
        // importance, off) always stay. Ids never change, so no duplicate channels appear.
        for ((id, name, about) in CHANNELS) {
            val importance = when (id) {
                CHANNEL_ID, CHANNEL_CHAT_ID -> NotificationManager.IMPORTANCE_DEFAULT
                else -> NotificationManager.IMPORTANCE_HIGH
            }
            val existing = manager.getNotificationChannel(id)
            val ch = NotificationChannel(id, name, existing?.importance?.takeIf { it != NotificationManager.IMPORTANCE_UNSPECIFIED } ?: importance).apply {
                description = about
                if (existing?.group == null) group = GROUP_ID
            }
            runCatching { manager.createNotificationChannel(ch) }
        }
    }

    /** Circles' channels and whether each is turned off in Android settings. Empty before Android 8. */
    fun channels(context: Context): List<ChannelInfo> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return emptyList()
        val groupBlocked = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            runCatching { manager.getNotificationChannelGroup(GROUP_ID)?.isBlocked == true }.getOrDefault(false)
        return CHANNELS.map { (id, name, _) ->
            val ch = manager.getNotificationChannel(id)
            ChannelInfo(id, name, groupBlocked || ch?.importance == NotificationManager.IMPORTANCE_NONE)
        }
    }

    /** The channel a category's pushes arrive on. */
    fun channelForCat(cat: NotifyCat): String = channelFor(mapOf("cat" to cat.wire))

    /** True when the app may post at all: the permission (Android 13+) and the app-wide switch. */
    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Shows one push. [title] and [body] are the push's own text when it had any. */
    fun show(context: Context, data: Map<String, String?>, title: String?, body: String?) {
        if (!canPost(context)) return
        val target = PushRouting.fromData(data) ?: return
        ensureChannel(context)
        val kind = PushKind.from(data["kind"])
        val channelId = channelFor(data)
        val (fallbackTitle, fallbackBody) = PushRouting.fallbackText(kind)
        // Explicit intent to our own activity, immutable: nothing else can redirect or change where a tap goes.
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(PushRouting.uri(target)), context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val tag = tagFor(data)
        val pending = PendingIntent.getActivity(context, tag.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val resolvedTitle = title?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val resolvedBody = body?.takeIf { it.isNotBlank() } ?: fallbackBody
        val groupKey = "circles_" + (data["circleId"] ?: "all")
        val high = channelId != CHANNEL_ID && channelId != CHANNEL_CHAT_ID
        val n = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_zuri_glyph)
            .setContentTitle(resolvedTitle)
            .setContentText(resolvedBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(resolvedBody))
            .setPriority(if (high) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(if (channelId == CHANNEL_CHAT_ID || channelId == CHANNEL_MENTIONS_ID) NotificationCompat.CATEGORY_MESSAGE else NotificationCompat.CATEGORY_SOCIAL)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setGroup(groupKey)
            .build()
        runCatching {
            val nm = NotificationManagerCompat.from(context)
            // Id 0 with the tag: the same key Firebase uses when the system shows a tagged push.
            nm.notify(tag, 0, n)
            // A summary only once this circle has more than one notification, so a single one stays a single one.
            val others = activeTags(context).count { it.second == groupKey && it.first != tag }
            if (others >= 1) {
                val summary = NotificationCompat.Builder(context, channelId)
                    .setSmallIcon(R.drawable.ic_zuri_glyph)
                    .setContentTitle(resolvedTitle)
                    .setContentText("New activity")
                    .setStyle(NotificationCompat.InboxStyle().setSummaryText(resolvedTitle))
                    .setGroup(groupKey)
                    .setGroupSummary(true)
                    .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_CHILDREN)
                    .setAutoCancel(true)
                    .build()
                nm.notify(groupKey, SUMMARY_ID, summary)
            }
        }
    }
    private const val SUMMARY_ID = 1

    /** (tag, group) of our notifications on screen now. */
    private fun activeTags(context: Context): List<Pair<String?, String?>> {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return emptyList()
        return runCatching { nm.activeNotifications.map { it.tag to it.notification.group } }.getOrDefault(emptyList())
    }

    /** Clears notifications whose tag passes [match], and the circle's summary when nothing else of it is left. */
    private fun cancelWhere(context: Context, circleId: String, match: (String) -> Boolean) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            val active = nm.activeNotifications
            active.filter { it.tag != null && match(it.tag) }.forEach { nm.cancel(it.tag, it.id) }
            val groupKey = "circles_$circleId"
            val left = nm.activeNotifications.count { it.notification.group == groupKey && it.id != SUMMARY_ID }
            if (left == 0) nm.cancel(groupKey, SUMMARY_ID)
        }
    }

    /** The chat has been read: its message notification and any mention or reply notifications go. */
    fun cancelChat(context: Context, circleId: String) =
        cancelWhere(context, circleId) { it == "chat_$circleId" || it.startsWith("mention_${circleId}_") }

    /** These posts have been seen: their notifications (new post, comments) go. */
    fun cancelPosts(context: Context, circleId: String, postIds: Collection<String>) {
        if (postIds.isEmpty()) return
        val tags = postIds.map { "post_$it" }.toSet()
        cancelWhere(context, circleId) { it in tags }
    }

    /** I left or was removed: nothing about this circle should stay on screen. */
    fun cancelCircle(context: Context, circleId: String) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        runCatching {
            nm.activeNotifications.filter {
                it.notification.group == "circles_$circleId" || it.tag == "chat_$circleId" || it.tag?.startsWith("mention_${circleId}_") == true ||
                    it.notification.extras?.getString("circleId") == circleId
            }.forEach { nm.cancel(it.tag, it.id) }
        }
    }

    /** Everything from Circles, for sign-out. */
    fun cancelAll(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val ours = CHANNELS.map { it.first }.toSet()
        runCatching {
            nm.activeNotifications.filter { Build.VERSION.SDK_INT < Build.VERSION_CODES.O || it.notification.channelId in ours }
                .forEach { nm.cancel(it.tag, it.id) }
        }
    }
}
