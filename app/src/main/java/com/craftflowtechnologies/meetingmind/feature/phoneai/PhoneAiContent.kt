package com.craftflowtechnologies.meetingmind.feature.phoneai

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.AsrModelResolver
import com.craftflowtechnologies.meetingmind.ai.modelmanagement.ModelCatalog
import com.craftflowtechnologies.meetingmind.core.model.AiModelInfo
import com.craftflowtechnologies.meetingmind.core.setup.ModelWords
import com.craftflowtechnologies.meetingmind.core.setup.PartStatus
import com.craftflowtechnologies.meetingmind.core.setup.SetupGuide
import com.craftflowtechnologies.meetingmind.core.setup.SetupPart
import com.craftflowtechnologies.meetingmind.core.setup.SetupState
import com.craftflowtechnologies.meetingmind.core.setup.choices
import com.craftflowtechnologies.meetingmind.core.setup.of
import com.craftflowtechnologies.meetingmind.core.companion.CompanionPage
import com.craftflowtechnologies.meetingmind.core.ui.mm.companion.ZuriSlot
import com.craftflowtechnologies.meetingmind.ui.theme.Accent
import com.craftflowtechnologies.meetingmind.ui.theme.Ink
import com.craftflowtechnologies.meetingmind.ui.theme.InkMuted
import com.craftflowtechnologies.meetingmind.ui.theme.InkSecondary
import com.craftflowtechnologies.meetingmind.ui.theme.Line
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize
import com.craftflowtechnologies.meetingmind.ui.theme.OnInk
import com.craftflowtechnologies.meetingmind.ui.theme.Success
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceSunk
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceTrack
import com.craftflowtechnologies.meetingmind.ui.theme.Warning
import com.craftflowtechnologies.meetingmind.ui.theme.Danger


/** The one line the companion says at the top of the page. Pure, so every state can be pinned. */
internal fun companionLine(state: SetupState): String {
    val hear = state.part(SetupPart.HEAR)
    val language = SetupGuide.languageName(hear.language)
    return when {
        state.offlineReady -> "All set. Everything runs on this phone now, even in airplane mode."
        state.downloading -> "Downloading. You can leave this page. I'll tell you when it's done."
        state.doneCount == 0 && !hear.languageMismatch ->
            "To make notes with no internet, your phone needs three things. One of each is enough. I've suggested ones that suit this phone and $language."
        hear.languageMismatch -> "${state.headline}. Keep it, and add one that hears $language."
        !hear.installed -> "I can't hear yet. Get Hearing and your recordings become notes."
        else -> "You can turn speech into words now. Add ${state.missingTitles} and I'll write notes with names, summaries and to-dos."
    }
}

/** "Ready", "Getting it", "Not for Shona yet" or "Needed". */
internal fun jobPillText(p: PartStatus): String = when {
    p.installed -> "Ready"
    p.downloading -> "Getting it"
    p.languageMismatch -> "Not for ${SetupGuide.languageName(p.language)} yet"
    else -> "Needed"
}

/** How well a speech model hears the language, in a person's words. */
internal fun fitLabel(fit: AsrModelResolver.Fit, language: String): String = when (fit) {
    AsrModelResolver.Fit.BEST -> "Best for $language"
    AsrModelResolver.Fit.WORKS -> "Works for $language"
    AsrModelResolver.Fit.NONE -> "Can't hear $language"
}

/**
 * Your phone's AI, without the wiring: every number and list comes in as data and every tap goes
 * out as a callback, so tests can pin each state. [installedIds] are the catalog models on disk.
 */
