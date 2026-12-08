package com.craftflowtechnologies.meetingmind.feature.work

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.lifecycleScope
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.database.NotebookEntity
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.core.work.ShareIn
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.MeetMindTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * "Which project?" for text shared into the app (the share target). The person picks a project, or
 * none (the default), and the text is saved there: filed into the project, or kept in the Work inbox.
 */
class ShareToProjectActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shared = Intent(intent)
        setContent {
            MeetMindTheme(darkTheme = true) {
                SharePicker(
                    onSplit = {
                        val text = shared.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
                        if (text.isNotBlank()) {
                            com.craftflowtechnologies.meetingmind.feature.work.drop.DropItInHandoff.offer(text)
                            startActivity(Intent(this, com.craftflowtechnologies.meetingmind.MainActivity::class.java)
                                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                        } else {
                            toast("Nothing to split.")
                        }
                        finish()
                    },
                    onSave = { project ->
                        lifecycleScope.launch {
                            val saved = runCatching {
                                ShareIn.handle(applicationContext, shared, project?.id, project?.name)
                            }.getOrDefault(-1)
                            toast(
                                when {
                                    saved < 0 -> "Couldn't save that. Try sharing it again."
                                    project != null -> "Saved to ${project.name}"
                                    else -> "Saved to your Work inbox"
                                }
                            )
                            finish()
                        }
                    },
                    onDismiss = { finish() }
                )
            }
        }
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    companion object {
        /** The intent that opens the picker for a text share: the share itself, aimed at this activity. */
        fun intentFor(context: Context, share: Intent): Intent = Intent(share).setClass(context, ShareToProjectActivity::class.java)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SharePicker(onSplit: () -> Unit, onSave: (NotebookEntity?) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val projects by produceState<List<NotebookEntity>>(emptyList(), context) {
        value = runCatching { MeetMindDatabase.getInstance(context).workDao().observeProjects().first() }.getOrDefault(emptyList())
    }
    var chosen by remember { mutableStateOf<NotebookEntity?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MM.colors.surfaceRaised, shape = MM.radius.sheet) {
        Column(Modifier.navigationBarsPadding().padding(bottom = MM.space.l)) {
            Text("Which project?", style = MM.type.heading, color = MM.colors.ink, modifier = Modifier.padding(horizontal = MM.space.l, vertical = MM.space.s))
            Text(
                "Without a project it goes to your Work inbox.",
                style = MM.type.secondary, color = MM.colors.inkSecondary,
                modifier = Modifier.padding(horizontal = MM.space.l)
            )
            ProjectChoice("No project", selected = chosen == null) { chosen = null }
            projects.forEach { p -> ProjectChoice(p.name, selected = chosen?.id == p.id) { chosen = p } }
            PrimaryButton("Save", { onSave(chosen) }, Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(top = MM.space.m))
            SecondaryButton(
                "Split it into pieces",
                onSplit,
                Modifier.fillMaxWidth().padding(horizontal = MM.space.l).padding(top = MM.space.s)
            )
        }
    }
}

@Composable
private fun ProjectChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch).clickable(onClick = onClick).padding(horizontal = MM.space.l, vertical = MM.space.s),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MM.type.body, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (selected) Icon(Icons.Filled.Check, null, tint = MM.colors.accent)
    }
}
