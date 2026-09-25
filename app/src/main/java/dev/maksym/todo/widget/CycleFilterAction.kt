package dev.maksym.todo.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import dev.maksym.todo.TodoApp
import dev.maksym.todo.domain.TaskFilter

class CycleFilterAction : ActionCallback {

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        updateAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            val current = TaskFilter.entries[prefs[FILTER_PREF_KEY] ?: TaskFilter.TODAY.ordinal]
            val next = TaskFilter.entries[(current.ordinal + 1) % TaskFilter.entries.size]
            prefs.toMutablePreferences().apply { this[FILTER_PREF_KEY] = next.ordinal }
        }
        TodoWidget().update(context, glanceId)
        val app = context.applicationContext as TodoApp
        app.container.reminderScheduler.syncAll()
    }
}
