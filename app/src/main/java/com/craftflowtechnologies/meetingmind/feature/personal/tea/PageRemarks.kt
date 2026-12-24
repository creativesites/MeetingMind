package com.craftflowtechnologies.meetingmind.feature.personal.tea

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** The remark about the page just kept, held until it is seen. In memory only. */
object PageRemarks {
    data class Remark(val noteId: String, val said: Said)

    var latest by mutableStateOf<Remark?>(null)

    /** Set by "Talk it over": the next place in the garden opens tea. */
    var teaNext by mutableStateOf(false)
}
