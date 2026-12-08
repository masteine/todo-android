package dev.maksym.todo.widget

import dev.maksym.todo.data.Task
import dev.maksym.todo.domain.TaskFilter

// Keep the tab's persisted order when limiting rows for the launcher.
fun widgetItems(tasks: List<Task>, filter: TaskFilter, today: Long, minute: Int, limit: Int = 20): List<Task> =
    tasks.asSequence()
        .filter { !it.isDone && filter.matches(it.dueDate, it.priority, today, it.dueTime, minute) }
        .take(limit)
        .toList()
