package com.craftflowtechnologies.meetingmind.feature.work

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel as composeViewModel
import com.craftflowtechnologies.meetingmind.core.ui.work.TrustKind
import com.craftflowtechnologies.meetingmind.core.ui.work.TrustMark
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveEyebrow
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSecondaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveTitle
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase

/**
 * Where a statement came from. Give an [itemId] when there is one (its evidence is looked up), or a
 * [meetingId] and [startMs] for a moment that is already known (for example a cited Ask source).
 */
data class SourceRef(
    val itemId: String? = null,
    val meetingId: String? = null,
    val startMs: Long? = null,
    val title: String = "",
    val quote: String? = null
)

/**
 * The source of one line: who said it, when, the quote kept as evidence, and a way to play the
 * moment. "Open in transcript" hands the meeting and the moment back to the caller, which opens the
 * recording there.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceSheet(
    source: SourceRef,
    onOpenInTranscript: (meetingId: String, startMs: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val pageVm: ContextPageViewModel = composeViewModel()
    val detail by produceState<SourceDetail?>(null, source.itemId) {
        value = source.itemId?.let { pageVm.source(it) }
    }
    val d = detail
    val meetingId = d?.meetingId ?: source.meetingId
    val startMs = d?.startMs ?: source.startMs
    val quote = d?.quote ?: source.quote
    val title = d?.title ?: source.title.ifBlank { "Source" }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SurfaceBase) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 16.dp).testTag("source_sheet")) {
            AliveEyebrow("Source")
            AliveTitle(title, modifier = Modifier.padding(top = 4.dp), size = 22)

            val meta = listOfNotNull(
                d?.speaker,
                startMs?.let { formatTime(it) },
                d?.at?.let { dayLabel(it) }
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(meta, fontSize = 13.sp, color = MM.colors.inkSecondary, modifier = Modifier.padding(top = 4.dp))
            }

            AliveCard(Modifier.padding(top = 16.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                if (quote != null) {
                    Text(
                        "“$quote”",
                        fontSize = 17.sp,
                        lineHeight = 25.sp,
                        fontStyle = FontStyle.Italic,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                        color = MM.colors.ink
                    )
                } else {
                    Text(
                        "No quote was kept for this one. Open the transcript to hear it in context.",
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        color = MM.colors.inkMuted
                    )
                }
                if (d != null) {
                    Row(Modifier.padding(top = 10.dp)) {
                        TrustMark(if (d.reviewed) TrustKind.CONFIRMED else TrustKind.SUGGESTED)
                    }
                }
            }

            if (meetingId != null) {
                Row(
                    Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (startMs != null) {
                        AlivePrimaryButton(
                            "Play this moment",
                            onClick = { onOpenInTranscript(meetingId, startMs) },
                            icon = Icons.Rounded.PlayArrow,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AliveSecondaryButton(
                        "Open in transcript",
                        onClick = { onOpenInTranscript(meetingId, startMs) },
                        modifier = if (startMs != null) Modifier.weight(1f) else Modifier.fillMaxWidth()
                    )
                }
            } else {
                Text("No recording for this one.", fontSize = 14.sp, color = MM.colors.inkMuted, modifier = Modifier.padding(top = 16.dp))
            }
        }
    }
}
