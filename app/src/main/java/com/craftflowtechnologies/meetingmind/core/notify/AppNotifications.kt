package com.craftflowtechnologies.meetingmind.core.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.craftflowtechnologies.meetingmind.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Where a notification tap should land. */
sealed interface DeepLink {
    data class Processing(val meetingId: String) : DeepLink
    data class Recording(val meetingId: String) : DeepLink
    /** The recorder, for the recording in progress (its ongoing notification). */
    data object LiveRecording : DeepLink
    data object Models : DeepLink
    data object Bible : DeepLink
    data object Devotional : DeepLink
    data object PrayerList : DeepLink
    data object ReadingPlans : DeepLink
    data object Home : DeepLink
    data object Tasks : DeepLink
    /** The Work Inbox (a share landed, or the morning Pulse mentions it). */
    data object Inbox : DeepLink
    /** Adding to Work from the home screen: "write", "voice", "record" or "file". */
    data class Capture(val how: String) : DeepLink
    /** The Work space. */
    data object WorkSpace : DeepLink
    /** Prepare for a calendar event. */
    data class Prepare(val eventKey: String, val title: String, val begin: Long, val end: Long, val people: String, val emails: String) : DeepLink
    /** "Starting now — record?": the recorder with the workflow and title filled in. */
    data class RecordEvent(val eventKey: String, val title: String, val workflow: String) : DeepLink
    /** The weekly review. */
    data object WeeklyReview : DeepLink
    /** The Friday wrap (Insights): the week's numbers, and the Friday sweep's review. */
    data object FridayWrap : DeepLink
    /** The Friday sweep's prepared updates for one project, shown in the review sheet. */
    data class Sweep(val projectId: String) : DeepLink
    /** The Learning vertical. */
    data object Learn : DeepLink
    /** The Personal vertical (Sanctuary Home & Routines). */
    data object PersonalSpace : DeepLink
    /** The journal's home (a sealed page is ready, or a memory came back). */
    data object Journal : DeepLink
    /** The seed jar (a seed is due a check). */
    data object Seeds : DeepLink
    /** The paywall's plans, opened from Settings (the trial reminder's tap target). */
    data object Paywall : DeepLink
}

/**
 * Hands deep links from notification taps to the Compose navigation. The activity puts them in;
 * the app's navigation takes each one out exactly once.
 */
object DeepLinks {
    private const val EXTRA_TARGET = "meetmind.deeplink.target"
    private const val EXTRA_MEETING = "meetmind.deeplink.meeting"

    private val _pending = MutableStateFlow<DeepLink?>(null)
    val pending: StateFlow<DeepLink?> = _pending.asStateFlow()

    fun consume(): DeepLink? = _pending.value.also { _pending.value = null }

    /** Opens a link from inside the app (a share landing), the same way a notification tap does. */
    fun open(link: DeepLink) { _pending.value = link }

    fun handle(intent: Intent?) {
        val target = intent?.getStringExtra(EXTRA_TARGET) ?: return
        val meeting = intent.getStringExtra(EXTRA_MEETING)
        _pending.value = when (target) {
            "processing" -> meeting?.let { DeepLink.Processing(it) }
            "recording" -> meeting?.let { DeepLink.Recording(it) }
            "live_recording" -> DeepLink.LiveRecording
            "models" -> DeepLink.Models
            "bible" -> DeepLink.Bible
            "devotional" -> DeepLink.Devotional
            "prayerlist" -> DeepLink.PrayerList
            "plans" -> DeepLink.ReadingPlans
            "home" -> DeepLink.Home
            "tasks" -> DeepLink.Tasks
            "inbox" -> DeepLink.Inbox
            "work" -> DeepLink.WorkSpace
            "capture" -> meeting?.let { DeepLink.Capture(it) }
            "learn" -> DeepLink.Learn
            "personal" -> DeepLink.PersonalSpace
            "journal" -> DeepLink.Journal
            "seeds" -> DeepLink.Seeds
            "paywall" -> DeepLink.Paywall
            "review" -> DeepLink.WeeklyReview
            "friday" -> DeepLink.FridayWrap
            "sweep" -> meeting?.let { DeepLink.Sweep(it) }
            "prepare" -> DeepLink.Prepare(intent.getStringExtra("k").orEmpty(), intent.getStringExtra("t").orEmpty(), intent.getLongExtra("b", 0), intent.getLongExtra("e", 0), intent.getStringExtra("p").orEmpty(), intent.getStringExtra("m").orEmpty())
            "record_event" -> DeepLink.RecordEvent(intent.getStringExtra("k").orEmpty(), intent.getStringExtra("t").orEmpty(), intent.getStringExtra("w").orEmpty())
            else -> null
        }
        intent.removeExtra(EXTRA_TARGET)
    }

