package com.craftflowtechnologies.meetingmind.feature.personal.seeds

import com.craftflowtechnologies.meetingmind.feature.world.ui.SeedWorld
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalField
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalIconAction
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalLabel
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalPill
import com.craftflowtechnologies.meetingmind.feature.personal.journal.JournalTopBar
import com.craftflowtechnologies.meetingmind.feature.personal.journal.PillKind
import com.craftflowtechnologies.meetingmind.feature.personal.journal.VoiceRecUi
import com.craftflowtechnologies.meetingmind.feature.personal.journal.clipClock
import com.craftflowtechnologies.meetingmind.ui.theme.CaveatFamily
import com.craftflowtechnologies.meetingmind.ui.theme.FrauncesFamily
import com.craftflowtechnologies.meetingmind.ui.theme.InterFamily
import com.craftflowtechnologies.meetingmind.ui.theme.JournalColors
import com.craftflowtechnologies.meetingmind.ui.theme.JournalUi
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The journal's paper look, with the seed packet's green for actions. */
internal fun seedUi(dark: Boolean): JournalUi = JournalColors.ui(dark).let { c ->
    if (dark) c.copy(accent = JournalColors.SeedWash, onAccent = JournalColors.SeedGreen, accentSoft = JournalColors.SeedWash.copy(alpha = 0.16f))
    else c.copy(accent = JournalColors.SeedGreen, onAccent = JournalColors.Polaroid, accentSoft = JournalColors.SeedWash)
}

private val ShortDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
private val DayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private fun day(millis: Long, f: DateTimeFormatter) = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().format(f)

// ---------------------------------------------------------------- plant a seed

