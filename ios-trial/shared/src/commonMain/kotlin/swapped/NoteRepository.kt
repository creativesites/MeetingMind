package com.craftflowtechnologies.meetingmind.core.repository

import java.util.UUID

/** The one line of the Android NoteRepository that the models use; the rest isn't in the trial. */
object NoteRepository {
    fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID()}"
}
