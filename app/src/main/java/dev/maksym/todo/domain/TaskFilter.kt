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
        WEEK_PRIORITY -> priority == 1 && (dueDate == null || dueDate <= today + 6)
        NO_DATE -> dueDate == null
        ALL_ACTIVE -> true
    }
}
