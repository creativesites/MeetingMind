package com.craftflowtechnologies.meetingmind.feature.phoneai

import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver
import com.craftflowtechnologies.meetingmind.core.model.AiModelInfo
import com.craftflowtechnologies.meetingmind.core.setup.ModelWords
import com.craftflowtechnologies.meetingmind.core.setup.SetupGuide
import com.craftflowtechnologies.meetingmind.core.setup.SetupPart
import com.craftflowtechnologies.meetingmind.core.setup.choices
import com.craftflowtechnologies.meetingmind.ui.theme.Accent
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.InkSecondary
import com.craftflowtechnologies.meetingmind.ui.theme.Line
import com.craftflowtechnologies.meetingmind.ui.theme.Success
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import com.craftflowtechnologies.meetingmind.ui.theme.Warning

/** The title of the choose sheet for [part]: how MeetingMind hears, tells voices apart, or thinks. */
internal fun chooseTitle(part: SetupPart): String = when (part) {
    SetupPart.HEAR -> "Choose how MeetingMind hears"
    SetupPart.SPEAKERS -> "Choose how MeetingMind tells voices apart"
    SetupPart.THINK -> "Choose how MeetingMind thinks"
}

/**
 * Every model for one job, in a person's words. One is enough; the sheet says so. Nothing is
 * called wrong or recommended: a speech model that can't hear the recording language just says so.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChooseModelSheet(
    part: SetupPart,
    language: String?,
    ramMb: Int,
    inUseId: String?,
    installedIds: Set<String>,
    downloadingIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onUse: (String) -> Unit,
    onGet: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val languageName = SetupGuide.languageName(language)
    // Opens fully and scrolls: a job can offer five models, more than fit on a phone screen.
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SurfaceBase) {
        Column(
            Modifier.fillMaxWidth()
                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()
                .testTag("choose_model_sheet")
        ) {
            Text(chooseTitle(part), fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink, letterSpacing = (-0.3).sp)
            Text(
                "One is enough. Get another only if you record in other languages, or want faster or more accurate.",
                fontSize = 13.sp, lineHeight = 18.sp, color = InkSecondary, modifier = Modifier.padding(top = 6.dp)
            )
            if (part == SetupPart.HEAR) {
                Text("Recording language: $languageName", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.padding(top = 10.dp))
            }
            part.choices().forEach { model ->
                ChooseCard(
                    part = part,
                    model = model,
                    languageName = languageName,
                    language = language,
                    ramMb = ramMb,
                    inUse = model.id == inUseId,
                    installed = model.id in installedIds,
                    downloading = model.id in downloadingIds,
                    progress = downloadProgress[model.id] ?: 0f,
                    onUse = onUse,
                    onGet = onGet
                )
            }
        }
    }
}

@Composable
private fun ChooseCard(
    part: SetupPart,
    model: AiModelInfo,
    languageName: String,
    language: String?,
    ramMb: Int,
    inUse: Boolean,
    installed: Boolean,
    downloading: Boolean,
    progress: Float,
    onUse: (String) -> Unit,
    onGet: (String) -> Unit
) {
    val words = ModelWords.of(model)
    val fit = if (part == SetupPart.HEAR) AsrModelResolver.fit(model.id, language) else null
    val fits = model.minimumRamMb <= ramMb
    Column(
        Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(16.dp))
            .border(1.dp, if (inUse) Accent else Line, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(words.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.weight(1f))
            when {
                inUse -> Text("✓ In use", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Success)
                installed -> Text("On this phone", fontSize = 12.sp, color = InkMuted)
            }
        }
        Text(words.goodFor, fontSize = 13.sp, color = InkSecondary, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Chip(SetupGuide.formatBytes(model.sizeBytes), InkSecondary)
            if (words.tradeoff.isNotBlank()) Chip(words.tradeoff, InkSecondary, Modifier.weight(1f, fill = false))
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (fit != null) {
                Chip(fitLabel(fit, languageName), if (fit == AsrModelResolver.Fit.NONE) Warning else Accent)
            }
            Chip(if (fits) "Fits this phone" else "Needs a phone with more memory", if (fits) InkSecondary else Warning)
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            when {
                downloading -> Text("Getting it · ${(progress * 100).toInt()}%", fontSize = 13.sp, color = Accent, modifier = Modifier.weight(1f))
                fit == AsrModelResolver.Fit.NONE -> Text("Doesn't hear $languageName", fontSize = 13.sp, color = Warning, modifier = Modifier.weight(1f))
                inUse -> Spacer(Modifier.weight(1f))
                installed && part != SetupPart.SPEAKERS -> {
                    Spacer(Modifier.weight(1f))
                    PhonePill("Use this", "Use ${words.name}", onClick = { onUse(model.id) }, primary = true)
                }
                !installed -> {
                    Spacer(Modifier.weight(1f))
                    PhonePill("Get · ${SetupGuide.formatBytes(model.sizeBytes)}", "Get ${words.name}", onClick = { onGet(model.id) }, primary = true)
                }
                else -> Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun Chip(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(modifier.clip(RoundedCornerShape(50)).border(1.dp, Line, RoundedCornerShape(50)).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(text, fontSize = 12.sp, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
