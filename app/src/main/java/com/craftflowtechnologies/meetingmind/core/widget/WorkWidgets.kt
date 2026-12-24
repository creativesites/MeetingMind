package com.craftflowtechnologies.meetingmind.core.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.craftflowtechnologies.meetingmind.R
import com.craftflowtechnologies.meetingmind.ai.work.KeepItMovingRules
import com.craftflowtechnologies.meetingmind.core.database.MeetMindDatabase
import com.craftflowtechnologies.meetingmind.core.datastore.UserPreferencesManager
import com.craftflowtechnologies.meetingmind.core.notify.DeepLink
import com.craftflowtechnologies.meetingmind.core.notify.DeepLinks
import com.craftflowtechnologies.meetingmind.feature.work.room.Need
import com.craftflowtechnologies.meetingmind.feature.work.room.TodayNeeds
import kotlinx.coroutines.flow.first

/** Write, say, record or add a file for Work, from the home screen. */
class WorkCaptureWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context)
}

/** What needs the person in Work today: the same list, in the same order, as the Today page. */
class WorkTodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = Widgets.refresh(context)
}

/** What the Today widget says. A home screen is public, so confidential work gives a count and no words. */
data class WorkTodayModel(val title: String, val lines: List<String>) {
    companion object {
        fun of(needs: List<String>, private: Boolean) = WorkTodayModel(
            if (needs.isEmpty()) "Nothing needs you" else if (needs.size == 1) "1 thing needs you" else "${needs.size} things need you",
            if (private) emptyList() else needs.take(3)
        )
    }
}

internal fun drawCapture(context: Context, manager: AppWidgetManager, ids: IntArray) {
    val views = RemoteViews(context.packageName, R.layout.widget_work_capture)
    listOf(R.id.widget_capture_write to "write", R.id.widget_capture_voice to "voice", R.id.widget_capture_record to "record", R.id.widget_capture_file to "file")
        .forEach { (id, how) -> views.setOnClickPendingIntent(id, DeepLinks.pendingIntent(context, DeepLink.Capture(how))) }
    manager.updateAppWidget(ids, views)
}

internal suspend fun drawWorkToday(context: Context, manager: AppWidgetManager, ids: IntArray) {
    val settings = UserPreferencesManager(context).workSettings.first()
    val database = MeetMindDatabase.getInstance(context)
    // What sits in a locked project is counted, and never named here.
    val locked = database.workDao().observeProjects().first().filter { KeepItMovingRules.isConfidentialProject(it.propertiesJson) }
        .flatMap { p -> database.workDao().tasksIn(p.id).map { it.id } + database.itemDao().everIn(p.id).map { it.id } + p.id }.toSet()
    val m = WorkTodayModel.of(TodayNeeds.load(context).map { n: Need -> if (n.id in locked) "Something in a locked project" else n.title }, settings.profile.sensitive)
    val views = RemoteViews(context.packageName, R.layout.widget_work_today)
    views.setTextViewText(R.id.widget_work_title, m.title)
    listOf(R.id.widget_work_line1, R.id.widget_work_line2, R.id.widget_work_line3).forEachIndexed { i, id ->
        views.setTextViewText(id, m.lines.getOrNull(i).orEmpty())
        views.setViewVisibility(id, if (i < m.lines.size) View.VISIBLE else View.GONE)
    }
    views.setOnClickPendingIntent(R.id.widget_work_root, DeepLinks.pendingIntent(context, DeepLink.WorkSpace))
    views.setOnClickPendingIntent(R.id.widget_work_add, DeepLinks.pendingIntent(context, DeepLink.Capture("write")))
    manager.updateAppWidget(ids, views)
}
