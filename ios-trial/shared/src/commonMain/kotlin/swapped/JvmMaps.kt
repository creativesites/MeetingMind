package com.craftflowtechnologies.meetingmind.ai.transcript

/** Java's `Map.merge`, which Kotlin on iPhone doesn't have. */
internal fun <K, V : Any> MutableMap<K, V>.merge(key: K, value: V, join: (V, V) -> V) {
    this[key] = this[key]?.let { join(it, value) } ?: value
}