    fun pendingIntent(context: Context, link: DeepLink): PendingIntent {
        val (target, meeting) = when (link) {
            is DeepLink.Processing -> "processing" to link.meetingId
            is DeepLink.Recording -> "recording" to link.meetingId
            DeepLink.LiveRecording -> "live_recording" to null
            DeepLink.Models -> "models" to null
            DeepLink.Bible -> "bible" to null
            DeepLink.Devotional -> "devotional" to null
            DeepLink.PrayerList -> "prayerlist" to null
            DeepLink.ReadingPlans -> "plans" to null
            DeepLink.Home -> "home" to null
            DeepLink.Tasks -> "tasks" to null
            DeepLink.Inbox -> "inbox" to null
            DeepLink.WorkSpace -> "work" to null
            is DeepLink.Capture -> "capture" to link.how
            DeepLink.Learn -> "learn" to null
            DeepLink.PersonalSpace -> "personal" to null
            DeepLink.Journal -> "journal" to null
            DeepLink.Seeds -> "seeds" to null
            DeepLink.Paywall -> "paywall" to null
            DeepLink.WeeklyReview -> "review" to null
            DeepLink.FridayWrap -> "friday" to null
            is DeepLink.Sweep -> "sweep" to link.projectId
            is DeepLink.Prepare -> "prepare" to link.eventKey
            is DeepLink.RecordEvent -> "record_event" to link.eventKey
        }
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(EXTRA_TARGET, target)
            .apply {
                meeting?.let { putExtra(EXTRA_MEETING, it) }
                when (link) {
                    is DeepLink.Prepare -> { putExtra("k", link.eventKey); putExtra("t", link.title); putExtra("b", link.begin); putExtra("e", link.end); putExtra("p", link.people); putExtra("m", link.emails) }
                    is DeepLink.RecordEvent -> { putExtra("k", link.eventKey); putExtra("t", link.title); putExtra("w", link.workflow) }
                    else -> Unit
                }
            }
        // A distinct request code per destination, so one notification's tap target never
        // replaces another's.
        return PendingIntent.getActivity(
            context, (target + meeting).hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * Every notification MeetingMind posts, and their channels.
 *
 * Privacy rule shared by all of them: only a recording's title and a stage name ever appear —
 * never transcript or summary text, which could be read off a lock screen.
 */
object AppNotifications {
    const val CHANNEL_WORK = "meetmind_processing_channel"
    const val CHANNEL_DOWNLOADS = "meetmind_downloads"
    const val CHANNEL_DONE = "meetmind_finished"
    const val CHANNEL_TRIAL = "meetmind_trial"
    private const val ID_TRIAL = 6001
    const val CHANNEL_DEVOTIONAL = "meetmind_devotional"
    private const val ID_DEVOTIONAL = 5001
    const val ID_DEVOTIONAL_WORK = 5002
    const val CHANNEL_DEVOTIONAL_WORK = "meetmind_devotional_work"

    const val ID_PROCESSING = 2001
    private const val ID_DOWNLOAD_BASE = 3000
    private const val ID_DONE_BASE = 4000

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_WORK, "Transcription in progress", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows progress while a recording is transcribed and analysed"
                setShowBadge(false)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DOWNLOADS, "Downloads", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows progress while an AI model or a Bible translation downloads"
                setShowBadge(false)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DEVOTIONAL, "Daily devotional", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Tells you when today's devotional is ready"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DEVOTIONAL_WORK, "Writing the devotional", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows briefly while today's devotional is being written"
                setShowBadge(false)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_DONE, "Finished", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Tells you when a transcript is ready or a download has finished"
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_TRIAL, "Free trial", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Tells you before a free trial of Pro ends and is charged"
            }
        )
    }