/**
 * Plant a seed: a name, the details, a photo, a link or a voice note, what kind of seed, tags and
 * when to check on it. The host owns the photo picker and the recorder.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlantSeedScreen(
    knownTags: List<String>,
    /** The chosen photo (a content Uri or a file), shown as a thumbnail. */
    photo: Any?,
    voice: VoiceRecUi,
    voiceKept: Long?,
    dark: Boolean,
    onBack: () -> Unit,
    onPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onVoice: () -> Unit,
    onStopVoice: (keep: Boolean) -> Unit,
    onClearVoice: () -> Unit,
    onPlant: (SeedForm) -> Unit,
    modifier: Modifier = Modifier,
    startName: String = "",
    /** "Write out my voice notes": the voice note is written out once the seed is planted. */
    autoWrite: Boolean = true,
    onAutoWrite: (Boolean) -> Unit = {}
) {
    val c = seedUi(dark)
    var name by rememberSaveable { mutableStateOf(startName) }
    var details by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(SeedKind.IDEA) }
    var tags by rememberSaveable { mutableStateOf(listOf<String>()) }
    var tagText by rememberSaveable { mutableStateOf("") }
    var link by rememberSaveable { mutableStateOf<String?>(null) }
    var check by rememberSaveable { mutableStateOf(SeedCheck.TWO_WEEKS) }
    fun addTag() { tags = SeedKeys.cleanTags(tags + tagText); tagText = "" }
    Column(modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().testTag("seed_plant")) {
        JournalTopBar("Plant a seed", c, onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("An idea, a dream, something to try. Give it room.", color = c.inkSoft, fontFamily = CaveatFamily, fontSize = 20.sp)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.paper).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                JournalLabel("Name it", c)
                JournalField(name, { name = it.take(80) }, "Learn to make kenkey like Grandma", c, "seed_name")
                JournalLabel("The details", c)
                JournalField(details, { details = it.take(2_000) }, "What, why, who to ask, what you'll need…", c, "seed_details", minHeight = 120, singleLine = false)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallAction("Photo", Icons.Outlined.PhotoCamera, photo != null, c, "seed_add_photo", onPhoto)
                    SmallAction("Link", Icons.Outlined.Link, link != null, c, "seed_add_link") { link = link ?: "" }
                    SmallAction("Say it", Icons.Outlined.Mic, voice.recording || voiceKept != null, c, "seed_add_voice", onVoice)
                }
                photo?.let { p ->
                    Box {
                        AsyncImage(p, contentDescription = "The seed's photo", contentScale = ContentScale.Crop, modifier = Modifier.size(96.dp).clip(RoundedCornerShape(10.dp)).background(c.chip))
                        RemoveDot(c, "Remove the photo", Modifier.align(Alignment.TopEnd), onClearPhoto)
                    }
                }
                link?.let { l -> JournalField(l, { link = it.take(300) }, "Paste a link", c, "seed_link") }
                if (voice.recording || voice.denied) VoiceStrip(voice, c, onStopVoice)
                voiceKept?.let { ms ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Mic, contentDescription = null, tint = c.accent, modifier = Modifier.size(18.dp))
                        Text("Voice note, ${clipClock(ms)}", color = c.paperInk, fontFamily = InterFamily, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = onClearVoice, modifier = Modifier.size(40.dp)) { Icon(Icons.Outlined.Close, contentDescription = "Remove the voice note", tint = c.paperInkSoft) }
                    }
                }
                if (voice.recording || voiceKept != null) AutoWriteRow(autoWrite, c, onAutoWrite)
            }
            JournalLabel("What kind of seed", c)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SeedKind.entries.forEach { k -> Choice(k.label, k == kind, c, "seed_kind_${k.name.lowercase()}") { kind = k } }
            }
            JournalLabel("Tags", c)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.forEach { t -> Choice("#$t", true, c, "seed_tag_$t") { tags = tags - t } }
                knownTags.filter { k -> tags.none { it.equals(k, true) } }.take(6).forEach { t -> Choice("#$t", false, c, "seed_suggest_$t") { tags = SeedKeys.cleanTags(tags + t) } }
            }
            if (tags.size < SeedKeys.MAX_TAGS) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.weight(1f)) { JournalField(tagText, { tagText = it.take(SeedKeys.MAX_TAG) }, "Add a tag (family, food)", c.copy(paperInk = c.ink, paperInkSoft = c.inkSoft, paperRule = c.line), "seed_tag_field") }
                IconButton(onClick = ::addTag, enabled = tagText.isNotBlank(), modifier = Modifier.size(48.dp).testTag("seed_tag_add")) {
                    Icon(Icons.Outlined.Add, contentDescription = "Add the tag", tint = if (tagText.isNotBlank()) c.accent else c.line)
                }
            }
            JournalLabel("Check on it", c)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SeedCheck.entries.forEach { k -> Choice(k.label, k == check, c, "seed_check_${k.name.lowercase()}") { check = k } }
            }
            Spacer(Modifier.height(8.dp))
        }
        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
            JournalPill("Plant it", c, "seed_plant_it", PillKind.GOLD, Icons.Outlined.Spa, enabled = (name.isNotBlank() || voiceKept != null) && !voice.recording) {
                val finalTags = if (tagText.isNotBlank()) SeedKeys.cleanTags(tags + tagText) else tags
                // A seed said out loud with no name yet: Zuri names it from the words once they are written out.
                onPlant(SeedForm(name.ifBlank { SeedKeys.SPOKEN_TITLE }, details, kind, finalTags, link, check))
            }
        }
    }
}

@Composable
private fun SmallAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, on: Boolean, c: JournalUi, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.heightIn(min = 44.dp).clip(RoundedCornerShape(22.dp)).background(if (on) c.accentSoft else c.chip)
            .clickable(role = Role.Button, onClick = onClick).testTag(tag).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(icon, contentDescription = null, tint = c.accent.takeUnless { c.isDark } ?: c.ink, modifier = Modifier.size(18.dp))
        Text(label, color = c.ink, fontFamily = InterFamily, fontSize = 13.5.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Choice(label: String, on: Boolean, c: JournalUi, tag: String, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(if (on) c.accent else c.card)
            .then(if (on) Modifier else Modifier.border(1.dp, c.line, RoundedCornerShape(20.dp)))
            .selectable(selected = on, role = Role.Checkbox, onClick = onClick).testTag(tag).padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (on) c.onAccent else c.ink, fontFamily = InterFamily, fontSize = 13.5.sp) }
}

@Composable
private fun RemoveDot(c: JournalUi, label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(28.dp).clip(CircleShape).background(c.ink).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) { Icon(Icons.Outlined.Close, contentDescription = null, tint = c.desk, modifier = Modifier.size(16.dp)) }
}

