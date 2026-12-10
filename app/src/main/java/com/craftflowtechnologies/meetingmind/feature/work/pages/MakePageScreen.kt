package com.craftflowtechnologies.meetingmind.feature.work.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.ai.synthesis.DeepSynthesisWorkspace
import com.craftflowtechnologies.meetingmind.core.work.pages.PageAudience
import com.craftflowtechnologies.meetingmind.core.work.pages.PageGate
import com.craftflowtechnologies.meetingmind.core.work.pages.ProjectPage
import com.craftflowtechnologies.meetingmind.feature.work.WorkSectionTitle
import com.craftflowtechnologies.meetingmind.ui.theme.SurfaceBase
import com.craftflowtechnologies.meetingmind.feature.work.WorkViewModel
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/**
 * "Make a page": asks only who it is for, then composes it and opens it. A free project gets one page;
 * more need Pro (DEEP_SYNTHESIS), and the cloud model writes the words only for Pro.
 */
@Composable
fun MakePageScreen(
    projectId: String,
    viewModel: WorkViewModel,
    onNavigateBack: () -> Unit,
    onOpenPage: (ProjectPage) -> Unit,
    onOpenPaywall: () -> Unit
) {
    val context = LocalContext.current
    val services = viewModel.pages
    val fullAccess = DeepSynthesisWorkspace.hasPaidAccess(context)
    val existing by produceState<Int?>(null, projectId) { value = services.repository.count(projectId) }
    var composing by remember { mutableStateOf<PageAudience?>(null) }
    // The page asked for in words; null when the person only picked who it is for.
    var asked by remember { mutableStateOf<String?>(null) }
    var words by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val locked = existing != null && !PageGate.mayCreate(existing ?: 0, fullAccess)

    LaunchedEffect(composing) {
        val audience = composing ?: return@LaunchedEffect
        error = null
        val composed = services.composer.compose(projectId, audience, PageGate.mayComposeWithAi(existing ?: 0, fullAccess), request = asked)
        if (composed == null) {
            error = "This project is no longer here."
            composing = null
        } else {
            PageComposeNotes.put(composed.page.id, composed.why)
            onOpenPage(services.repository.save(composed.page))
        }
    }

    Scaffold(containerColor = SurfaceBase) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).testTag("make_page")) {
            Row(
                Modifier.fillMaxWidth().statusBarsPadding().padding(start = MM.space.xs, end = MM.space.xs, top = MM.space.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onNavigateBack, enabled = composing == null) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = MM.colors.ink)
                }
                Text("Make a page", style = MM.type.bodyStrong, color = MM.colors.ink)
            }

            Column(Modifier.padding(horizontal = MM.space.l, vertical = MM.space.m)) {
                when {
                    existing == null -> Text("Opening…", style = MM.type.secondary, color = MM.colors.inkMuted)
                    locked -> LockedCard(onOpenPaywall)
                    composing != null -> Column(Modifier.fillMaxWidth().padding(top = MM.space.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MM.colors.accent)
                        Text(
                            PageAskCopy.WORKING,
                            style = MM.type.body,
                            color = MM.colors.inkSecondary,
                            modifier = Modifier.padding(top = MM.space.m)
                        )
                        Text(PageAskCopy.CHECKING, style = MM.type.caption, color = MM.colors.inkMuted, modifier = Modifier.padding(top = MM.space.xs))
                    }
                    else -> {
                        Text("Who is it for?", style = MM.type.heading, color = MM.colors.ink)
                        Text(
                            "I pick the parts and write the words. The numbers come from your data and stay live.",
                            style = MM.type.secondary,
                            color = MM.colors.inkSecondary,
                            modifier = Modifier.padding(top = MM.space.xs, bottom = MM.space.m)
                        )
                        PageAudience.entries.forEach { a ->
                            AudienceRow(a) { asked = null; composing = a }
                        }
                        Text("Or say what you want", style = MM.type.bodyStrong, color = MM.colors.ink, modifier = Modifier.padding(top = MM.space.m, bottom = MM.space.s))
                        PageAskField(
                            text = words, onText = { words = it }, hint = PageAskCopy.MAKE_HINT, busy = false,
                            onSend = {
                                val request = com.craftflowtechnologies.meetingmind.core.work.pages.PageWords.clean(words)
                                asked = request
                                composing = com.craftflowtechnologies.meetingmind.core.work.pages.PageWords.audienceOf(request)
                            }
                        )
                    }
                }
                error?.let { Text(it, style = MM.type.secondary, color = MM.colors.danger, modifier = Modifier.padding(top = MM.space.m)) }
            }
        }
    }
}

@Composable
private fun AudienceRow(audience: PageAudience, onPick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .padding(bottom = MM.space.s)
            .background(MM.colors.surfaceRaised, RoundedCornerShape(16.dp))
            .clickable(onClick = onPick)
            .padding(MM.space.m)
            .testTag("audience_${audience.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(audience.label, style = MM.type.bodyStrong, color = MM.colors.ink)
            Text(
                audience.promptWords.replaceFirstChar { it.uppercase() },
                style = MM.type.secondary,
                color = MM.colors.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(Icons.Filled.KeyboardArrowRight, null, tint = MM.colors.inkMuted)
    }
}

@Composable
private fun LockedCard(onOpenPaywall: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(MM.colors.surfaceRaised, RoundedCornerShape(16.dp))
            .padding(MM.space.m)
            .testTag("page_locked")
    ) {
        Text("This project has its page.", style = MM.type.bodyStrong, color = MM.colors.ink)
        Text(
            "One page per project is free. More pages, and words that refresh with the cloud model, are part of Pro.",
            style = MM.type.secondary,
            color = MM.colors.inkSecondary,
            modifier = Modifier.padding(top = MM.space.xs)
        )
        Button(
            onClick = onOpenPaywall,
            colors = ButtonDefaults.buttonColors(containerColor = MM.colors.ink, contentColor = MM.colors.onInk),
            modifier = Modifier.padding(top = MM.space.m)
        ) { Text("See plans", style = MM.type.bodyStrong) }
    }
}

/**
 * The Pages list on the project overview: each saved page, and "Make a page". Reads the saved pages
 * reactively, so a new page appears as soon as it is saved.
 */
internal fun LazyListScope.projectPagesItems(
    projectId: String,
    viewModel: WorkViewModel,
    onMakePage: () -> Unit,
    onOpenPage: (String) -> Unit
) {
    item(key = "ov-pages") {
        val pages by viewModel.pages.repository.observe(projectId).collectAsState(initial = emptyList())
        Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l).testTag("project_pages")) {
            WorkSectionTitle("Pages", top = MM.space.l)
            if (pages.isEmpty()) {
                Text(
                    "No pages yet. Make one for yourself, the team, a client or the board.",
                    style = MM.type.secondary,
                    color = MM.colors.inkSecondary,
                    modifier = Modifier.padding(vertical = MM.space.xs)
                )
            }
            pages.forEach { p ->
                Row(
                    Modifier.fillMaxWidth()
                        .padding(vertical = MM.space.xs)
                        .clickable { onOpenPage(p.id) }
                        .testTag("page_row_${p.id}"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(p.title, style = MM.type.body, color = MM.colors.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("For ${p.purpose.label.lowercase()}", style = MM.type.caption, color = MM.colors.inkMuted)
                    }
                    Icon(Icons.Filled.KeyboardArrowRight, null, tint = MM.colors.inkMuted)
                }
            }
            TextButton(onClick = onMakePage, modifier = Modifier.testTag("make_page_entry")) {
                Text("Make a page", style = MM.type.bodyStrong, color = MM.colors.accent)
            }
        }
    }
}
