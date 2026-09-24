package dev.maksym.todo.testutil

import dev.maksym.todo.data.Task
import dev.maksym.todo.reminders.ReminderScheduler

class FakeReminderScheduler : ReminderScheduler {
    val scheduled = mutableListOf<Long>()
    val cancelled = mutableListOf<Long>()
    override fun schedule(task: Task) { scheduled.add(task.id) }
    override fun cancel(taskId: Long) { cancelled.add(taskId) }
    override suspend fun syncAll() = Unit
}
