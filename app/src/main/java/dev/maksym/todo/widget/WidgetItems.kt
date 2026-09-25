package dev.maksym.todo.widget

import dev.maksym.todo.data.Task
import dev.maksym.todo.domain.TaskFilter

/**
 * Mirrors TaskDao.observeByFilter's SQL ordering exactly: overdue first, priority desc,
 * dueDate asc (nulls last), dueTime asc (nulls first, SQLite's ASC default), createdAt desc.
 */
fun widgetItems(tasks: List<Task>, filter: TaskFilter, today: Long, limit: Int = 20): List<Task> =
    tasks
        .asSequence()
        .filter { !it.isDone && filter.matches(it.dueDate, it.priority, today) }
        .sortedWith(widgetComparator(today))
        .take(limit)
        .toList()

private fun widgetComparator(today: Long): Comparator<Task> = Comparator { a, b ->
    val overdueA = if (a.dueDate != null && a.dueDate < today) 0 else 1
    val overdueB = if (b.dueDate != null && b.dueDate < today) 0 else 1
    if (overdueA != overdueB) return@Comparator overdueA - overdueB

    val priorityCompare = b.priority - a.priority
    if (priorityCompare != 0) return@Comparator priorityCompare

    val dueDateA = a.dueDate ?: Long.MAX_VALUE
    val dueDateB = b.dueDate ?: Long.MAX_VALUE
    if (dueDateA != dueDateB) return@Comparator dueDateA.compareTo(dueDateB)

    val dueTimeA = a.dueTime ?: Int.MIN_VALUE
    val dueTimeB = b.dueTime ?: Int.MIN_VALUE
    if (dueTimeA != dueTimeB) return@Comparator dueTimeA.compareTo(dueTimeB)

    b.createdAt.compareTo(a.createdAt)
}
