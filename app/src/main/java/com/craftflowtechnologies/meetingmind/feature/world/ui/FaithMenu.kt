package com.craftflowtechnologies.meetingmind.feature.world.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import com.craftflowtechnologies.meetingmind.feature.world.scene.faith.FaithDoor
import com.craftflowtechnologies.meetingmind.ui.theme.MM

internal data class FaithMenuItem(val section: String, val title: String, val line: String, val door: FaithDoor)

/** Everything in Faith, by what a person came to do. One list, so search finds anything. */
internal val FAITH_MENU = listOf(
    FaithMenuItem("Read", "Verse of the day", "Cover the words and keep it", FaithDoor.VERSE),
    FaithMenuItem("Read", "Bible", "Read, study and guided sessions", FaithDoor.BIBLE),
    FaithMenuItem("Read", "Today’s devotional", "A few quiet minutes", FaithDoor.DEVOTIONAL),
    FaithMenuItem("Read", "Reading plans", "One day at a time", FaithDoor.PLANS),
    FaithMenuItem("Read", "Study", "Guided, SOAP, verse by verse", FaithDoor.STUDY),
    FaithMenuItem("Read", "Study journal", "Highlights, notes and questions", FaithDoor.JOURNAL),
    FaithMenuItem("Pray", "Pray with me", "Out loud, your way", FaithDoor.PRAY),
    FaithMenuItem("Pray", "Ten short ways", "No internet needed", FaithDoor.WAYS),
    FaithMenuItem("Pray", "Prayers you’ve prayed", "A flower for each", FaithDoor.GARDEN),
    FaithMenuItem("Pray", "Reminders", "Morning, midday, evening", FaithDoor.REMINDERS),
    FaithMenuItem("Pray", "Prayer list", "The people and things you carry", FaithDoor.PRAYER_LIST),
    FaithMenuItem("Pray", "Be still", "A breath and a verse", FaithDoor.STILL),
    FaithMenuItem("Sermons", "Past sermons", "Each one a window", FaithDoor.SERMONS),
    FaithMenuItem("Sermons", "Record a sermon", "Start before the first song", FaithDoor.SERMON),
    FaithMenuItem("Remember", "Testimonies and remembrance", "What God has done", FaithDoor.REMEMBRANCE),
    FaithMenuItem("Remember", "Look back", "This month, verses, what to live out", FaithDoor.LOOK_BACK),
    FaithMenuItem("Make", "Write", "Testimony, request, blessing, prayer", FaithDoor.WRITE),
    FaithMenuItem("Make", "Make something", "A card, a testimony, a request", FaithDoor.MAKE),
    FaithMenuItem("Together", "Circles", "Pray, study and share", FaithDoor.CIRCLES),
    FaithMenuItem("More", "Faith home", "The list view of Faith", FaithDoor.HOME),
    FaithMenuItem("More", "Faith settings", "Translation, devotional, reminders", FaithDoor.SETTINGS)
)

internal fun searchFaithMenu(query: String): List<FaithMenuItem> {
    val words = query.lowercase().split(' ').filter { it.isNotBlank() }
    return FAITH_MENU.filter { item -> words.all { it in "${item.section} ${item.title} ${item.line}".lowercase() } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FaithMenuSheet(onPick: (FaithDoor) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val c = MM.colors
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = c.surfaceRaised, shape = MM.radius.sheet) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = MM.space.l).padding(bottom = MM.space.xl).navigationBarsPadding().testTag("faith_menu")) {
            OutlinedTextField(query, { query = it }, singleLine = true, label = { Text("Find anything in Faith") }, modifier = Modifier.fillMaxWidth())
            val found = searchFaithMenu(query)
            if (found.isEmpty()) Text("Nothing by that name.", style = MM.type.secondary, color = c.inkSecondary, modifier = Modifier.padding(vertical = MM.space.m))
            found.groupBy { it.section }.forEach { (section, items) ->
                Text(section, style = MM.type.caption, color = c.accent, modifier = Modifier.padding(top = MM.space.m).semantics { heading() })
                items.forEach { item ->
                    Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { onPick(item.door) }.heightIn(min = MM.space.xxl * 1.5f).padding(vertical = MM.space.s).testTag("faith_menu_${item.door.name.lowercase()}")) {
                        Text(item.title, style = MM.type.bodyStrong, color = c.ink)
                        Text(item.line, style = MM.type.caption, color = c.inkSecondary)
                    }
                }
            }
        }
    }
}
