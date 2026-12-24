package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.craftflowtechnologies.meetingmind.core.scripture.PassageResult
import com.craftflowtechnologies.meetingmind.core.scripture.ScriptureReference
import com.craftflowtechnologies.meetingmind.core.ui.mm.PrimaryButton
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.ui.theme.MM

internal fun verseWords(text: String): List<String> = text.split(Regex("\\s+")).filter { it.isNotBlank() }

/** Covers up to [n] more words, longest first, so what is left is the small joining words. */
internal fun coverMore(words: List<String>, covered: Set<Int>, n: Int): Set<Int> =
    covered + words.indices.filter { it !in covered }.sortedByDescending { words[it].length }.take(n)

/**
 * The verse of the day on a board: tap a word to cover it, say the line, tap to see. Nothing is
 * scored or remembered; it is a way to keep a verse, not a test.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VerseBoardScreen(verse: VerseOfTheDay?, onRead: (ScriptureReference) -> Unit, onPray: () -> Unit, onBack: () -> Unit) {
    val c = MM.colors
    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(MM.space.l).testTag("verse_board"),
        verticalArrangement = Arrangement.spacedBy(MM.space.l)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = c.inkSecondary) }
            Text("Verse of the day", style = MM.type.title, color = c.ink, modifier = Modifier.semantics { heading() })
        }
        val passage = (verse?.passage as? PassageResult.Found)?.passage
        if (verse == null || passage == null) {
            Text(
                when (val r = verse?.passage) { is PassageResult.Unavailable -> r.message; else -> "Getting today’s verse." },
                style = MM.type.body, color = c.inkSecondary
            )
            verse?.let { PrimaryButton("Open it in the Bible", { onRead(it.reference) }) }
            return@Column
        }
        val words = verseWords(passage.text)
        var covered by rememberSaveable(verse.reference.display()) { mutableStateOf(emptyList<Int>()) }
        Text("Tap a word to cover it. Say the line, then tap to see.", style = MM.type.secondary, color = c.inkSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            words.forEachIndexed { i, word ->
                val hidden = i in covered
                Text(
                    word, style = MM.type.title, color = if (hidden) Color.Transparent else c.ink,
                    modifier = Modifier.clip(MM.radius.sheet).background(if (hidden) c.accentWash else c.surface)
                        .clickable(role = Role.Button) { covered = if (hidden) covered - i else covered + i }
                        .padding(horizontal = MM.space.s, vertical = MM.space.xs).testTag("verse_word_$i")
                        .then(if (hidden) Modifier.semantics { contentDescription = "Covered word. Tap to show." } else Modifier)
                )
            }
        }
        Text("${verse.reference.display()} · ${passage.attribution}", style = MM.type.caption, color = c.inkMuted)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MM.space.s), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
            if (covered.size < words.size) PrimaryButton("Cover some", { covered = coverMore(words, covered.toSet(), maxOf(1, words.size / 4)).toList() })
            if (covered.isNotEmpty()) SecondaryButton("Show all", { covered = emptyList() })
            SecondaryButton("Read the chapter", { onRead(verse.reference) })
            SecondaryButton("Pray", onPray)
        }
    }
}