    /**
     * The free trial ends in two days and then charges. Tapping it opens the plans; the action opens the
     * store's subscriptions page, where the person can cancel. Only the wording and dates are shown.
     */
    fun trialEnding(context: Context, title: String, text: String) {
        val manage = android.app.PendingIntent.getActivity(
            context, ID_TRIAL + 1,
            Intent(Intent.ACTION_VIEW, android.net.Uri.parse(com.craftflowtechnologies.meetingmind.core.billing.TrialReminder.PLAY_SUBSCRIPTIONS_URL)),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        post(
            context, ID_TRIAL,
            NotificationCompat.Builder(context, CHANNEL_TRIAL)
                .setSmallIcon(android.R.drawable.ic_menu_day)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(DeepLinks.pendingIntent(context, DeepLink.Paywall))
                .addAction(android.R.drawable.ic_menu_manage, context.getString(com.craftflowtechnologies.meetingmind.R.string.trial_reminder_action_manage), manage)
                .build()
        )
    }

    /**
     * Today's devotional is ready. Only its title shows — a devotional can touch on private
     * things, and lock screens are public.
     */
    fun devotionalReady(context: Context, title: String, label: String) {
        post(
            context, ID_DEVOTIONAL,
            NotificationCompat.Builder(context, CHANNEL_DEVOTIONAL)
                .setSmallIcon(android.R.drawable.ic_menu_day)
                .setContentTitle("Your devotional for today")
                .setContentText(title)
                .setSubText(label)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(DeepLinks.pendingIntent(context, DeepLink.Devotional))
                .addAction(android.R.drawable.ic_menu_view, "Open", DeepLinks.pendingIntent(context, DeepLink.Devotional))
                .build()
        )
    }

    /**
     * Delivery time came and there is no devotional. Says so, says why, and offers the two things
     * that help: write it now, or read a classic. Replaced by [devotionalReady] if one arrives.
     */
    fun devotionalNotReady(context: Context, reason: com.craftflowtechnologies.meetingmind.core.devotional.NotReadyReason) {
        post(
            context, ID_DEVOTIONAL,
            NotificationCompat.Builder(context, CHANNEL_DEVOTIONAL)
                .setSmallIcon(android.R.drawable.ic_menu_day)
                .setContentTitle(NOT_READY_TITLE)
                .setContentText(reason.line)
                .setStyle(NotificationCompat.BigTextStyle().bigText(reason.line))
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setContentIntent(DeepLinks.pendingIntent(context, DeepLink.Devotional))
                .addAction(android.R.drawable.ic_popup_sync, ACTION_WRITE_NOW, devotionalAction(context, DevotionalActionReceiver.WRITE_NOW))
                .addAction(android.R.drawable.ic_menu_view, ACTION_CLASSIC, devotionalAction(context, DevotionalActionReceiver.CLASSIC))
                .build()
        )
    }

    /** Shown in place of the "isn't ready" notice while a write that was asked for runs. */
    fun devotionalWritingNow(context: Context) {
        post(context, ID_DEVOTIONAL, devotionalWriting(context))
    }

    /** "Writing today's devotional…" — also the foreground notification of the write itself. */
    fun devotionalWriting(context: Context): android.app.Notification {
        ensureChannels(context)
        return NotificationCompat.Builder(context, CHANNEL_DEVOTIONAL_WORK)
            .setSmallIcon(android.R.drawable.ic_menu_day)
            .setContentTitle("Writing today's devotional…")
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(DeepLinks.pendingIntent(context, DeepLink.Devotional))
            .build()
    }

    /** Clears the devotional notification (it was opened, or is no longer true). */
    fun clearDevotional(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(ID_DEVOTIONAL) }
    }

