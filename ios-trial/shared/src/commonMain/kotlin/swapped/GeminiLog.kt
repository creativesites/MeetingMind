package com.craftflowtechnologies.meetingmind.ai.cloud

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** The Android app's Gemini log keeps a file; the trial keeps the last lines in memory and shows them. */
object GeminiLog {
    val lines = MutableStateFlow<List<String>>(emptyList())
    fun add(message: String) = lines.update { (it + message.replace('\n', ' ').take(600)).takeLast(80) }
}
