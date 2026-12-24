package com.craftflowtechnologies.meetingmind.feature.faith

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.faith.PrayerTime
import com.craftflowtechnologies.meetingmind.core.faith.ReminderSettings
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/** The three prayer times, on or off. The same setting as the prayer list's and Settings'. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrayerTimeChips(settings: ReminderSettings, onChange: (ReminderSettings) -> Unit) {
    Text("A quiet reminder, if you want one", style = MM.type.secondary, color = MM.colors.inkSecondary)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
        PrayerTime.entries.forEach { t ->
            val on = t in settings.prayerTimes
            FilterChip(on, { onChange(settings.copy(prayerTimes = if (on) settings.prayerTimes - t else settings.prayerTimes + t)) },
                label = { Text("${t.label} · %d:%02d".format(t.defaultMinutes / 60, t.defaultMinutes % 60)) },
                modifier = Modifier.testTag("remind_${t.name.lowercase()}"))
        }
    }
}

/**
 * The saved reminder settings and a way to change them. Turning a time on asks for permission to
 * notify, if it has not been given.
 */
@Composable
fun rememberPrayerReminders(): Pair<ReminderSettings, (ReminderSettings) -> Unit> {
    val context = LocalContext.current.applicationContext
    val prefs = remember { UserPreferencesManager(context) }
    val settings by prefs.reminderSettings.collectAsState(ReminderSettings())
    val scope = rememberCoroutineScope()
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    return settings to { next: ReminderSettings ->
        if (Build.VERSION.SDK_INT >= 33 && (next.prayerTimes - settings.prayerTimes).isNotEmpty() &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
        scope.launch { prefs.setReminderSettings(next) }
        Unit
    }
}

/** Reminders on their own page: the three times over the lake. */
@Composable
fun PrayerRemindersScreen(settings: ReminderSettings, onChange: (ReminderSettings) -> Unit, onBack: () -> Unit) {
    val scene = remember { com.craftflowtechnologies.meetingmind.feature.world.scene.faith.LakeScene(.9f) }
    SceneAndSheet(scene, "Prayer reminders", onBack, sheetKey = Unit) {
        PrayerTimeChips(settings, onChange)
        Text("Nothing arrives during your quiet hours, and nothing is said about days you miss.", style = MM.type.caption, color = MM.colors.inkMuted)
    }
}
