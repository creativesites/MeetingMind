package com.craftflowtechnologies.meetingmind.feature.work

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import com.craftflowtechnologies.meetingmind.core.agent.ZuriDeed
import com.craftflowtechnologies.meetingmind.core.agent.ZuriRecord
import com.craftflowtechnologies.meetingmind.core.agent.ZuriUndo
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import kotlinx.coroutines.launch

/** When the person last looked at each project, so the record can say what is new since then. */
interface ZuriSeenStore {
    fun lastSeen(projectId: String): Long
    fun markSeen(projectId: String, at: Long)
}

class PrefsZuriSeenStore(context: Context) : ZuriSeenStore {
    private val prefs = context.applicationContext.getSharedPreferences("zuri_seen", Context.MODE_PRIVATE)
    override fun lastSeen(projectId: String): Long = prefs.getLong(projectId, 0L)
    override fun markSeen(projectId: String, at: Long) = prefs.edit().putLong(projectId, at).apply()
}

/** What the "What Zuri did" block shows. Pure, so it is checked without a screen. */
object ZuriDidRows {
    const val WINDOW_DAYS = 14L
    const val SHORT = 3
    private const val DAY_MS = 24L * 60 * 60 * 1000

    fun windowStart(now: Long): Long = now - WINDOW_DAYS * DAY_MS

    /** The line above the list: what is new since the last visit, or nothing on a first visit. */
    fun headline(deeds: List<ZuriDeed>, lastSeen: Long): String? =
        if (lastSeen <= 0L) null else ZuriRecord.headline(deeds.filter { it.at > lastSeen })

    /** New things first, then the rest, each newest first. */
    fun ordered(deeds: List<ZuriDeed>): List<ZuriDeed> = deeds.sortedByDescending { it.at }

    fun shown(deeds: List<ZuriDeed>, all: Boolean): List<ZuriDeed> = ordered(deeds).let { if (all) it else it.take(SHORT) }

    fun moreLabel(deeds: List<ZuriDeed>): String? = (deeds.size - SHORT).takeIf { it > 0 }?.let { "Show $it more" }

    /** "From: Pasted text · 2 hours ago", in words the person would use. */
    fun meta(deed: ZuriDeed, now: Long): String {
        val whenLabel = relativeTimeLabel(deed.at, now)
        val from = deed.source?.takeIf { it.isNotBlank() }
        return listOfNotNull(from, whenLabel, "Put back".takeIf { deed.undone }).joinToString(" · ")
    }
}

/**
 * "What Zuri did" on a project: every change Zuri made here in the last two weeks, in plain
 * sentences, with Undo while the app still holds the batch. Shown only when there is something.
 */
internal fun LazyListScope.zuriDidItems(projectId: String, changeKey: Any?) {
    item(key = "ov-zuri-did") { ZuriDidBlock(projectId, changeKey) }
}

@Composable
private fun ZuriDidBlock(projectId: String, changeKey: Any?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val seen = remember { PrefsZuriSeenStore(context) }
    val lastSeen = remember(projectId) { seen.lastSeen(projectId) }
    var tick by remember { mutableIntStateOf(0) }
    var all by remember { mutableStateOf(false) }
    val now = remember(changeKey, tick) { System.currentTimeMillis() }
    val deeds by produceState<List<ZuriDeed>>(emptyList(), projectId, changeKey, tick) {
        value = runCatching {
            ZuriRecord.since(MeetMindDatabase.getInstance(context), ZuriDidRows.windowStart(System.currentTimeMillis()), projectId, limit = 30)
        }.getOrDefault(emptyList())
    }
    DisposableEffect(projectId) {
        onDispose { seen.markSeen(projectId, System.currentTimeMillis()) }
    }
    if (deeds.isEmpty()) return

    Column(Modifier.fillMaxWidth().testTag("zuri_did")) {
        WorkSectionTitle("What Zuri did", top = MM.space.l)
        Column(Modifier.fillMaxWidth().padding(horizontal = MM.space.l)) {
            ZuriDidRows.headline(deeds, lastSeen)?.let {
                Text(it, style = MM.type.secondary, color = MM.colors.accent, modifier = Modifier.padding(bottom = MM.space.xs).testTag("zuri_did_headline"))
            }
            ZuriDidRows.shown(deeds, all).forEach { deed ->
                Row(Modifier.fillMaxWidth().padding(vertical = MM.space.xs).testTag("zuri_deed"), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            deed.what,
                            style = MM.type.body,
                            color = if (deed.undone) MM.colors.inkMuted else MM.colors.ink,
                            textDecoration = if (deed.undone) TextDecoration.LineThrough else null,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(ZuriDidRows.meta(deed, now), style = MM.type.caption, color = MM.colors.inkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (!deed.undone && ZuriUndo.canUndo(deed.changeId)) {
                        TextButton(
                            onClick = { scope.launch { ZuriUndo.undo(deed.changeId); tick++ } },
                            modifier = Modifier.testTag("zuri_deed_undo")
                        ) { Text("Undo", style = MM.type.bodyStrong, color = MM.colors.accent) }
                    }
                }
            }
            if (!all) ZuriDidRows.moreLabel(deeds)?.let { label ->
                Text(
                    label,
                    style = MM.type.bodyStrong,
                    color = MM.colors.accent,
                    modifier = Modifier.clickable { all = true }.padding(vertical = MM.space.s).testTag("zuri_did_more")
                )
            }
        }
    }
}