@Composable
private fun VoiceStrip(v: VoiceRecUi, c: JournalUi, onStop: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.accentSoft).padding(10.dp).testTag("seed_voice_strip"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (v.denied) {
            Text("The microphone is off for MeetingMind. Turn it on in Settings.", color = c.paperInk, fontFamily = InterFamily, fontSize = 13.sp, modifier = Modifier.weight(1f))
            IconButton(onClick = { onStop(false) }, modifier = Modifier.size(40.dp)) { Icon(Icons.Outlined.Close, contentDescription = "OK", tint = c.paperInk) }
            return@Row
        }
        Box(Modifier.size(10.dp).clip(CircleShape).background(JournalColors.Wax))
        Text(clipClock(v.elapsedMs), color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 18.sp, modifier = Modifier.weight(1f))
        JournalPill("Cancel", c.copy(ink = c.paperInk), "seed_voice_cancel", PillKind.QUIET) { onStop(false) }
        JournalPill("Keep", c, "seed_voice_keep", PillKind.ACCENT, Icons.Outlined.Stop) { onStop(true) }
    }
}

// ---------------------------------------------------------------- the seed, opened

/** A seed, opened: its packet, its details, the times it was watered, and what it can grow into. */
@Composable
fun SeedCardScreen(
    seed: SeedUi,
    dark: Boolean,
    voice: VoiceRecUi,
    playing: String?,
    onBack: () -> Unit,
    onWater: (String) -> Unit,
    onWaterPhoto: () -> Unit,
    onWaterVoice: () -> Unit,
    onStopVoice: (keep: Boolean) -> Unit,
    onPlay: (String) -> Unit,
    onGrow: () -> Unit,
    onTask: () -> Unit,
    onLetGo: () -> Unit,
    onOpenNote: () -> Unit,
    modifier: Modifier = Modifier,
    /** Voice notes being written out, or that could not be, by path. */
    writing: Map<String, SeedWriteState> = emptyMap(),
    onWriteOut: (path: String, ms: Long?) -> Unit = { _, _ -> },
    onEditWords: (path: String, text: String) -> Unit = { _, _ -> }
) {
    val c = seedUi(dark)
    var note by rememberSaveable(seed.id) { mutableStateOf("") }
    var confirmGo by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    Column(modifier.fillMaxSize().background(c.desk).statusBarsPadding().navigationBarsPadding().testTag("seed_card")) {
        JournalTopBar("Seed jar", c, onBack) { JournalIconAction(Icons.Outlined.EditNote, "Open in notes", c, "seed_open_note", onOpenNote) }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SeedWorld(seed)
            Packet(seed, c)
            if (seed.details.isNotBlank()) Text(seed.details, color = c.ink, fontFamily = FrauncesFamily, fontSize = 17.sp, lineHeight = 26.sp, modifier = Modifier.testTag("seed_details_text"))
            seed.d.link?.let { l ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.card).clickable(role = Role.Button) { runCatching { uri.openUri(if (l.startsWith("http")) l else "https://$l") } }
                        .padding(12.dp).testTag("seed_link_row"),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Outlined.Link, contentDescription = null, tint = c.accent.takeUnless { c.isDark } ?: c.ink)
                    Text(l, color = c.ink, fontFamily = InterFamily, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            seed.d.voice?.let { p ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    VoiceRow(p, seed.d.voiceMs, playing == p, c) { onPlay(p) }
                    WrittenOut(p, seed.d.voiceText, writing[p], c, "seed_voice", { onWriteOut(p, seed.d.voiceMs) }) { onEditWords(p, it) }
                }
            }
            Row(verticalAlignment = Alignment.Bottom) {
                JournalLabel("Watered ${seed.d.waters.size} ${if (seed.d.waters.size == 1) "time" else "times"}", c, Modifier.weight(1f))
                Text("each note helps it grow", color = c.inkSoft, fontFamily = CaveatFamily, fontSize = 17.sp)
            }
            Timeline(seed, playing, c, onPlay, writing, onWriteOut, onEditWords)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.paper).padding(14.dp).testTag("seed_water"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.WaterDrop, contentDescription = null, tint = c.accent.takeUnless { c.isDark } ?: c.paperInk, modifier = Modifier.size(18.dp))
                    Text("Water it: add a note, photo or voice", color = c.paperInk, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
                JournalField(note, { note = it.take(600) }, "What happened with it?", c, "seed_water_field", minHeight = 64, singleLine = false)
                if (voice.recording || voice.denied) VoiceStrip(voice, c, onStopVoice)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SmallAction("Photo", Icons.Outlined.PhotoCamera, false, c, "seed_water_photo", onWaterPhoto)
                    SmallAction("Voice", Icons.Outlined.Mic, voice.recording, c, "seed_water_voice", onWaterVoice)
                    Spacer(Modifier.weight(1f))
                    JournalPill("Water", c, "seed_water_save", PillKind.ACCENT, enabled = note.isNotBlank()) { onWater(note); note = "" }
                }
            }
            JournalLabel("What it could become", c)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.card)) {
                ActionRow("Grow it into a practice", "Something you tend, with a rhythm", Icons.Outlined.Spa, c, "seed_grow", onGrow)
                ActionRow("Make it a task", "Into Tasks, linked back here", Icons.Outlined.TaskAlt, c, "seed_task", onTask)
                ActionRow("Let it go", "It leaves the jar; you'll find it in archived notes", Icons.Outlined.Close, c, "seed_let_go") { confirmGo = true }
            }
            if (confirmGo) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.accentSoft).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Let this seed go?", color = c.ink, fontFamily = InterFamily, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    JournalPill("Keep it", c, "seed_let_go_no", PillKind.QUIET) { confirmGo = false }
                    JournalPill("Let it go", c, "seed_let_go_yes", PillKind.ACCENT, onClick = onLetGo)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** The seed packet: kind, name, when it was planted and its tags, with a sprout that grows as it is watered. */
