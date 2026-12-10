package com.craftflowtechnologies.meetingmind.feature.work.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.craftflowtechnologies.meetingmind.core.work.pages.PageWords
import com.craftflowtechnologies.meetingmind.ui.theme.MM
import com.craftflowtechnologies.meetingmind.ui.theme.MMSize

/** What the page field says. Pure, so the words are checked without a screen. */
object PageAskCopy {
    const val MAKE_HINT = "A page for the board on the risks…"
    const val CHANGE_HINT = "Change this page in words…"
    const val WORKING = "Zuri is reading the project and choosing the parts…"
    const val CHECKING = "Every part is checked against your data before it is shown."
}

/** The field a page is asked for, or changed, in words. Send is off while it is empty or Zuri is working. */
@Composable
internal fun PageAskField(
    text: String,
    onText: (String) -> Unit,
    hint: String,
    busy: Boolean,
    onSend: () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = MM.colors
    val ready = text.isNotBlank() && !busy
    Row(
        modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(28.dp)).background(c.surfaceRaised)
            .border(1.dp, c.line, RoundedCornerShape(28.dp)).padding(start = MM.space.m, end = MM.space.xs).testTag("page_ask_field"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.ChatBubbleOutline, contentDescription = null, tint = c.accent)
        BasicTextField(
            value = text,
            onValueChange = { onText(it.take(PageWords.MAX_REQUEST)) },
            enabled = !busy,
            textStyle = MM.type.body.copy(color = c.ink),
            cursorBrush = SolidColor(c.accent),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (ready) onSend() }),
            maxLines = 4,
            modifier = Modifier.weight(1f).padding(horizontal = MM.space.s, vertical = MM.space.s).testTag("page_ask_input"),
            decorationBox = { inner ->
                if (text.isEmpty()) Text(hint, style = MM.type.body, color = c.inkMuted, maxLines = 1)
                inner()
            }
        )
        Box(
            Modifier.size(MMSize.minTouch).clip(CircleShape).background(if (ready) c.accent else c.surfaceSunk)
                .clickable(enabled = ready, role = Role.Button, onClick = onSend)
                .semantics { contentDescription = "Send to Zuri" }.testTag("page_ask_send"),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, tint = if (ready) c.onAccent else c.inkMuted) }
    }
}