    private fun devotionalAction(context: Context, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            context, action.hashCode(),
            Intent(context, DevotionalActionReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    const val NOT_READY_TITLE = "Today's devotional isn't ready yet"
    const val ACTION_WRITE_NOW = "Write it now"
    const val ACTION_CLASSIC = "Read a classic instead"

    const val CHANNEL_REMINDERS = "meetmind_reminders"
    const val CHANNEL_WORK_RHYTHM = "meetmind_work_rhythm"
    const val CHANNEL_SWEEP = "meetmind_friday_sweep"
    const val ID_SWEEP = 7300
    const val CHANNEL_PERSONAL_RHYTHM = "meetmind_personal_rhythm"

    /**
     * A calm Personal reminder (opt-in daily routines, unlocked time capsules).
     * Dedicated channel so users can configure Personal notifications independently of Faith or Work.
     */
    fun personalReminder(context: Context, id: Int, title: String, text: String, link: DeepLink = DeepLink.PersonalSpace) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL_PERSONAL_RHYTHM, "Time capsules", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "When a sealed time capsule is ready to open"
                }
            )
        }
        post(
            context, 7000 + (id and 0x3FF),
            NotificationCompat.Builder(context, CHANNEL_PERSONAL_RHYTHM)
                .setSmallIcon(com.craftflowtechnologies.meetingmind.R.drawable.ic_zuri_glyph)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(DeepLinks.pendingIntent(context, link))
                .build()
        )
    }

    /**
     * A Work nudge: the morning line, Prep, "Starting now" or the weekly review. The words come
     * from `WorkNotices`, which already leaves out titles and names for a sensitive profile.
     */
    fun workNotice(context: Context, n: com.craftflowtechnologies.meetingmind.core.work.WorkNotice) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL_WORK_RHYTHM, "Work rhythm", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Your morning line, meeting prep, \"starting now\" and the weekly review, on your working days and hours"
                }
            )
        }
        post(
            context, n.id,
            NotificationCompat.Builder(context, CHANNEL_WORK_RHYTHM)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(n.title)
                .setContentText(n.text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(n.text))
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(DeepLinks.pendingIntent(context, n.link))
                .build()
        )
    }

    /** The Friday sweep's one quiet line. Low importance: no sound, no heads-up. */
    fun sweepReady(context: Context, text: String, link: DeepLink) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL_SWEEP, "Friday sweep", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "The Friday sweep: updates Zuri prepared for your projects. Nothing is changed until you review it."
                }
            )
        }
        post(
            context, ID_SWEEP,
            NotificationCompat.Builder(context, CHANNEL_SWEEP)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Friday sweep")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(DeepLinks.pendingIntent(context, link))
                .build()
        )
    }

    /** A gentle reminder: prayer times, today's reading, evening reflection, a meeting soon. */
    fun faithReminder(context: Context, id: Int, title: String, text: String, link: DeepLink) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL_REMINDERS, "Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Prayer times, reading plans, evening reflection and meetings" }
            )
        }
        post(
            context, 6000 + id,
            NotificationCompat.Builder(context, CHANNEL_REMINDERS)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(DeepLinks.pendingIntent(context, link))
                .build()
        )
    }

    /** A task's reminder, with "Done" right on the notification. */
    fun taskReminder(context: Context, id: Int, title: String, text: String, done: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL_REMINDERS, "Reminders", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Prayer times, reading plans, evening reflection and meetings" }
            )
        }
        post(
            context, id,
            NotificationCompat.Builder(context, CHANNEL_REMINDERS)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(text)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(DeepLinks.pendingIntent(context, DeepLink.Tasks))
                .addAction(android.R.drawable.checkbox_on_background, "Done", done)
                .build()
        )
    }

    /** The ongoing notification while a recording is processed. */
    fun processingProgress(
        context: Context,
        meetingId: String,
        title: String,
        step: String,
        percent: Int,
        queuedBehind: Int,
        cancelIntent: PendingIntent?
    ) = NotificationCompat.Builder(context, CHANNEL_WORK)
        .setSmallIcon(android.R.drawable.stat_notify_sync)
        .setContentTitle(if (queuedBehind > 0) "Transcribing “$title” · $queuedBehind more waiting" else "Transcribing “$title”")
        .setContentText(step)
        .setSubText(if (percent in 1..99) "$percent%" else null)
        .setProgress(100, percent.coerceIn(0, 100), percent <= 0)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setSilent(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        .setContentIntent(DeepLinks.pendingIntent(context, DeepLink.Processing(meetingId)))
        .apply { cancelIntent?.let { addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", it) } }
        .build()

    fun processingFinished(context: Context, meetingId: String, title: String, outcome: Outcome, detail: String? = null) {
        val (heading, text, link) = when (outcome) {
            Outcome.READY -> Triple("$title is ready.", null, DeepLink.Recording(meetingId))
            Outcome.NEEDS_MODEL -> Triple("Recording saved", "Waiting for Hearing. Tap to get it; the recording finishes on its own.", DeepLink.Models)
            Outcome.NEEDS_LANGUAGE_MODEL -> Triple(
                "Transcript ready",
                "“$title” has its words, but no summary or action items. Download a language model to get them.",
                DeepLink.Models
            )
            Outcome.FAILED -> Triple("Couldn’t finish “$title”", detail ?: "Tap to try again.", DeepLink.Processing(meetingId))
        }
        post(
            context, ID_DONE_BASE + (meetingId.hashCode() and 0xFFF),
            NotificationCompat.Builder(context, CHANNEL_DONE)
                .setSmallIcon(
                    when (outcome) {
                        Outcome.FAILED -> android.R.drawable.stat_notify_error
                        Outcome.READY -> com.craftflowtechnologies.meetingmind.R.drawable.ic_zuri_glyph
                        Outcome.NEEDS_MODEL, Outcome.NEEDS_LANGUAGE_MODEL -> android.R.drawable.stat_sys_download_done
                    }
                )
                .setContentTitle(heading)
                .setContentText(text)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setContentIntent(DeepLinks.pendingIntent(context, link))
                .build()
        )
    }

    /** NEEDS_LANGUAGE_MODEL: the transcript is saved and complete, only the summary step was skipped. */
    enum class Outcome { READY, NEEDS_MODEL, NEEDS_LANGUAGE_MODEL, FAILED }

    /**
     * What a note-ready notification says (signature moments §9, ZURI_EXPERIENCE §5.8). [voiced] is the one
     * companion-voiced notification a day, outside quiet hours: it may use the sermon line and alerts. Beyond
     * the cap the plain status still posts, quietly, because status is never withheld. A prayer request or a
     * grief tag always gets the plain title line. The user's name never appears here.
     */
    data class NoteReadyCopy(val title: String, val text: String?, val alert: Boolean) {
        companion object {
            fun of(
                noteTitle: String, sermon: Boolean, sensitive: Boolean, onDevice: Boolean, voiced: Boolean,
                ready: (String) -> String, sermonReady: String, tapToOpen: String, madeOnPhone: String
            ): NoteReadyCopy {
                val title = if (voiced && sermon && !sensitive) sermonReady else ready(noteTitle)
                val text = when {
                    onDevice -> madeOnPhone
                    voiced -> tapToOpen
                    else -> null
                }
                return NoteReadyCopy(title, text, alert = voiced)
            }
        }
    }

    /**
     * The note-ready notification (Z-34): the neutral `ic_zuri_glyph` small icon, never a character drawing,
     * and a tap opens the note itself, where its ticket plays the First Keep. Replaces the old
     * "Transcript ready" status notification.
     */
    fun noteReady(context: Context, meetingId: String, copy: NoteReadyCopy) {
        post(
            context, ID_DONE_BASE + (meetingId.hashCode() and 0xFFF),
            NotificationCompat.Builder(context, CHANNEL_DONE)
                .setSmallIcon(com.craftflowtechnologies.meetingmind.R.drawable.ic_zuri_glyph)
                .setContentTitle(copy.title)
                .apply { copy.text?.let { setContentText(it) } }
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setSilent(!copy.alert)
                .setPriority(if (copy.alert) NotificationCompat.PRIORITY_DEFAULT else NotificationCompat.PRIORITY_LOW)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .setContentIntent(DeepLinks.pendingIntent(context, DeepLink.Recording(meetingId)))
                .build()
        )
    }

    fun downloadId(modelId: String) = ID_DOWNLOAD_BASE + (modelId.hashCode() and 0x3FF)

    fun downloadProgress(context: Context, modelName: String, done: Long, total: Long, pauseIntent: PendingIntent?) =
        NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading $modelName")
            .setContentText(if (total > 0) "${mb(done)} of ${mb(total)}" else "Starting…")
            .setSubText(if (total > 0) "${(done * 100 / total).coerceIn(0, 100)}%" else null)
            .setProgress(100, if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else 0, total <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(DeepLinks.pendingIntent(context, DeepLink.Models))
            .apply { pauseIntent?.let { addAction(android.R.drawable.ic_media_pause, "Pause", it) } }
            .build()

    fun downloadFinished(context: Context, modelId: String, modelName: String, ok: Boolean, detail: String?) {
        post(
            context, downloadId(modelId) + 500,
            NotificationCompat.Builder(context, CHANNEL_DONE)
                .setSmallIcon(if (ok) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error)
                .setContentTitle(if (ok) "$modelName is ready" else "Download paused: $modelName")
                .setContentText(if (ok) "It will be used for your next recording." else detail ?: "It will continue when you're back online.")
                .setAutoCancel(true)
                .setContentIntent(DeepLinks.pendingIntent(context, DeepLink.Models))
                .build()
        )
    }

    fun bibleDownloadId(bibleId: Int) = ID_DOWNLOAD_BASE + 1500 + (bibleId and 0x3FF)

    fun bibleDownloadProgress(context: Context, label: String, done: Int, total: Int, book: String?, pauseIntent: PendingIntent?) =
        NotificationCompat.Builder(context, CHANNEL_DOWNLOADS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Downloading the $label Bible")
            .setContentText(if (done > 0) "$done of $total chapters" + (book?.let { " · $it" } ?: "") else "Starting…")
            .setSubText(if (total > 1 && done > 0) "${done * 100 / total}%" else null)
            .setProgress(total.coerceAtLeast(1), done.coerceIn(0, total.coerceAtLeast(1)), done <= 0)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(DeepLinks.pendingIntent(context, DeepLink.Bible))
            .apply { pauseIntent?.let { addAction(android.R.drawable.ic_media_pause, "Pause", it) } }
            .build()

    fun bibleDownloadFinished(context: Context, bibleId: Int, label: String, ok: Boolean) {
        post(
            context, bibleDownloadId(bibleId) + 500,
            NotificationCompat.Builder(context, CHANNEL_DONE)
                .setSmallIcon(if (ok) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error)
                .setContentTitle(if (ok) "The $label Bible is on your phone" else "Bible download paused")
                .setContentText(if (ok) "Read and search it anywhere, even offline." else "Open the Bible to try again.")
                .setAutoCancel(true)
                .setContentIntent(DeepLinks.pendingIntent(context, DeepLink.Bible))
                .build()
        )
    }

    private fun post(context: Context, id: Int, notification: android.app.Notification) {
        ensureChannels(context)
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) } // no permission → silently skip
    }

    private fun mb(bytes: Long) = if (bytes >= 1_000_000_000) "%.1f GB".format(bytes / 1e9) else "${bytes / 1_000_000} MB"
}

/**
 * The two buttons on the "isn't ready yet" notification. Neither opens a screen from here (Android
 * forbids that from a broadcast); both do their work, then replace the notification with the
 * result, which opens the devotional when tapped.
 */
class DevotionalActionReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        when (intent.action) {
            WRITE_NOW -> {
                AppNotifications.devotionalWritingNow(app)
                com.craftflowtechnologies.meetingmind.core.devotional.DevotionalScheduler.writeNow(app, fromNotice = true)
            }
            CLASSIC -> {
                AppNotifications.devotionalWritingNow(app)
                val pending = goAsync()
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO).launch {
                    try {
                        val repo = com.craftflowtechnologies.meetingmind.core.devotional.DevotionalRepository(app)
                        val classic = com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalAsk(writer = com.craftflowtechnologies.meetingmind.ai.devotional.DevotionalWriter.CLASSIC)
                        val daily = repo.ensure(java.time.LocalDate.now(), ask = classic)
                        if (daily != null) {
                            com.craftflowtechnologies.meetingmind.core.widget.Widgets.refresh(app)
                            com.craftflowtechnologies.meetingmind.core.devotional.DevotionalScheduler.announce(app, daily)
                        } else AppNotifications.devotionalNotReady(app, com.craftflowtechnologies.meetingmind.core.devotional.NotReadyReason.AI_UNAVAILABLE)
                    } catch (e: Exception) {
                        android.util.Log.w("DevotionalAction", "Classic could not be put out: ${e.message}", e)
                        AppNotifications.devotionalNotReady(app, com.craftflowtechnologies.meetingmind.core.devotional.NotReadyReason.AI_UNAVAILABLE)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    companion object {
        const val WRITE_NOW = "com.craftflowtechnologies.meetingmind.DEVOTIONAL_WRITE_NOW"
        const val CLASSIC = "com.craftflowtechnologies.meetingmind.DEVOTIONAL_CLASSIC"
    }
}
