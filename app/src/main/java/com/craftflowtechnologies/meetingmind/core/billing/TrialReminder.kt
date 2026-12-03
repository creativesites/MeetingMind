package com.craftflowtechnologies.meetingmind.core.billing

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.notify.AppNotifications
import com.craftflowtechnologies.meetingmind.core.work.WorkSettings
import com.craftflowtechnologies.meetingmind.core.work.WorkWindow
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.concurrent.TimeUnit

/**
 * When the trial reminder goes out. Pure, so the timing is tested on the JVM.
 *
 * The reminder is due at [TrialInfo.remindAtMs] (two days before the trial ends). If that moment is in the
 * person's quiet hours it moves to the end of quiet hours, provided that still comes before the trial ends;
 * if it would not, the reminder stays where it was, because a charge is coming and the reminder matters more.
 */
object TrialReminderTiming {
    /** The epoch ms to send, or null when the trial is over. [quiet] is the person's quiet-hours setting, if any. */
    fun fireAtMs(trial: TrialInfo, nowMs: Long, quiet: WorkSettings?, zone: ZoneId): Long? {
        if (nowMs >= trial.endsAtMs) return null
        val due = maxOf(trial.remindAtMs, nowMs)
        if (quiet == null || !quiet.quietHoursOn) return due
        val local = Instant.ofEpochMilli(due).atZone(zone).toLocalDateTime()
        if (!WorkWindow.inQuietHours(quiet, local.hour * 60 + local.minute)) return due
        val afterQuiet = quietEndAfter(local, quiet.quietEndMinute).atZone(zone).toInstant().toEpochMilli()
        return if (afterQuiet < trial.endsAtMs) afterQuiet else due
    }

    /** The first moment at or after [local] when quiet hours end, at [endMinute] past midnight. */
    fun quietEndAfter(local: LocalDateTime, endMinute: Int): LocalDateTime {
        var end = local.toLocalDate().atStartOfDay().plusMinutes(endMinute.toLong())
        if (!end.isAfter(local)) end = end.plusDays(1)
        return end
    }

    /** A running trial that the store says will charge at its end. A trial the person cancelled gets no reminder. */
    fun trialToRemind(entitlements: Entitlements, nowMs: Long): TrialInfo? {
        val trial = TrialStatus.of(entitlements, nowMs) ?: return null
        return if (entitlements.willRenew) trial else null
    }
}

/**
 * Schedules ONE reminder for a running trial, at [TrialReminderTiming.fireAtMs]. Google Play does not remind
 * people before a trial charges, so the app does. Keyed by the trial's end, so the same trial never gets two.
 * Called whenever the store's entitlements change (see [com.craftflowtechnologies.meetingmind.MeetingMindApp]).
 */
object TrialReminder {
    const val WORK_NAME = "meetmind-trial-reminder"
    const val KEY_ENDS_AT = "ends_at"
    const val PLAY_SUBSCRIPTIONS_URL = "https://play.google.com/store/account/subscriptions"
    const val PREFS = "trial_reminder"
    private const val SCHEDULED_END = "scheduled_end"
    private const val SCHEDULED_AT = "scheduled_at"
    const val SENT_END = "sent_end"

    suspend fun sync(context: Context, entitlements: Entitlements, nowMs: Long = System.currentTimeMillis()) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val wm = WorkManager.getInstance(app)
        val trial = TrialReminderTiming.trialToRemind(entitlements, nowMs)
        if (trial == null) {
            wm.cancelUniqueWork(WORK_NAME)
            prefs.edit().remove(SCHEDULED_END).remove(SCHEDULED_AT).apply()
            return
        }
        // Already sent for this trial's end: never a second one.
        if (prefs.getLong(SENT_END, 0L) == trial.endsAtMs) return
        val quiet = runCatching { UserPreferencesManager(app).workSettings.first() }.getOrNull()
        val fireAt = TrialReminderTiming.fireAtMs(trial, nowMs, quiet, ZoneId.systemDefault()) ?: run {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        if (prefs.getLong(SCHEDULED_END, 0L) == trial.endsAtMs && prefs.getLong(SCHEDULED_AT, 0L) == fireAt) return
        val request = OneTimeWorkRequestBuilder<TrialReminderWorker>()
            .setInitialDelay(maxOf(0L, fireAt - nowMs), TimeUnit.MILLISECONDS)
            .setInputData(workDataOf(KEY_ENDS_AT to trial.endsAtMs))
            .build()
        wm.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        prefs.edit().putLong(SCHEDULED_END, trial.endsAtMs).putLong(SCHEDULED_AT, fireAt).apply()
    }

    /** The reminder's text, built from the trial's end, the days left and the yearly price when the store knows it. */
    fun text(context: Context, endsAtMs: Long, nowMs: Long, priceText: String?): Pair<String, String> {
        val zone = ZoneId.systemDefault()
        val daysLeft = ((endsAtMs - nowMs + TrialTerms.DAY_MS - 1) / TrialTerms.DAY_MS).toInt().coerceAtLeast(1)
        val date = Instant.ofEpochMilli(endsAtMs).atZone(zone).toLocalDate().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
        val title = context.resources.getQuantityString(com.craftflowtechnologies.meetingmind.R.plurals.trial_reminder_title, daysLeft, daysLeft)
        val body = if (priceText.isNullOrBlank()) {
            context.getString(com.craftflowtechnologies.meetingmind.R.string.trial_reminder_body_no_price, date)
        } else {
            context.getString(com.craftflowtechnologies.meetingmind.R.string.trial_reminder_body_price, date, priceText)
        }
        return title to body
    }
}

/** Posts the trial reminder for the trial it was queued for, unless that trial has since ended or converted. */
class TrialReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        val endsAt = inputData.getLong(TrialReminder.KEY_ENDS_AT, 0L)
        if (endsAt == 0L) return Result.success()
        val prefs = app.getSharedPreferences(TrialReminder.PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong(TrialReminder.SENT_END, 0L) == endsAt) return Result.success()
        val now = System.currentTimeMillis()
        val trial = TrialReminderTiming.trialToRemind(Billing.gateway.entitlements.value.effective(now), now)
        if (trial == null || trial.endsAtMs != endsAt) return Result.success()
        val price = runCatching {
            Billing.gateway.offers().firstOrNull { it.plan == trial.plan && it.isYearly }?.priceText
        }.getOrNull()
        val (title, body) = TrialReminder.text(app, endsAt, now, price)
        AppNotifications.trialEnding(app, title, body)
        prefs.edit().putLong(TrialReminder.SENT_END, endsAt).apply()
        return Result.success()
    }
}
