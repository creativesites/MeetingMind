package com.craftflowtechnologies.meetingmind.feature.meetingdetail.components

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.core.integrations.handoff.MeetingHandoff
import com.craftflowtechnologies.meetingmind.core.integrations.handoff.MeetingHandoffPrefs
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.LineSoft
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * "Send to an app…": hands this meeting to another app on the phone as
 * structured data (title, people, summary, decisions, action items). Lists only
 * apps that understand the format. The person can also have future work
 * meetings sent automatically, and choose whether the transcript goes too.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeetingHandoffSheet(meetingId: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { MeetingHandoffPrefs(context) }
    val apps = remember { MeetingHandoff.receivers(context) }
    var includeTranscript by remember { mutableStateOf(prefs.includeTranscript) }
    var autoSend by remember { mutableStateOf(prefs.autoSend) }

    fun send(pkg: String) {
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val input = MeetingHandoff.load(context, meetingId, includeTranscript) ?: return@runCatching null
                    val json = MeetingHandoff.buildJson(input)
                    MeetingHandoff.sendIntent(context, MeetingHandoff.writeFile(context, json), json, pkg)
                }.getOrNull()
            }
            if (ok == null) {
                Toast.makeText(context, "Couldn't prepare this meeting to send", Toast.LENGTH_SHORT).show()
                return@launch
            }
            prefs.targetPackage = pkg
            prefs.includeTranscript = includeTranscript
            prefs.autoSend = autoSend
            runCatching { context.startActivity(ok) }
                .onFailure { Toast.makeText(context, "That app couldn't open it", Toast.LENGTH_SHORT).show() }
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = SurfaceBase,
    ) {
        Column(modifier = Modifier.navigationBarsPadding().padding(bottom = 12.dp)) {
            Text("Send to an app", fontSize = 20.sp, color = Ink, modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 4.dp))
            Text(
                "Sends the title, people, summary, decisions and action items. Nothing else leaves MeetingMind.",
                fontSize = 13.sp, color = InkMuted,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
            )
            if (apps.isEmpty()) {
                Text(
                    "No app on this phone accepts MeetingMind meetings yet.",
                    fontSize = 15.sp, color = InkMuted, modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                )
            } else {
                apps.forEach { (pkg, label) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { send(pkg) }.padding(horizontal = 24.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = InkMuted, modifier = Modifier.size(20.dp))
                        Text(label, fontSize = 15.sp, color = Ink, modifier = Modifier.padding(start = 18.dp))
                    }
                }
                HorizontalDivider(color = LineSoft)
                ToggleRow("Include the full transcript", includeTranscript) { includeTranscript = it }
                ToggleRow("Send future work meetings automatically", autoSend) { autoSend = it }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 24.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 15.sp, color = Ink, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
