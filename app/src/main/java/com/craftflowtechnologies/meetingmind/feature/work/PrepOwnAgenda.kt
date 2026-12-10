package com.craftflowtechnologies.meetingmind.feature.work

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveCard
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveLabel
import com.craftflowtechnologies.meetingmind.feature.work.alive.AlivePrimaryButton
import com.craftflowtechnologies.meetingmind.feature.work.alive.AliveSecondaryButton
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/**
 * The person's own agenda for a meeting, a project or a person: what they typed or pasted on
 * Prepare. It is theirs. Zuri reads it when they ask to be prepared or grilled, and never edits it.
 */
interface PrepAgendaStore {
    fun read(key: String): String
    fun write(key: String, text: String)
}

class PrefsPrepAgendaStore(context: Context) : PrepAgendaStore {
    private val prefs = context.applicationContext.getSharedPreferences("prep_agenda", Context.MODE_PRIVATE)
    override fun read(key: String): String = prefs.getString(key, "").orEmpty()
    override fun write(key: String, text: String) {
        if (text.isBlank()) prefs.edit().remove(key).apply() else prefs.edit().putString(key, text).apply()
    }
}

/** What Prepare asks Zuri, and where an agenda is kept. Pure, so it is checked without a screen. */
object PrepAsk {
    const val MAX_AGENDA = 6_000
    const val HINT = "Type or paste the agenda and anything you want covered. Zuri uses it with your notes."

    /** One agenda per calendar event, project or person. */
    fun key(target: PrepTarget): String = when (target) {
        is PrepTarget.Event -> "event:${target.event.key}"
        is PrepTarget.Entity -> "${target.type.name.lowercase()}:${target.id}"
    }

    /**
     * "Grill me": Zuri plays the other side of the table, one question at a time, from the
     * person's agenda and what the record holds. Typed by default; the mic is on the sheet.
     */
    fun grill(headline: String, agenda: String): String = listOf(
        "Grill me for ${name(headline)}. Ask me one hard question at a time, the way the other side would, " +
            "and tell me where my answer is weak before you ask the next.",
        agendaBlock(agenda)
    ).filter { it.isNotBlank() }.joinToString("\n\n")

    /** "Prepare me": the brief, built from the agenda and the record. */
    fun prepare(headline: String, agenda: String): String = listOf(
        "Prepare me for ${name(headline)}. What do I owe, what am I owed, what is still undecided, and what should I raise first?",
        agendaBlock(agenda)
    ).filter { it.isNotBlank() }.joinToString("\n\n")

    private fun name(headline: String): String = headline.trim().ifBlank { "my next meeting" }

    private fun agendaBlock(agenda: String): String {
        val text = agenda.trim().take(MAX_AGENDA)
        return if (text.isEmpty()) "" else "My agenda and notes for it:\n$text"
    }
}

/**
 * "Your agenda" on Prepare: a box for the person's own agenda and details, and the two things
 * Zuri does with it. Text first; the mic is one tap away once Zuri is open.
 */
@Composable
internal fun OwnAgendaCard(
    text: String,
    onText: (String) -> Unit,
    onGrill: () -> Unit,
    onPrepare: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    AliveCard(modifier.testTag("prep_own_agenda"), contentPadding = PaddingValues(16.dp)) {
        AliveLabel("Your agenda", trailing = "yours · Zuri never edits it")
        BasicTextField(
            value = text,
            onValueChange = { onText(it.take(PrepAsk.MAX_AGENDA)) },
            textStyle = MM.type.body.copy(color = c.ink),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().padding(top = MM.space.s).heightIn(min = 72.dp).testTag("prep_own_agenda_field"),
            decorationBox = { inner ->
                if (text.isEmpty()) Text(PrepAsk.HINT, style = MM.type.body, color = c.inkMuted)
                inner()
            }
        )
        Row(Modifier.padding(top = MM.space.m), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
            AlivePrimaryButton("Grill me", onGrill, modifier = Modifier.testTag("prep_grill"))
            AliveSecondaryButton("Prepare me", onPrepare, modifier = Modifier.testTag("prep_prepare_me"))
        }
    }
}

/**
 * The slot Prepare shows under its hero: the agenda box, kept per meeting, project or person, and
 * Zuri opened with the ask. In a project it is that project's conversation; otherwise Work's.
 */
@Composable
internal fun OwnAgendaSlot(target: PrepTarget, headline: String, projectId: String?, onOpenNote: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = androidx.compose.runtime.remember { PrefsPrepAgendaStore(context) }
    val key = PrepAsk.key(target)
    val text = androidx.compose.runtime.remember(key) { androidx.compose.runtime.mutableStateOf(store.read(key)) }
    val ask = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<String?>(null) }
    OwnAgendaCard(
        text = text.value,
        onText = { text.value = it; store.write(key, it) },
        onGrill = { ask.value = PrepAsk.grill(headline, text.value) },
        onPrepare = { ask.value = PrepAsk.prepare(headline, text.value) },
        modifier = modifier
    )
    ask.value?.let { message ->
        val zuri = androidx.lifecycle.viewmodel.compose.viewModel<com.craftflowtechnologies.meetingmind.feature.assistant.WorkZuriViewModel>()
        val session = androidx.compose.runtime.remember(projectId) { projectId?.let(zuri::forProject) ?: zuri.work }
        androidx.compose.runtime.LaunchedEffect(message) { session.send(message) }
        com.craftflowtechnologies.meetingmind.feature.assistant.AssistantSheet(
            session = session, onOpenNote = onOpenNote, onOpenTasks = {}, onDismiss = { ask.value = null }
        )
    }
}
