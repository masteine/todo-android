package dev.maksym.todo.data

import dev.maksym.todo.domain.TaskFilter
import dev.maksym.todo.reminders.ReminderScheduler
import dev.maksym.todo.widget.WidgetUpdater
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class TaskRepository(
    private val dao: TaskDao,
    private val scheduler: ReminderScheduler,
    private val widgetUpdater: WidgetUpdater,
    private val clock: Clock,
    private val syncCalendar: suspend () -> Unit = {}
) {
    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeTasks(filter: TaskFilter): Flow<List<Task>> = flow {
        while (true) {
            val now = LocalDateTime.now(clock)
            val minute = now.truncatedTo(ChronoUnit.MINUTES)
            emit(if (filter == TaskFilter.ALL_ACTIVE) minute else now.toLocalDate().atStartOfDay())
            delay(Duration.between(now, minute.plusMinutes(1)).toMillis().coerceAtLeast(1))
        }
    }.distinctUntilChanged().flatMapLatest { time ->
        dao.observeByFilter(filter.ordinal, time.toLocalDate().toEpochDay(), time.hour * 60 + time.minute)
    }

    suspend fun moveTask(filter: TaskFilter, taskId: Long, offset: Int) {
        val now = LocalDateTime.now(clock)
        dao.moveTask(filter.ordinal, now.toLocalDate().toEpochDay(), now.hour * 60 + now.minute, taskId, offset)
        widgetUpdater.requestUpdate()
    }

    suspend fun moveTaskTo(filter: TaskFilter, taskId: Long, targetId: Long) {
        val now = LocalDateTime.now(clock)
        dao.moveTaskTo(filter.ordinal, now.toLocalDate().toEpochDay(), now.hour * 60 + now.minute, taskId, targetId)
        widgetUpdater.requestUpdate()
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
        refreshAfterChange()
        return id
    }

    suspend fun updateTask(task: Task, original: Task? = null) {
        require(task.title.isNotBlank()) { "Title must not be blank" }
        require(task.dueTime == null || task.dueDate != null) { "dueTime requires dueDate" }
        require(task.reminderTime == null || task.dueDate != null) { "reminderTime requires dueDate" }
        require(task.reminderDate == null || task.reminderTime != null) { "reminderDate requires reminderTime" }
        val saved = if (original == null) {
            dao.update(task)
            task
        } else {
            dao.saveSheetEdit(original, task) ?: return
        }
        if (saved.isDone) scheduler.cancel(saved.id) else scheduler.schedule(saved)
        refreshAfterChange()
    }

    suspend fun completeTask(id: Long) {
        val task = dao.getById(id) ?: return
        dao.update(task.copy(isDone = true, completedAt = clock.instant().toEpochMilli()))
        scheduler.cancel(id)
        refreshAfterChange()
    }

    suspend fun restoreTask(id: Long) {
        val task = dao.getById(id) ?: return
        val restored = task.copy(isDone = false, completedAt = null)
        dao.update(restored)
        scheduler.schedule(restored)
        refreshAfterChange()
    }

    suspend fun deleteTask(id: Long) {
        val task = dao.getById(id) ?: return
        dao.delete(task)
        scheduler.cancel(id)
        refreshAfterChange()
    }

    private suspend fun refreshAfterChange() {
        widgetUpdater.requestUpdate()
        syncCalendar()
    }
}
