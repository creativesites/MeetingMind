package com.craftflowtechnologies.meetingmind.feature.faith

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.craftflowtechnologies.meetingmind.core.biblestudy.Need
import com.craftflowtechnologies.meetingmind.core.create.CreateSeed
import com.craftflowtechnologies.meetingmind.core.create.CreateSourceKind
import com.craftflowtechnologies.meetingmind.core.ui.mm.SecondaryButton
import com.craftflowtechnologies.meetingmind.feature.world.scene.WorldTap
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.Tag
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TagScene
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.TagStand
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldCard
import com.craftflowtechnologies.meetingmind.feature.world.ui.WorldPlace
import com.craftflowtechnologies.meetingmind.ui.theme.MM

internal val STUDY_WAYS = listOf(Tag("today", "Guided"), Tag("soap", "SOAP"), Tag("verses", "Verse by verse"), Tag("journal", "Journal"))
internal val MAKE_WAYS = listOf(Tag("write", "Write"), Tag("card", "Verse card"), Tag("testimony", "Testimony"), Tag("request", "Prayer request"), Tag("journal", "Journal"))

/** The same ways as a plain list: what a phone that can't draw the world shows. */
@Composable
private fun TagList(title: String, tags: List<Tag>, onBack: () -> Unit, onPick: (String) -> Unit, extra: @Composable () -> Unit = {}) {
    Column(Modifier.fillMaxSize().background(MM.colors.background).statusBarsPadding().navigationBarsPadding()
        .verticalScroll(rememberScrollState()).padding(MM.space.l).testTag("tag_list"), verticalArrangement = Arrangement.spacedBy(MM.space.m)) {
        Text(title, style = MM.type.title, color = MM.colors.ink, modifier = Modifier.semantics { heading() })
        tags.forEach { SecondaryButton(it.title, { onPick(it.id) }, Modifier.fillMaxWidth().testTag("tag_${it.id}")) }
        extra()
        SecondaryButton("Back", onBack)
    }
}

/**
 * The study tree: the ways to study the passage a person is on, their journal, and passages for how
 * they feel. [passage] is what the study opens on.
 */
@Composable
fun StudyTreeScreen(passage: String, onSession: (kind: String) -> Unit, onNeed: (Need) -> Unit, onJournal: () -> Unit, onBack: () -> Unit) {
    fun pick(id: String) = if (id == "journal") onJournal() else onSession(id)
    val needs: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(MM.space.xs)) {
            Text("Or start from how you are", style = MM.type.caption, color = MM.colors.inkSecondary)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
                Need.entries.forEach { AssistChip(onClick = { onNeed(it) }, label = { Text(it.label) }, modifier = Modifier.testTag("need_${it.key}")) }
            }
        }
    }
    val scene = remember { TagScene("faith_study", TagStand.TREE, STUDY_WAYS, "A tree with the ways to study hanging from it") }
    WorldPlace(
        name = "faith_study", scene = scene, aboveBar = false, onBack = onBack,
        card = WorldCard("Study", "On $passage. Tap a tag to begin.", everything = null, extra = needs),
        onTap = { if (it.kind == WorldTap.Kind.PAGE) pick(it.id) }
    ) { TagList("Study $passage", STUDY_WAYS, onBack, ::pick, needs) }
}

/** The making place: a card from today's verse, a testimony, a request or a journal page. */
@Composable
fun MakeScreen(verse: String?, onTestimony: () -> Unit, onRequest: () -> Unit, onJournal: () -> Unit, onBack: () -> Unit, onWrite: () -> Unit = {}) {
    val create = com.craftflowtechnologies.meetingmind.feature.create.rememberCreateController()
    com.craftflowtechnologies.meetingmind.feature.create.CreateHost(create)
    fun pick(id: String) = when (id) {
        "card" -> create.open(verse?.let { CreateSeed(CreateSourceKind.VERSE, reference = it) } ?: CreateSeed())
        "write" -> onWrite()
        "testimony" -> onTestimony()
        "request" -> onRequest()
        else -> onJournal()
    }
    val scene = remember { TagScene("faith_make", TagStand.LINE, MAKE_WAYS, "An easel and a line of tags for what you can make") }
    WorldPlace(
        name = "faith_make", scene = scene, aboveBar = false, onBack = onBack,
        card = WorldCard("Make something", "A card, a testimony, a request or a page.", everything = null),
        onTap = { if (it.kind == WorldTap.Kind.PAGE) pick(it.id) }
    ) { TagList("Make something", MAKE_WAYS, onBack, ::pick) }
}