@Composable
fun PhoneAiContent(
    companionName: String,
    state: SetupState,
    installedIds: Set<String>,
    downloadingIds: Set<String>,
    downloadProgress: Map<String, Float>,
    wifiOnly: Boolean,
    freeStorage: String,
    ramMb: Int,
    deviceLines: List<String>,
    initialJob: SetupPart? = null,
    onBack: () -> Unit,
    onOpenInternetMode: () -> Unit,
    onGetPart: (SetupPart) -> Unit,
    onGetMissing: () -> Unit,
    onWifiOnly: (Boolean) -> Unit,
    onGetModel: (String) -> Unit,
    onPauseModel: (String) -> Unit,
    onCancelModel: (String) -> Unit,
    onUseModel: (SetupPart, String) -> Unit,
    onRemoveModel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = state.part(SetupPart.HEAR).language
    val languageName = SetupGuide.languageName(language)
    val scroll = rememberScrollState()
    // Where each job card sits in the scrolling column, so a deep link can land on it.
    val jobTop = remember { mutableStateMapOf<SetupPart, Int>() }
    var chooser by remember { mutableStateOf<SetupPart?>(null) }
    var pendingRemove by remember { mutableStateOf<AiModelInfo?>(null) }

    val target = initialJob?.let { jobTop[it] }
    LaunchedEffect(target) { if (target != null && target > 0) scroll.animateScrollTo(target) }

    pendingRemove?.let { model ->
        AlertDialog(
            onDismissRequest = { pendingRemove = null },
            title = { Text(stringResource(R.string.models_remove_title, ModelWords.of(model).name)) },
            text = { Text(stringResource(R.string.models_remove_body, SetupGuide.formatBytes(model.sizeBytes))) },
            confirmButton = {
                TextButton(onClick = { onRemoveModel(model.id); pendingRemove = null }, modifier = Modifier.testTag("model_delete_confirm")) {
                    Text(stringResource(R.string.models_remove_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemove = null }) { Text(stringResource(R.string.models_remove_keep)) }
            }
        )
    }

    chooser?.let { part ->
        ChooseModelSheet(
            part = part,
            language = language,
            ramMb = ramMb,
            inUseId = state.part(part).inUse?.id,
            installedIds = installedIds,
            downloadingIds = downloadingIds,
            downloadProgress = downloadProgress,
            onUse = { onUseModel(part, it) },
            onGet = onGetModel,
            onDismiss = { chooser = null }
        )
    }

    Box(modifier.fillMaxSize().background(SurfaceBase)) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(scroll).padding(bottom = 32.dp)
        ) {
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 4.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Ink)
                }
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                com.craftflowtechnologies.meetingmind.core.navigation.AppMenuButton(focus = null)
            }
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text("Your phone's AI", fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = Ink, letterSpacing = (-0.3).sp)
                Text("Notes without internet, private to this phone.", fontSize = 14.sp, color = InkMuted, modifier = Modifier.padding(top = 4.dp))

                CompanionBubble(companionName, companionLine(state), Modifier.padding(top = 20.dp))

                ProgressSummary(state, Modifier.padding(top = 20.dp))

                state.parts.forEachIndexed { i, p ->
                    JobCard(
                        number = i + 1,
                        p = p,
                        languageName = languageName,
                        language = language,
                        ramMb = ramMb,
                        downloadingIds = downloadingIds,
                        installedIds = installedIds,
                        downloadProgress = downloadProgress,
                        onChoose = { chooser = it },
                        onGet = onGetPart,
                        onGetModel = onGetModel,
                        onUse = { onUseModel(p.part, it) },
                        onPause = onPauseModel,
                        onCancel = onCancelModel,
                        modifier = Modifier.padding(top = 12.dp).onGloballyPositioned { jobTop[p.part] = it.positionInParent().y.toInt() }
                    )
                }

                if (state.offlineReady) {
                    AllSetPanel(Modifier.padding(top = 20.dp))
                } else {
                    GetMissing(state, wifiOnly, onGetMissing, onWifiOnly, Modifier.padding(top = 20.dp))
                }

                OnThisPhone(
                    state = state,
                    installedIds = installedIds,
                    freeStorage = freeStorage,
                    onAskRemove = { pendingRemove = it },
                    modifier = Modifier.padding(top = 28.dp)
                )

                InternetCard(state, onOpenInternetMode, Modifier.padding(top = 28.dp))

                ForTheCurious(deviceLines, Modifier.padding(top = 20.dp))
            }
        }
    }
}

