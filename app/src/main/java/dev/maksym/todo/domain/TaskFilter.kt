package dev.maksym.todo.domain

/**
 * Ordinal order is load-bearing: TaskDao.observeByFilter encodes it as a raw Int.
 */
enum class TaskFilter {
    TODAY,
    WEEK_PRIORITY,
    NO_DATE,
    ALL_ACTIVE;

    fun matches(dueDate: Long?, priority: Int, today: Long): Boolean = when (this) {
        TODAY -> dueDate != null && dueDate <= today
        // The priority flag is what marks a task as "for the week", whatever its date.
        WEEK_PRIORITY -> priority == 1
        NO_DATE -> dueDate == null
        ALL_ACTIVE -> true
    }
}
