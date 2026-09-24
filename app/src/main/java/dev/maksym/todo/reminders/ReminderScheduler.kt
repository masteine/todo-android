package dev.maksym.todo.reminders

import dev.maksym.todo.data.Task

interface ReminderScheduler {
    fun schedule(task: Task)
    fun cancel(taskId: Long)
    suspend fun syncAll()
}

class NoOpReminderScheduler : ReminderScheduler {
    override fun schedule(task: Task) = Unit
    override fun cancel(taskId: Long) = Unit
    override suspend fun syncAll() = Unit
}
