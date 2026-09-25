package dev.maksym.todo.widget

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.CheckBox
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.Text
import dev.maksym.todo.TodoApp
import dev.maksym.todo.data.Task
import dev.maksym.todo.domain.TaskFilter
import dev.maksym.todo.ui.quickadd.QuickAddActivity
import kotlinx.coroutines.flow.first
import java.time.LocalDate

class TodoWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as TodoApp
        val container = app.container
        val today = LocalDate.now(container.clock).toEpochDay()

        val prefs = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        val filter = TaskFilter.entries[prefs[FILTER_PREF_KEY] ?: TaskFilter.TODAY.ordinal]

        val tasks = container.taskRepository.observeTasks(filter).first()
        val items = widgetItems(tasks, filter, today, limit = 20)

        Log.d("TodoPerf", "provideGlance:dataReady")

        provideContent {
            TodoWidgetContent(filter = filter, tasks = items)
        }
        Log.d("TodoPerf", "provideGlance:contentProvided")
    }
}

private val quickAddFilterKey = ActionParameters.Key<Int>(QuickAddActivity.EXTRA_FILTER)
private val quickAddModeKey = ActionParameters.Key<String>(QuickAddActivity.EXTRA_MODE)

@Composable
private fun TodoWidgetContent(filter: TaskFilter, tasks: List<Task>) {
    Column(modifier = GlanceModifier.fillMaxSize().padding(8.dp)) {
        Row(modifier = GlanceModifier.fillMaxWidth()) {
            Text(
                text = "${filterLabel(filter)} (${tasks.size})",
                modifier = GlanceModifier.clickable(actionRunCallback<CycleFilterAction>())
            )
            Text(
                text = "+",
                modifier = GlanceModifier.clickable(
                    actionStartActivity<QuickAddActivity>(
                        actionParametersOf(quickAddFilterKey to filter.ordinal, quickAddModeKey to QuickAddActivity.MODE_TEXT)
                    )
                )
            )
            Spacer(modifier = GlanceModifier.width(12.dp))
            Text(
                text = "🎙",
                modifier = GlanceModifier.clickable(
                    actionStartActivity<QuickAddActivity>(
                        actionParametersOf(quickAddFilterKey to filter.ordinal, quickAddModeKey to QuickAddActivity.MODE_VOICE)
                    )
                )
            )
        }
        LazyColumn(modifier = GlanceModifier.fillMaxSize()) {
            items(tasks, itemId = { it.id }) { task ->
                Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    CheckBox(
                        checked = false,
                        onCheckedChange = actionRunCallback<CompleteTaskAction>(
                            actionParametersOf(CompleteTaskAction.taskIdKey to task.id)
                        )
                    )
                    Text(text = task.title)
                }
            }
        }
        Log.d("TodoPerf", "provideGlance:contentEnd")
    }
}

private fun filterLabel(filter: TaskFilter): String = when (filter) {
    TaskFilter.TODAY -> "Сьогодні"
    TaskFilter.WEEK_PRIORITY -> "Тиждень"
    TaskFilter.NO_DATE -> "Без дати"
    TaskFilter.ALL_ACTIVE -> "Усі"
}