@Composable
private fun CompanionBubble(name: String, line: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        ZuriSlot(page = CompanionPage.HOME, size = 44.dp)
        Spacer(Modifier.width(10.dp))
        Column(
            Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(SurfaceSunk).padding(14.dp)
        ) {
            Text(name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = InkMuted)
            Text(line, fontSize = 14.sp, lineHeight = 20.sp, color = Ink, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun ProgressSummary(state: SetupState, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth()) {
        Text("${state.doneCount} of ${state.parts.size} ready", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        Text("One of each is enough", fontSize = 13.sp, color = InkMuted, modifier = Modifier.padding(top = 2.dp))
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.parts.forEach { p ->
                val color = when {
                    p.installed -> Success
                    p.downloading -> Accent
                    else -> Line
                }
                Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(color))
            }
        }
    }
}

@Composable
private fun JobCard(
    number: Int,
    p: PartStatus,
    languageName: String,
    language: String?,
    ramMb: Int,
    downloadingIds: Set<String>,
    installedIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onChoose: (SetupPart) -> Unit,
    onGet: (SetupPart) -> Unit,
    onGetModel: (String) -> Unit,
    onUse: (String) -> Unit,
    onPause: (String) -> Unit,
    onCancel: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tone = when {
        p.installed -> Success
        p.downloading -> Accent
        else -> Warning
    }
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).border(1.dp, Line, RoundedCornerShape(20.dp)).background(SurfaceBase).padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.size(28.dp).clip(CircleShape).background(if (p.installed) Success.copy(alpha = 0.15f) else SurfaceSunk),
                contentAlignment = Alignment.Center
            ) {
                Text("$number", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(p.part.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                Text(p.part.job, fontSize = 13.sp, color = InkSecondary, modifier = Modifier.padding(top = 2.dp))
            }
            Spacer(Modifier.width(8.dp))
            Box(Modifier.clip(RoundedCornerShape(50)).background(tone.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                Text(jobPillText(p), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = tone)
            }
        }
        Column(Modifier.padding(top = 12.dp)) {
            when {
                p.installed -> ReadyBody(p, onChoose)
                p.downloading -> DownloadingBody(p, downloadingIds, downloadProgress, onPause, onCancel)
                else -> NeededBody(p, languageName, language, ramMb, installedIds, downloadingIds, onChoose, onGet, onGetModel, onUse)
            }
        }
    }
}

@Composable
private fun ReadyBody(p: PartStatus, onChoose: (SetupPart) -> Unit) {
    val model = p.inUse ?: p.models.firstOrNull() ?: return
    val words = ModelWords.of(model)
    Text(words.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink)
    Text(words.goodFor, fontSize = 13.sp, color = InkSecondary, modifier = Modifier.padding(top = 2.dp))
    Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("In use", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Success)
        Spacer(Modifier.weight(1f))
        PhonePill(
            label = if (p.part == SetupPart.SPEAKERS) "Details" else "Change or add another",
            description = "${if (p.part == SetupPart.SPEAKERS) "Details" else "Change or add another"} for ${p.part.title}",
            onClick = { onChoose(p.part) },
            primary = false
        )
    }
}

@Composable
private fun DownloadingBody(
    p: PartStatus,
    downloadingIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onPause: (String) -> Unit,
    onCancel: (String) -> Unit
) {
    val model = p.part.choices().firstOrNull { it.id in downloadingIds } ?: p.suggested ?: p.models.lastOrNull() ?: return
    val name = ModelWords.of(model).name
    Text("$name · ${(p.progress * 100).toInt()}%", fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Ink)
    LinearProgressIndicator(
        progress = { p.progress.coerceAtLeast(0.02f) },
        color = Accent,
        trackColor = SurfaceTrack,
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    )
    Text("Keeps going if you leave or close the app.", fontSize = 12.sp, color = InkMuted, modifier = Modifier.padding(top = 8.dp))
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PhonePill("Pause", "Pause $name", onClick = { onPause(model.id) }, primary = false)
        PhonePill("Cancel", "Cancel $name", onClick = { onCancel(model.id) }, primary = false)
    }
}

