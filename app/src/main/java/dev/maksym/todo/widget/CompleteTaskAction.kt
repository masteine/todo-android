package dev.maksym.todo.widget

import android.content.Context
import android.util.Log
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import dev.maksym.todo.TodoApp
import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.reminders.ReminderScheduler

class CompleteTaskAction : ActionCallback {

    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val taskId = parameters[taskIdKey] ?: return
        val app = context.applicationContext as TodoApp
        handle(app.container.taskRepository, app.container.reminderScheduler, taskId)
    }

    companion object {
        val taskIdKey = ActionParameters.Key<Long>("task_id")

        suspend fun handle(repository: TaskRepository, scheduler: ReminderScheduler, taskId: Long) {
            Log.d("TodoPerf", "CompleteTaskAction:start")
            // completeTask() already calls WidgetUpdater.requestUpdate(); no second updateAll() here.
            repository.completeTask(taskId)
            Log.d("TodoPerf", "CompleteTaskAction:repositoryDone")
            // Awaited inline (not appScope.launch): the cold process may be frozen the instant
            // onAction returns, so fire-and-forget work here could simply never run.
            scheduler.syncAll()
        }
    }
}
