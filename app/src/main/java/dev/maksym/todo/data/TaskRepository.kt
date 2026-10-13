package dev.maksym.todo.data

import dev.maksym.todo.domain.TaskFilter
import dev.maksym.todo.reminders.ReminderScheduler
import dev.maksym.todo.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.LocalDate

class TaskRepository(
    private val dao: TaskDao,
    private val scheduler: ReminderScheduler,
    private val widgetUpdater: WidgetUpdater,
    private val clock: Clock
) {
    fun observeTasks(filter: TaskFilter): Flow<List<Task>> {
        val today = LocalDate.now(clock).toEpochDay()
        return dao.observeByFilter(filter.ordinal, today, today + 6)
    }

    fun observeArchive(): Flow<List<Task>> = dao.observeArchive()

    suspend fun getTask(id: Long): Task? = dao.getById(id)

    suspend fun getActiveTasksWithReminders(): List<Task> = dao.getActiveWithReminders()

    suspend fun createTask(
        title: String,
        notes: String? = null,
        dueDate: Long? = null,
        dueTime: Int? = null,
        priority: Int = 0,
        reminderTime: Int? = null,
        reminderDate: Long? = null
    ): Long {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Title must not be blank" }
        require(dueTime == null || dueDate != null) { "dueTime requires dueDate" }
        require(reminderTime == null || dueDate != null) { "reminderTime requires dueDate" }
        require(reminderDate == null || reminderTime != null) { "reminderDate requires reminderTime" }
        val task = Task(
            title = cleanTitle,
            notes = notes,
            dueDate = dueDate,
            dueTime = dueTime,
            reminderTime = reminderTime,
            reminderDate = reminderDate,
            priority = priority,
            createdAt = clock.instant().toEpochMilli()
        )
        val id = dao.insert(task)
        scheduler.schedule(task.copy(id = id))
        widgetUpdater.requestUpdate()
        return id
    }

    suspend fun updateTask(task: Task) {
        require(task.title.isNotBlank()) { "Title must not be blank" }
        require(task.dueTime == null || task.dueDate != null) { "dueTime requires dueDate" }
        require(task.reminderTime == null || task.dueDate != null) { "reminderTime requires dueDate" }
        require(task.reminderDate == null || task.reminderTime != null) { "reminderDate requires reminderTime" }
        dao.update(task)
        if (task.isDone) scheduler.cancel(task.id) else scheduler.schedule(task)
        widgetUpdater.requestUpdate()
    }

    suspend fun completeTask(id: Long) {
        val task = dao.getById(id) ?: return
        dao.update(task.copy(isDone = true, completedAt = clock.instant().toEpochMilli()))
        scheduler.cancel(id)
        widgetUpdater.requestUpdate()
    }

    suspend fun restoreTask(id: Long) {
        val task = dao.getById(id) ?: return
        val restored = task.copy(isDone = false, completedAt = null)
        dao.update(restored)
        scheduler.schedule(restored)
        widgetUpdater.requestUpdate()
    }

    suspend fun deleteTask(id: Long) {
        val task = dao.getById(id) ?: return
        dao.delete(task)
        scheduler.cancel(id)
        widgetUpdater.requestUpdate()
    }
}
