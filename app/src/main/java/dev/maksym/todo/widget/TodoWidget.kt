package dev.maksym.todo.widget

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.LocalContext
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.background
import androidx.glance.currentState
import androidx.datastore.preferences.core.Preferences
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import dev.maksym.todo.R
import dev.maksym.todo.TodoApp
import dev.maksym.todo.data.Task
import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.domain.TaskFilter
import dev.maksym.todo.ui.MainActivity
import dev.maksym.todo.ui.quickadd.QuickAddActivity
import dev.maksym.todo.ui.theme.DarkColors
import dev.maksym.todo.ui.theme.DarkSemanticColors
import dev.maksym.todo.ui.theme.LightColors
import dev.maksym.todo.ui.theme.LightSemanticColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime

class TodoWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as TodoApp
        val repository = app.container.taskRepository
        val clock = app.container.clock

        // Preloaded only so the first frame isn't an empty "Усе зроблено" flash. Everything after
        // that comes from the flow below: a running Glance session never re-enters provideGlance,
        // so update()/updateAll() alone would keep re-rendering this first snapshot forever.
        val initialFilter = filterOf(getAppWidgetState(context, PreferencesGlanceStateDefinition, id))
        val initial = widgetSnapshots(repository, clock, initialFilter).first()

        Log.d("TodoPerf", "provideGlance:dataReady")

        provideContent {
            val filter = filterOf(currentState<Preferences>())
            // produceState keeps the previous snapshot until the new filter's rows arrive, so a switch
            // is one render, not an empty "Усе зроблено" frame first: that list -> empty -> list swap
            // makes an API < 31 launcher re-bind the whole RemoteViewsService adapter.
            val snapshot by produceState(initial, filter) {
                widgetSnapshots(repository, clock, filter).collect { value = it }
            }
            TodoWidgetContent(filter = snapshot.filter, tasks = snapshot.tasks, today = snapshot.today)
        }
        Log.d("TodoPerf", "provideGlance:contentProvided")
    }
}

private data class WidgetSnapshot(val filter: TaskFilter, val today: Long, val tasks: List<Task>)

private fun filterOf(prefs: Preferences): TaskFilter =
    TaskFilter.entries[prefs[FILTER_PREF_KEY] ?: TaskFilter.TODAY.ordinal]

// Room re-emits on every tasks-table write, so the widget follows the DB itself instead of
// relying on each writer remembering to call WidgetUpdater.
@OptIn(ExperimentalCoroutinesApi::class)
private fun widgetSnapshots(repository: TaskRepository, clock: Clock, filter: TaskFilter): Flow<WidgetSnapshot> =
    epochDays(clock).flatMapLatest { today ->
        repository.observeTasks(filter).map { WidgetSnapshot(filter, today, widgetItems(it, filter, today, limit = 50)) }
    }

/** Re-emits just after each local midnight, for a session that happens to stay alive across it. */
private fun epochDays(clock: Clock): Flow<Long> = flow {
    while (true) {
        val now = LocalDateTime.now(clock)
        emit(now.toLocalDate().toEpochDay())
        val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
        delay(Duration.between(now, nextMidnight).toMillis() + 1_000)
    }
}

private val quickAddFilterKey = ActionParameters.Key<Int>(QuickAddActivity.EXTRA_FILTER)
private val quickAddModeKey = ActionParameters.Key<String>(QuickAddActivity.EXTRA_MODE)

private object WidgetColors {
    private fun pair(day: Color, night: Color) = ColorProvider(day = day, night = night)

    val onSurface = pair(LightColors.onSurface, DarkColors.onSurface)
    val onSurfaceVariant = pair(LightColors.onSurfaceVariant, DarkColors.onSurfaceVariant)
    val outline = pair(LightColors.outline, DarkColors.outline)
    val onPrimary = pair(LightColors.onPrimary, DarkColors.onPrimary)
    val priority = pair(LightSemanticColors.priority, DarkSemanticColors.priority)
    val overdue = pair(LightSemanticColors.overdue, DarkSemanticColors.overdue)
}