@Composable
private fun NeededBody(
    p: PartStatus,
    languageName: String,
    language: String?,
    ramMb: Int,
    installedIds: Set<String>,
    downloadingIds: Set<String>,
    onChoose: (SetupPart) -> Unit,
    onGet: (SetupPart) -> Unit,
    onGetModel: (String) -> Unit,
    onUse: (String) -> Unit
) {
    if (p.failed) {
        Text("Download stopped. Tap Get to try again.", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Danger)
    }
    Text(
        p.part.without,
        fontSize = 13.sp, lineHeight = 18.sp, color = Ink,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Warning.copy(alpha = 0.10f)).padding(12.dp)
    )
    p.suggested?.let { suggested ->
        val words = ModelWords.of(suggested)
        Column(Modifier.fillMaxWidth().padding(top = 12.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceSunk).padding(14.dp)) {
            Text("SUGGESTED FOR THIS PHONE", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = InkMuted, letterSpacing = 0.8.sp)
            Text(words.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.padding(top = 6.dp))
            Text(words.goodFor, fontSize = 13.sp, color = InkSecondary, modifier = Modifier.padding(top = 2.dp))
            PhonePill(
                label = "Get · ${SetupGuide.formatBytes(p.remainingBytes)}",
                description = "Get ${p.part.title}",
                onClick = { onGet(p.part) },
                primary = true,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
            )
        }
    }
    if (p.languageMismatch) {
        p.notForLanguage.forEach { heard ->
            val words = ModelWords.of(heard)
            Text(
                "On this phone · ${words.name} · hears ${words.goodFor}",
                fontSize = 13.sp, color = InkSecondary, modifier = Modifier.padding(top = 12.dp)
            )
        }
        Text("For $languageName, any of these works:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Ink, modifier = Modifier.padding(top = 12.dp))
        p.part.choices().filter { AsrModelResolver.fit(it.id, language) != AsrModelResolver.Fit.NONE }.forEach { model ->
            ModelLine(
                model = model,
                installed = model.id in installedIds,
                onGet = { onGetModel(model.id) },
                onUse = { onUse(model.id) }
            )
        }
    }
    if (p.part.choices().size > 1) {
        TextButton(
            onClick = { onChoose(p.part) },
            modifier = Modifier.heightIn(min = MMSize.minTouch).semantics { contentDescription = "Or choose another for ${p.part.title}" }
        ) {
            Text("Or choose another · ${p.part.choices().size} to pick from", fontSize = 14.sp, color = Accent)
        }
    }
}

@Composable
private fun ModelLine(model: AiModelInfo, installed: Boolean, onGet: () -> Unit, onUse: () -> Unit) {
    val words = ModelWords.of(model)
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(words.name, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = Ink)
            Text(SetupGuide.formatBytes(model.sizeBytes), fontSize = 12.sp, color = InkMuted)
        }
        if (installed) {
            PhonePill("Use this", "Use ${words.name}", onClick = onUse, primary = true)
        } else {
            PhonePill("Get · ${SetupGuide.formatBytes(model.sizeBytes)}", "Get ${words.name}", onClick = onGet, primary = false)
        }
    }
}

