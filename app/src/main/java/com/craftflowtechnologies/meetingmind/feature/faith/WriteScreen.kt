package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import com.craftflowtechnologies.meetingmind.core.model.NoteBlock
import com.craftflowtechnologies.meetingmind.core.model.RecordingType
import com.craftflowtechnologies.meetingmind.core.model.Workflows
import com.craftflowtechnologies.meetingmind.core.notes.RichText
import com.craftflowtechnologies.meetingmind.core.prayer.PrayerCare
import com.craftflowtechnologies.meetingmind.core.repository.NoteRepository
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.OakScene
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/** What can be written under the oak: the app's own templates, so a page is an ordinary note. */
enum class WriteKind(val type: RecordingType, val title: String, val line: String) {
    TESTIMONY(RecordingType.TESTIMONY, "Testimony", "What God did, while you still remember it"),
    REQUEST(RecordingType.PRAYER_REQUEST, "Prayer request", "Someone or something to keep praying for"),
    BLESSING(RecordingType.GRATITUDE, "Count blessings", "Something small counts too"),
    PRAYER(RecordingType.PRAYER, "A prayer", "In your own words, kept"),
    REFLECTION(RecordingType.REFLECTION, "Reflection", "What you’re turning over"),
    DEVOTIONAL(RecordingType.DEVOTIONAL, "My own devotional", "Scripture, and what you do with it")
}

/** The template's blocks with what was written filled in; a part left empty is left out. */
internal fun writtenBlocks(type: RecordingType, noteId: String, answers: List<String>): List<NoteBlock> {
    val sections = Workflows.template(type).sections
    val byKey = sections.mapIndexed { i, s -> s.key to answers.getOrNull(i).orEmpty().trim() }.toMap()
    return Workflows.startingBlocks(type, noteId, forRecording = false)
        .filter { !byKey[it.sectionKey].isNullOrBlank() }
        .map { b -> if (b.type == com.craftflowtechnologies.meetingmind.core.model.NoteBlockType.HEADING_2) b else b.copy(content = RichText.plain(byKey.getValue(b.sectionKey!!)), isUserEdited = true) }
}

/** The note's name: the first thing they wrote, cut short. */
internal fun writtenTitle(kind: WriteKind, answers: List<String>): String =
    answers.firstOrNull { it.isNotBlank() }?.trim()?.lineSequence()?.first()?.let { if (it.length > 48) it.take(47).trimEnd() + "…" else it } ?: kind.title

/**
 * A page under the oak. One part at a time, each of them free to skip; "Keep it" saves an ordinary
 * note where it belongs (a request on the prayer list, a testimony on the wall).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WriteScreen(
    blessings: Int,
    save: suspend (WriteKind, List<String>) -> String,
    onOpenNote: (String) -> Unit,
    onPrayerList: () -> Unit,
    onWall: () -> Unit,
    onCard: (String) -> Unit,
    onBack: () -> Unit,
    startKind: WriteKind? = null,
    onLookBack: () -> Unit = {}
) {
    var kind by rememberSaveable { mutableStateOf(startKind) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    var answers by rememberSaveable { mutableStateOf(listOf<String>()) }
    var saved by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var kept by rememberSaveable { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    fun leave() { kind = null; at = 0; answers = emptyList(); saved = null; saving = false }
    BackHandler(enabled = kind != null) { leave() }
    val k = kind
    val scene = remember(blessings, kept, k) { OakScene(blessings + kept, k?.title ?: "Write it down") }
    SceneAndSheet(scene, k?.title ?: "Write", { if (k == null) onBack() else leave() }, sheetKey = "${k}_${at}_$saved") {
        val c = MM.colors
        if (k == null) {
            WriteKind.entries.forEach { w ->
                Column(Modifier.fillMaxWidth().clip(MM.radius.sheet).background(c.surfaceRaised).clickable(role = Role.Button) { kind = w; answers = List(Workflows.template(w.type).sections.size) { "" } }
                    .heightIn(min = MM.space.xxl * 1.5f).padding(MM.space.m).testTag("write_${w.name.lowercase()}")) {
                    Text(w.title, style = MM.type.bodyStrong, color = c.ink)
                    Text(w.line, style = MM.type.caption, color = c.inkSecondary)
                }
            }
            SecondaryButton("Look back", onLookBack, Modifier.fillMaxWidth())
            return@SceneAndSheet
        }
        val sections = Workflows.template(k.type).sections
        val text = answers.filter { it.isNotBlank() }.joinToString("\n")
        if (saved != null) {
            Text(
                when (k) {
                    WriteKind.TESTIMONY -> "Kept on the Wall of Remembrance."
                    WriteKind.REQUEST -> "It’s on your prayer list."
                    WriteKind.BLESSING -> "Hung in the oak."
                    else -> "Kept in your notes."
                }, style = MM.type.title, color = c.ink
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
                when (k) {
                    WriteKind.TESTIMONY -> PrimaryButton("See the wall", onWall)
                    WriteKind.REQUEST -> PrimaryButton("See the list", onPrayerList)
                    else -> Unit
                }
                SecondaryButton("Open the note", { saved?.let(onOpenNote) })
                SecondaryButton("Make a card", { onCard(text) })
                SecondaryButton("Write another", ::leave)
            }
            return@SceneAndSheet
        }
        val i = at.coerceIn(0, sections.lastIndex)
        val section = sections[i]
        if (sections.size > 1) Text("${i + 1} of ${sections.size}. Skip any you like.", style = MM.type.caption, color = c.inkMuted)
        OutlinedTextField(
            answers.getOrElse(i) { "" }, { v -> answers = answers.toMutableList().also { it[i] = v.take(2000) } },
            label = { Text(section.title) }, placeholder = section.hint?.let { h -> { Text(h) } }, minLines = 3,
            textStyle = MM.type.body.copy(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic), modifier = Modifier.fillMaxWidth().testTag("write_field")
        )
        if (PrayerCare.needsHelp(text)) Text(PrayerCare.MESSAGE.substringAfter("matter. "), style = MM.type.secondary, color = c.ink)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            if (i < sections.lastIndex) PrimaryButton("Next", { at = i + 1 })
            if (text.isNotBlank()) {
                val keep = { if (!saving) { saving = true; scope.launch { saved = save(k, answers); if (k == WriteKind.BLESSING) kept++; saving = false } }; Unit }
                if (i < sections.lastIndex) SecondaryButton("Keep it", keep) else PrimaryButton("Keep it", keep)
            }
            if (i > 0) SecondaryButton("Back a part", { at = i - 1 })
        }
    }
}

/** Saves a written page as a note of its kind. */
internal suspend fun saveWritten(notes: NoteRepository, kind: WriteKind, answers: List<String>): String {
    val note = notes.createNote(workflow = kind.type, title = writtenTitle(kind, answers), useTemplate = false)
    notes.saveBlocks(note.id, writtenBlocks(kind.type, note.id, answers))
    return note.id
}
