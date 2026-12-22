package com.craftflowtechnologies.meetingmind.core.notes

/** Stands in for Java's sorted set in RichText.runs(), which only adds to it and lists it in order. */
internal class SortedInts(vararg values: Int) {
    private val set = values.toMutableSet()
    operator fun plusAssign(value: Int) { set += value }
    fun toList(): List<Int> = set.sorted()
}

internal fun sortedSetOf(vararg values: Int) = SortedInts(*values)
