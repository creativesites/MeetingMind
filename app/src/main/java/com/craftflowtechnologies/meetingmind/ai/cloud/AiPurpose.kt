package com.craftflowtechnologies.meetingmind.ai.cloud

import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

/**
 * What the AI calls made inside a block are for. Reading the person's typed notes has its own fair-use limit on the
 * server and never uses the monthly allowance (founder decision, 2026-12-24): run it `withContext(AiPurpose.NoteRead)`.
 */
class AiPurpose private constructor(val header: String) : AbstractCoroutineContextElement(AiPurpose) {
    companion object Key : CoroutineContext.Key<AiPurpose> {
        const val HEADER = "X-Purpose"
        val NoteRead = AiPurpose("note-read")

        /** The purpose of the call being made, or null for an ordinary one. */
        suspend fun current(): AiPurpose? = coroutineContext[AiPurpose]
    }
}
