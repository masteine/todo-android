package dev.maksym.todo.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.maksym.todo.TodoApp
import dev.maksym.todo.data.TaskRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId == -1L) return
        val dueDate = intent.getLongExtra(EXTRA_DUE_DATE, -1L)
        val dueTime = intent.getIntExtra(EXTRA_DUE_TIME, -1)

        val app = context.applicationContext as TodoApp
        val pendingResult = goAsync()
        app.container.appScope.launch {
            try {
                withTimeout(9.seconds) {
                    handle(app.container.taskRepository, context, taskId, dueDate, dueTime)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_TASK_ID = "task_id"
        const val EXTRA_DUE_DATE = "due_date"
        const val EXTRA_DUE_TIME = "due_time"

        // Guards against orphaned alarms: only notify if the task is still active and its
        // (signalDate, signalTime) still match what the alarm was scheduled for. EXTRA_DUE_DATE and
        // EXTRA_DUE_TIME carry the signal day and time (reminderDate/reminderTime, falling back to dueDate/dueTime).
        suspend fun handle(
            repository: TaskRepository,
            context: Context,
            taskId: Long,
            expectedDueDate: Long,
            expectedDueTime: Int
        ) {
            val task = repository.getTask(taskId) ?: return
            if (task.isDone) return
            if (task.signalDate != expectedDueDate || task.signalTime != expectedDueTime) return
            NotificationHelper.showReminder(context, task)
        }
    }
}