@Composable
private fun Packet(seed: SeedUi, c: JournalUi) {
    val green = JournalColors.SeedGreen
    Box(Modifier.fillMaxWidth().padding(top = 6.dp).rotate(-1.2f).shadow(6.dp, RoundedCornerShape(6.dp)).testTag("seed_packet")) {
        Canvas(Modifier.matchParentSize()) {
            // The packet, with its crimped top edge.
            val tooth = 8.dp.toPx()
            val p = Path().apply {
                moveTo(0f, tooth)
                var x = 0f; var up = true
                while (x < size.width) { x = (x + tooth).coerceAtMost(size.width); lineTo(x, if (up) 0f else tooth); up = !up }
                lineTo(size.width, size.height); lineTo(0f, size.height); close()
            }
            drawPath(p, JournalColors.SeedWash)
            drawLine(green.copy(alpha = 0.35f), Offset(0f, tooth + 6.dp.toPx()), Offset(size.width, tooth + 6.dp.toPx()), 1.dp.toPx())
            // The sprout, taller with each watering.
            val g = SeedKeys.growth(seed.d.waters.size)
            val base = Offset(size.width - 40.dp.toPx(), size.height - 14.dp.toPx())
            val top = Offset(base.x, base.y - (size.height * 0.62f) * g)
            drawLine(JournalColors.Soil, base + Offset(-22.dp.toPx(), 0f), base + Offset(22.dp.toPx(), 0f), 4.dp.toPx(), StrokeCap.Round)
            drawLine(green, base, top, 3.dp.toPx(), StrokeCap.Round)
            val leaf = 18.dp.toPx() * (0.7f + g * 0.5f)
            drawOval(green, top + Offset(-leaf, -leaf * 0.35f), androidx.compose.ui.geometry.Size(leaf, leaf * 0.6f))
            drawOval(green, top + Offset(0f, -leaf * 0.55f), androidx.compose.ui.geometry.Size(leaf, leaf * 0.6f))
            if (seed.d.waters.size >= 3) drawOval(green.copy(alpha = 0.8f), Offset(base.x - leaf, (base.y + top.y) / 2), androidx.compose.ui.geometry.Size(leaf, leaf * 0.55f))
        }
        Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 96.dp, top = 28.dp, bottom = 18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            seed.d.photo?.let { p ->
                AsyncImage(
                    File(p), contentDescription = "The seed's photo", contentScale = ContentScale.Crop,
                    modifier = Modifier.size(width = 120.dp, height = 90.dp).rotate(2f).shadow(3.dp).background(JournalColors.Polaroid).padding(4.dp)
                )
            }
            Text(seed.d.kind.packet, color = green, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.5.sp)
            Text(seed.title.ifBlank { "A seed" }, color = JournalColors.Ink, fontFamily = FrauncesFamily, fontWeight = FontWeight.Medium, fontSize = 24.sp, lineHeight = 29.sp, modifier = Modifier.testTag("seed_title"))
            Text(
                (listOf("planted ${day(seed.plantedAt, DayMonth)}") + seed.d.tags).joinToString(" · "),
                color = JournalColors.InkSoft, fontFamily = InterFamily, fontSize = 13.sp
            )
            seed.d.checkOn?.let { Text("check on it ${it.format(DayMonth)}", color = green, fontFamily = CaveatFamily, fontSize = 18.sp) }
        }
    }
}

