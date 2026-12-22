@file:OptIn(ExperimentalUuidApi::class)

package java.util

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/** Java's `UUID.randomUUID()`, over Kotlin's own. */
class UUID private constructor(private val value: Uuid) {
    override fun toString(): String = value.toString()

    companion object {
        fun randomUUID(): UUID = UUID(Uuid.random())
    }
}
