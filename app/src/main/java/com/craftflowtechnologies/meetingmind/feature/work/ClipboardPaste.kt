package com.craftflowtechnologies.meetingmind.feature.work

import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.craftflowtechnologies.meetingmind.core.notes.HtmlToMarkdown

/** The clipboard, for "Paste notes": the text on it, and its formatted Markdown when that is the same text. */
internal object ClipboardPaste {

    /** The clipboard's text, or null when it holds no text. */
    fun text(context: Context): String? = runCatching {
        val clip = context.getSystemService(ClipboardManager::class.java)?.primaryClip
            ?.takeIf { it.itemCount > 0 } ?: return null
        clip.getItemAt(0).coerceToText(context)?.toString()?.takeIf { it.isNotBlank() }
    }.getOrNull()

    /** The formatted version of the clipboard (ChatGPT, web and document copies), when it is [pasted]. */
    fun markdown(context: Context, pasted: String): String? = runCatching {
        val item = context.getSystemService(ClipboardManager::class.java)?.primaryClip
            ?.takeIf { it.itemCount > 0 }?.getItemAt(0) ?: return null
        val html = item.htmlText?.takeIf { it.isNotBlank() } ?: return null
        fun norm(s: CharSequence) = s.toString().replace(Regex("\\s+"), " ").trim()
        if (norm(item.text ?: "") != norm(pasted)) return null
        HtmlToMarkdown.convert(html).takeIf { it.isNotBlank() }
    }.getOrNull()

    /**
     * Makes a note from the clipboard, filed in [notebookId], and opens it. Says so when the clipboard
     * has no text any more.
     */
    fun pasteAsNote(context: Context, viewModel: WorkViewModel, notebookId: String?, onCreated: (String) -> Unit) {
        val pasted = text(context)
        if (pasted == null) {
            Toast.makeText(context, "Nothing to paste. Copy some text first.", Toast.LENGTH_SHORT).show()
            return
        }
        viewModel.newNoteFromPaste(pasted, markdown(context, pasted), notebookId, onCreated)
    }
}

/** The clipboard's text as it is when the screen opens, or null when there is none (the "Paste notes" action shows only then). */
@Composable
internal fun rememberClipboardText(): String? {
    val context = LocalContext.current
    val clip by produceState<String?>(null, context) { value = ClipboardPaste.text(context) }
    return clip
}