/**
 * A voice note's words: written out by Zuri (editable), being written, or a "Write it out" button.
 * Never invented: when nothing can write it out, it says how to turn that on.
 */
@Composable
private fun WrittenOut(path: String, text: String?, state: SeedWriteState?, c: JournalUi, tag: String, onWrite: () -> Unit, onEdit: (String) -> Unit) {
    var editing by rememberSaveable(path) { mutableStateOf(false) }
    var draft by rememberSaveable(path) { mutableStateOf("") }
    when {
        editing -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            JournalField(draft, { draft = it.take(4_000) }, "What you said", c, "${tag}_words_field", minHeight = 96, singleLine = false)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JournalPill("Cancel", c, "${tag}_words_cancel", PillKind.QUIET) { editing = false }
                JournalPill("Save", c, "${tag}_words_save", PillKind.ACCENT, enabled = draft.isNotBlank()) { onEdit(draft); editing = false }
            }
        }
        text != null -> Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.paper).padding(horizontal = 14.dp, vertical = 10.dp).testTag("${tag}_words"),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(text, color = c.paperInk, fontFamily = FrauncesFamily, fontSize = 16.sp, lineHeight = 24.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Written out by Zuri from your voice", color = c.paperInkSoft, fontFamily = CaveatFamily, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text(
                    "Edit", color = c.accent.takeUnless { c.isDark } ?: c.paperInk, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { draft = text; editing = true }
                        .padding(horizontal = 10.dp, vertical = 8.dp).testTag("${tag}_words_edit")
                )
            }
        }
        state == SeedWriteState.WRITING -> Row(
            Modifier.padding(start = 4.dp).testTag("${tag}_writing"), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            androidx.compose.material3.CircularProgressIndicator(Modifier.size(14.dp), color = c.accent, strokeWidth = 2.dp)
            Text("Writing it out…", color = c.inkSoft, fontFamily = CaveatFamily, fontSize = 17.sp)
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.heightIn(min = 40.dp).clip(RoundedCornerShape(20.dp)).background(c.chip)
                    .clickable(role = Role.Button, onClick = onWrite).padding(horizontal = 14.dp).testTag("${tag}_write_out"),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(Icons.Outlined.EditNote, contentDescription = null, tint = c.ink, modifier = Modifier.size(18.dp))
                Text(if (state == SeedWriteState.FAILED) "Try writing it out again" else "Write it out", color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 13.sp)
            }
            if (state == SeedWriteState.NO_MODEL) Text(
                "To write voice notes out, turn on cloud AI for your notes, or download the phone's speech model in Setup.",
                color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.sp, lineHeight = 17.sp
            )
        }
    }
}

/** "Write out my voice notes", on the planting page. */
@Composable
private fun AutoWriteRow(on: Boolean, c: JournalUi, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Switch, onClickLabel = "Write out my voice notes") { onChange(!on) }.testTag("seed_auto_write"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text("Write out my voice notes", color = c.paperInk, fontFamily = InterFamily, fontWeight = FontWeight.Medium, fontSize = 14.sp)
            Text("With cloud AI like your notes, or the phone's own model", color = c.paperInkSoft, fontFamily = InterFamily, fontSize = 12.sp)
        }
        androidx.compose.material3.Switch(checked = on, onCheckedChange = null)
    }
}

