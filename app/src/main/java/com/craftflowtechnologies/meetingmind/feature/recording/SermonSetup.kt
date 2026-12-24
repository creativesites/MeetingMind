package com.craftflowtechnologies.meetingmind.feature.recording

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.craftflowtechnologies.meetingmind.core.faith.GATHERINGS
import com.craftflowtechnologies.meetingmind.core.faith.SermonEntry
import com.craftflowtechnologies.meetingmind.core.ui.mm.MMChip
import com.craftflowtechnologies.meetingmind.ui.theme.MM

/** Where this sermon is being heard. Every field is optional. */
data class SermonDetails(val church: String = "", val gathering: String = "", val preacher: String = "") {
    val isEmpty get() = church.isBlank() && gathering.isBlank() && preacher.isBlank()

    companion object {
        /** Last time's church and gathering. The preacher changes more often, so it is offered, not filled in. */
        fun from(last: SermonEntry?) = SermonDetails(last?.church.orEmpty(), last?.gathering.orEmpty())
    }
}

/** Church, gathering and preacher, asked before the recording starts. [past] is newest first. */
@Composable
fun SermonSetup(details: SermonDetails, past: List<SermonEntry>, onChange: (SermonDetails) -> Unit, modifier: Modifier = Modifier) {
    val c = MM.colors
    fun known(pick: (SermonEntry) -> String) = past.map(pick).filter { it.isNotBlank() }.distinctBy { it.lowercase() }.take(5)
    Column(modifier.testTag("sermon_setup"), verticalArrangement = Arrangement.spacedBy(MM.space.s)) {
        Text("Where is this?", style = MM.type.heading, color = c.ink)
        Text("Optional. Sermons are kept by church, and names are spelt the same way next time.", style = MM.type.caption, color = c.inkMuted)
        Field("Church or event", details.church, known { it.church }, "sermon_church") { onChange(details.copy(church = it)) }
        Chips(GATHERINGS + known { it.gathering }.filter { g -> GATHERINGS.none { it.equals(g, true) } }, details.gathering) { onChange(details.copy(gathering = it)) }
        val preachers = past.filter { details.church.isBlank() || it.church.equals(details.church, true) }.map { it.preacher }.filter { it.isNotBlank() }.distinct().take(5)
        Field("Preacher", details.preacher, preachers, "sermon_preacher") { onChange(details.copy(preacher = it)) }
    }
}

@Composable
private fun Field(label: String, value: String, offers: List<String>, tag: String, onValue: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = { onValue(it.replace("\n", "").take(80)) }, singleLine = true,
        label = { Text(label) }, modifier = Modifier.fillMaxWidth().testTag(tag)
    )
    if (offers.isNotEmpty()) Chips(offers, value, onValue)
}

@Composable
private fun Chips(options: List<String>, chosen: String, onPick: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(MM.space.s)) {
        options.forEach { o ->
            val on = o.equals(chosen, true)
            MMChip(o, selected = on, onClick = { onPick(if (on) "" else o) })
        }
    }
}
