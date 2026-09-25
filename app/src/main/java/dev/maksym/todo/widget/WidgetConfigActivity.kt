package dev.maksym.todo.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import dev.maksym.todo.domain.TaskFilter
import dev.maksym.todo.ui.theme.TodoTheme
import kotlinx.coroutines.launch

class WidgetConfigActivity : ComponentActivity() {

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)

        appWidgetId = intent.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        setContent {
            TodoTheme {
                val scope = rememberCoroutineScope()
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column {
                        TaskFilter.entries.forEach { filter ->
                            TextButton(onClick = { scope.launch { applyFilter(filter) } }) {
                                Text(filterLabelFor(filter))
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun applyFilter(filter: TaskFilter) {
        val glanceId = GlanceAppWidgetManager(this).getGlanceIdBy(appWidgetId)
        updateAppWidgetState(this, PreferencesGlanceStateDefinition, glanceId) { prefs ->
            prefs.toMutablePreferences().apply { this[FILTER_PREF_KEY] = filter.ordinal }
        }
        TodoWidget().update(this, glanceId)
        setResult(Activity.RESULT_OK)
        finish()
    }
}

private fun filterLabelFor(filter: TaskFilter): String = when (filter) {
    TaskFilter.TODAY -> "Сьогодні"
    TaskFilter.WEEK_PRIORITY -> "Пріоритетні на тиждень"
    TaskFilter.NO_DATE -> "Без дати"
    TaskFilter.ALL_ACTIVE -> "Усі"
}
