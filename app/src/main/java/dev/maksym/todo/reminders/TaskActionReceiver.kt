package dev.maksym.todo.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import dev.maksym.todo.TodoApp
import dev.maksym.todo.data.TaskRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

class TaskActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId == -1L) return

        NotificationManagerCompat.from(context).cancel(taskId.toInt())

        val app = context.applicationContext as TodoApp
        val pendingResult = goAsync()
        app.container.appScope.launch {
            try {
                withTimeout(9.seconds) {
                    handle(app.container.taskRepository, taskId)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_TASK_ID = "task_id"

        suspend fun handle(repository: TaskRepository, taskId: Long) {
            repository.completeTask(taskId)
        }
    }
}
