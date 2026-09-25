package dev.maksym.todo.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dev.maksym.todo.TodoApp
import kotlinx.coroutines.launch

class TodoWidgetReceiver : GlanceAppWidgetReceiver() {

    override val glanceAppWidget: GlanceAppWidget = TodoWidget()

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        syncReminders(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        syncReminders(context)
    }

    private fun syncReminders(context: Context) {
        val app = context.applicationContext as TodoApp
        app.container.appScope.launch { app.container.reminderScheduler.syncAll() }
    }
}
