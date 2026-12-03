package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.work.PrepReminderStore
import com.craftflowtechnologies.meetingmind.core.work.PrepReminders
import com.craftflowtechnologies.meetingmind.core.work.PulseEvent
import com.craftflowtechnologies.meetingmind.core.work.WorkRhythmScheduler
import com.craftflowtechnologies.meetingmind.core.work.WorkSettings
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Remind me at HH:mm to record", for one upcoming event. The switch overrides the global Prepare reminder for this
 * event only: on always reminds, off never does. Until the person touches it, it follows the global setting.
 * Shown on the Prepare page for a calendar event that has not begun.
 */
@Composable
internal fun PrepReminderRow(event: PulseEvent, nowMs: Long, modifier: Modifier = Modifier) {
    val context = LocalContext.current.applicationContext
    val settings by remember(context) { UserPreferencesManager(context).workSettings }.collectAsState(initial = WorkSettings())
    val store = remember(context) { PrepReminderStore(context) }
    var override by remember(event.key) { mutableStateOf(store.get(event.key)) }
    val checked = override ?: settings.notifyPrep
    val at = remember(event.begin, settings.prepLeadMinutes) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(PrepReminders.remindAt(event.begin, settings.prepLeadMinutes)))
    }
    val c = MM.colors
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("prep_remind_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text("Remind me at $at to record", style = MM.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
            Text(
                when (override) {
                    null -> if (settings.notifyPrep) "Your Prepare reminder setting" else "Off in your Prepare reminder setting"
                    true -> "On for this meeting only"
                    false -> "Off for this meeting only"
                },
                style = MM.type.caption, color = c.inkMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { on ->
                override = on
                store.set(event.key, on, event.begin, nowMs)
                if (on) WorkRhythmScheduler.ensureTick(context)
            }
        )
    }
}