@Composable
private fun VoiceRow(path: String, ms: Long?, playing: Boolean, c: JournalUi, onPlay: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.accentSoft).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(c.accent).clickable(role = Role.Button, onClickLabel = if (playing) "Pause" else "Play", onClick = onPlay),
            contentAlignment = Alignment.Center
        ) { Icon(if (playing) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = null, tint = c.onAccent) }
        Text("Voice note", color = c.ink, fontFamily = InterFamily, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(clipClock(ms), color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.sp, modifier = Modifier.padding(end = 10.dp))
    }
}

/** Waterings, newest first, down a little stem; planting is the first entry. */
@Composable
private fun Timeline(
    seed: SeedUi, playing: String?, c: JournalUi, onPlay: (String) -> Unit,
    writing: Map<String, SeedWriteState>, onWriteOut: (String, Long?) -> Unit, onEditWords: (String, String) -> Unit
) {
    val rows = seed.d.waters.reversed()
    Column(Modifier.fillMaxWidth().testTag("seed_timeline")) {
        rows.forEach { w ->
            TimelineRow(
                when {
                    w.isVoice -> "${day(w.at, ShortDay)} · voice, ${clipClock(w.durationMs)}"
                    w.isPhoto -> "${day(w.at, ShortDay)} · photo"
                    else -> day(w.at, ShortDay)
                }, c, last = false
            ) {
                w.text?.let { Text(it, color = c.ink, fontFamily = FrauncesFamily, fontSize = 15.sp, lineHeight = 22.sp) }
                if (w.isPhoto) w.path?.let { p ->
                    AsyncImage(File(p), contentDescription = "A photo", contentScale = ContentScale.Crop, modifier = Modifier.padding(top = 4.dp).size(width = 140.dp, height = 104.dp).clip(RoundedCornerShape(8.dp)).background(c.chip))
                }
                if (w.isVoice) w.path?.let { p ->
                    Row(
                        Modifier.padding(top = 2.dp).clip(RoundedCornerShape(16.dp)).background(c.accentSoft).clickable(role = Role.Button) { onPlay(p) }.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(if (playing == p) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, contentDescription = null, tint = c.ink, modifier = Modifier.size(18.dp))
                        Text(if (playing == p) "Playing" else "Play", color = c.ink, fontFamily = InterFamily, fontSize = 13.sp)
                    }
                    WrittenOut(p, w.said, writing[p], c, "seed_water_${w.at}", { onWriteOut(p, w.durationMs) }) { onEditWords(p, it) }
                }
            }
        }
        TimelineRow(day(seed.plantedAt, ShortDay), c, last = true) { Text("Planted.", color = c.inkSoft, fontFamily = FrauncesFamily, fontSize = 15.sp) }
    }
}

@Composable
private fun TimelineRow(label: String, c: JournalUi, last: Boolean, content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
        Box(Modifier.width(22.dp).fillMaxHeight()) {
            if (!last) Box(Modifier.align(Alignment.TopCenter).padding(top = 12.dp).width(2.dp).fillMaxHeight().background(c.accent.copy(alpha = 0.35f)))
            Box(Modifier.align(Alignment.TopCenter).padding(top = 4.dp).size(10.dp).clip(CircleShape).background(if (last) JournalColors.Soil else c.accent))
        }
        Column(Modifier.weight(1f).padding(start = 6.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.sp)
            content()
        }
    }
}

@Composable
private fun ActionRow(title: String, line: String, icon: androidx.compose.ui.graphics.vector.ImageVector, c: JournalUi, tag: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable(role = Role.Button, onClick = onClick).testTag(tag).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = c.accent.takeUnless { c.isDark } ?: c.ink, modifier = Modifier.size(18.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = c.ink, fontFamily = InterFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(line, color = c.inkSoft, fontFamily = InterFamily, fontSize = 12.5.sp)
        }
    }
}

/** A seed that has been let go, or can't be found. */
@Composable
internal fun SeedGone(dark: Boolean, onBack: () -> Unit) {
    val c = seedUi(dark)
    Column(Modifier.fillMaxSize().background(c.desk).statusBarsPadding()) {
        JournalTopBar("Seed jar", c, onBack)
        Text("This seed isn't in the jar any more.", color = c.inkSoft, fontFamily = InterFamily, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(32.dp))
    }
}