@Composable
private fun AllSetPanel(modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Success.copy(alpha = 0.10f)).padding(16.dp)) {
        Text("All set", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Success)
        Text("Everything runs on this phone, even in airplane mode.", fontSize = 13.sp, color = InkSecondary, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun GetMissing(
    state: SetupState,
    wifiOnly: Boolean,
    onGetMissing: () -> Unit,
    onWifiOnly: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        PhonePill(
            label = "Get what's missing · ${SetupGuide.formatBytes(state.remainingBytes)}",
            description = "Get what's missing",
            onClick = onGetMissing,
            primary = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Wi-Fi only", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Ink)
                Text("Waits for Wi-Fi before downloading", fontSize = 12.sp, color = InkMuted)
            }
            Switch(
                checked = wifiOnly,
                onCheckedChange = onWifiOnly,
                modifier = Modifier.semantics { contentDescription = "Wi-Fi only" }
            )
        }
    }
}

@Composable
private fun OnThisPhone(
    state: SetupState,
    installedIds: Set<String>,
    freeStorage: String,
    onAskRemove: (AiModelInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val installed = ModelCatalog.entries.filter { it.id in installedIds }
    Column(modifier.fillMaxWidth()) {
        Text(
            "ON THIS PHONE", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = InkMuted, letterSpacing = 0.8.sp,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        if (installed.isEmpty()) {
            Text("Nothing downloaded yet.", fontSize = 13.sp, color = InkSecondary)
        }
        installed.forEach { model ->
            val words = ModelWords.of(model)
            val job = SetupPart.of(model)?.title
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(words.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Ink)
                    Text(
                        listOfNotNull(job, SetupGuide.formatBytes(model.sizeBytes)).joinToString(" · "),
                        fontSize = 12.sp, color = InkMuted
                    )
                }
                PhonePill("Remove", "Remove ${words.name}", onClick = { onAskRemove(model) }, primary = false)
            }
        }
        val using = state.parts.mapNotNull { it.inUse }.joinToString(", ") { ModelWords.of(it).name }
        Text(
            "Using ${using.ifBlank { "nothing yet" }} · $freeStorage free",
            fontSize = 12.sp, color = InkMuted, modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun InternetCard(state: SetupState, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val label = if (state.internetReady) "Manage in Settings" else "Set up in Settings"
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(SurfaceSunk).padding(16.dp)) {
        Text(
            if (state.internetReady) "Internet mode is on" else "Or use Internet mode",
            fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink
        )
        Text(
            stringResource(R.string.setup_internet_mode_line),
            fontSize = 13.sp, lineHeight = 18.sp, color = InkSecondary, modifier = Modifier.padding(top = 6.dp)
        )
        PhonePill(label = label, description = label, onClick = onOpen, primary = false, modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun ForTheCurious(deviceLines: List<String>, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = MMSize.minTouch)
                .clickable(role = Role.Button, onClick = { open = !open })
                .semantics { contentDescription = if (open) "Hide the details" else "For the curious: show the details" },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("For the curious", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Spacer(Modifier.weight(1f))
            Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = InkMuted)
        }
        if (open) {
            deviceLines.forEach { Text(it, fontSize = 13.sp, color = InkSecondary, modifier = Modifier.padding(top = 4.dp)) }
            Text(
                "Hearing also uses a tiny silence detector, so it only listens to speech.",
                fontSize = 13.sp, color = InkSecondary, modifier = Modifier.padding(top = 8.dp)
            )
            Text("Full model names", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = InkMuted, modifier = Modifier.padding(top = 10.dp))
            ModelCatalog.entries.forEach { m ->
                Text(m.name, fontSize = 12.sp, color = InkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** A pill-shaped button: Ink when [primary], an outline otherwise. Never shorter than 44dp. */
@Composable
internal fun PhonePill(
    label: String,
    description: String,
    onClick: () -> Unit,
    primary: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val fg = if (primary) OnInk else Ink
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(50),
        color = if (primary) Ink else SurfaceBase,
        contentColor = fg,
        border = if (primary) null else BorderStroke(1.dp, Line),
        modifier = modifier.heightIn(min = 44.dp).semantics { contentDescription = description }
    ) {
        Box(Modifier.heightIn(min = 44.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = fg)
        }
    }
}
