package com.craftflowtechnologies.meetingmind.feature.work.town

import android.content.Context

/** Whether the person asked for Work to open as the list instead of the town. */
object TownPreference {
    private const val FILE = "work_town"
    private const val AS_LIST = "open_as_list"
    fun asList(context: Context): Boolean = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(AS_LIST, false)
    fun setAsList(context: Context, value: Boolean) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(AS_LIST, value).apply()
}