@Composable
private fun TodoWidgetContent(filter: TaskFilter, tasks: List<Task>, today: Long) {
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_background))
            .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 8.dp)
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth().padding(start = 4.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = GlanceModifier
                    .defaultWeight()
                    .clickable(actionRunCallback<CycleFilterAction>())
            ) {
                Text(
                    text = filterLabel(filter),
                    style = TextStyle(
                        color = WidgetColors.onSurface,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                Text(
                    // The dots show there are several filters and which one is on, so the title reads as tappable.
                    text = "Лишилось: ${tasks.size}   " +
                        TaskFilter.entries.joinToString(" ") { if (it == filter) "●" else "○" },
                    style = TextStyle(
                        color = WidgetColors.onSurfaceVariant,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    maxLines = 1
                )
            }
            Box(
                modifier = GlanceModifier
                    .size(44.dp)
                    .clickable(
                        actionStartActivity<QuickAddActivity>(
                            actionParametersOf(quickAddFilterKey to filter.ordinal, quickAddModeKey to QuickAddActivity.MODE_VOICE)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_shortcut_mic),
                    contentDescription = "Голосовий ввід",
                    colorFilter = ColorFilter.tint(WidgetColors.onSurfaceVariant),
                    modifier = GlanceModifier.size(22.dp)
                )
            }
            Spacer(modifier = GlanceModifier.width(4.dp))
            Box(
                modifier = GlanceModifier
                    .size(44.dp)
                    .background(ImageProvider(R.drawable.widget_add_button))
                    .clickable(
                        actionStartActivity<QuickAddActivity>(
                            actionParametersOf(quickAddFilterKey to filter.ordinal, quickAddModeKey to QuickAddActivity.MODE_TEXT)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_shortcut_add),
                    contentDescription = "Додати справу",
                    colorFilter = ColorFilter.tint(WidgetColors.onPrimary),
                    modifier = GlanceModifier.size(24.dp)
                )
            }
        }
        if (tasks.isEmpty()) {
            Box(modifier = GlanceModifier.fillMaxWidth().defaultWeight(), contentAlignment = Alignment.Center) {
                Text(
                    text = "Усе зроблено",
                    style = TextStyle(
                        color = WidgetColors.onSurfaceVariant,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        } else {
            LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                items(tasks, itemId = { it.id }) { task ->
                    TaskItem(task = task, overdue = task.dueDate != null && task.dueDate < today)
                }
            }
        }
        Log.d("TodoPerf", "provideGlance:contentEnd")
    }
}

@Composable
private fun TaskItem(task: Task, overdue: Boolean) {
    val context = LocalContext.current
    val priority = task.priority == 1
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .height(44.dp)
            .then(if (overdue) GlanceModifier.background(ImageProvider(R.drawable.widget_overdue_row)) else GlanceModifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = GlanceModifier
                .size(44.dp)
                .clickable(
                    actionRunCallback<CompleteTaskAction>(
                        actionParametersOf(CompleteTaskAction.taskIdKey to task.id)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                provider = ImageProvider(if (priority) R.drawable.ic_widget_ring_priority else R.drawable.ic_widget_ring),
                contentDescription = "Позначити виконаним: ${task.title}",
                colorFilter = ColorFilter.tint(if (priority) WidgetColors.priority else WidgetColors.outline),
                modifier = GlanceModifier.size(22.dp)
            )
        }
        Box(
            modifier = GlanceModifier
                .defaultWeight()
                .fillMaxHeight()
                .clickable(
                    actionStartActivity(
                        Intent(context, MainActivity::class.java).apply {
                            data = MainActivity.taskUri(task.id)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        }
                    )
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = task.title,
                style = TextStyle(color = WidgetColors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                maxLines = 1
            )
        }
        if (priority) {
            Image(
                provider = ImageProvider(R.drawable.ic_widget_flag),
                contentDescription = null,
                colorFilter = ColorFilter.tint(WidgetColors.priority),
                modifier = GlanceModifier.size(16.dp)
            )
        }
        if (overdue) {
            Spacer(modifier = GlanceModifier.width(4.dp))
            Image(
                provider = ImageProvider(R.drawable.ic_widget_alert),
                contentDescription = null,
                colorFilter = ColorFilter.tint(WidgetColors.overdue),
                modifier = GlanceModifier.size(16.dp)
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
        }
    }
}

private fun filterLabel(filter: TaskFilter): String = when (filter) {
    TaskFilter.TODAY -> "Сьогодні"
    TaskFilter.WEEK_PRIORITY -> "Тиждень"
    TaskFilter.NO_DATE -> "Без дати"
    TaskFilter.ALL_ACTIVE -> "Усі"
}
