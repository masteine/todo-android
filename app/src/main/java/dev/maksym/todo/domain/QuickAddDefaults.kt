package dev.maksym.todo.domain

data class QuickAddDefaults(
    val dueDate: Long? = null,
    val priority: Int = 0
)

fun defaultsFor(filter: TaskFilter, today: Long): QuickAddDefaults = when (filter) {
    TaskFilter.TODAY -> QuickAddDefaults(dueDate = today)
    TaskFilter.TOMORROW -> QuickAddDefaults(dueDate = today + 1)
    TaskFilter.WEEK_PRIORITY -> QuickAddDefaults(priority = 1)
    TaskFilter.NO_DATE, TaskFilter.ALL_ACTIVE -> QuickAddDefaults()
}
