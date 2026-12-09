package com.craftflowtechnologies.meetingmind.ai.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.craftflowtechnologies.meetingmind.ai.automation.AutopilotWorkspace
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.notify.AppNotifications
import com.craftflowtechnologies.meetingmind.core.notify.DeepLink
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Friday afternoon: prepares each opted-in project's sweep and posts one quiet line. It never applies
 * anything; tapping the line opens the review sheet. Gated by [com.craftflowtechnologies.meetingmind.core.billing.Capability.AUTOMATION_RECIPES]
 * through [AutopilotWorkspace.isUnlocked], so a Free account does nothing here.
 */
class FridaySweepWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        runCatching {
            if (!AutopilotWorkspace.isUnlocked(app)) return@runCatching
            val prepared = FridaySweep.runOnce(app)
            val total = prepared.sumOf { it.second.changes.size }
            if (total == 0) return@runCatching
            val db = MeetMindDatabase.getInstance(app)
            val single = prepared.singleOrNull()
            val text = if (single != null) {
                val name = db.notebookDao().getById(single.first)?.name ?: "your project"
                "Zuri prepared ${plural(total)} for $name. Tap to review."
            } else {
                "Zuri prepared ${plural(total)} for ${prepared.size} projects. Tap to review."
            }
            val link = single?.let { DeepLink.Sweep(it.first) } ?: DeepLink.FridayWrap
            AppNotifications.sweepReady(app, text, link)
        }
        return Result.success()
    }

    private fun plural(n: Int) = if (n == 1) "1 update" else "$n updates"
}

/**
 * Keeps one weekly Friday 15:00 job while at least one project is opted in, and none otherwise.
 * UPDATE re-aligns the first run to the next Friday at 15:00 each time it is called.
 */
object FridaySweepScheduler {
    const val UNIQUE_WORK = "friday-sweep"

    fun sync(context: Context, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()) {
        val app = context.applicationContext
        val wm = runCatching { WorkManager.getInstance(app) }.getOrNull() ?: return
        if (FridaySweepPrefs(app).projects().isEmpty()) {
            wm.cancelUniqueWork(UNIQUE_WORK)
            return
        }
        val delay = FridaySchedule.nextRun(now, zone) - now
        wm.enqueueUniquePeriodicWork(
            UNIQUE_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<FridaySweepWorker>(7, TimeUnit.DAYS)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .build()
        )
    }
}
