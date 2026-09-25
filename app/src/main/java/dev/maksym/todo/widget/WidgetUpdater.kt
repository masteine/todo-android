package dev.maksym.todo.widget

import android.content.Context
import androidx.glance.appwidget.updateAll

interface WidgetUpdater {
    suspend fun requestUpdate()
}

class NoOpWidgetUpdater : WidgetUpdater {
    override suspend fun requestUpdate() = Unit
}

class GlanceWidgetUpdater(private val context: Context) : WidgetUpdater {
    override suspend fun requestUpdate() {
        TodoWidget().updateAll(context)
    }
}
