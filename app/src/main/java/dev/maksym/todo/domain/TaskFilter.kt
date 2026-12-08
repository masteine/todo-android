package dev.maksym.todo.domain

/**
 * Append new filters to preserve ordinals used in queries, saved positions and widget settings.
 */
enum class TaskFilter {
    TODAY,
    WEEK_PRIORITY,
    NO_DATE,
    ALL_ACTIVE,
    TOMORROW;

    fun matches(
        dueDate: Long?,
        priority: Int,
        today: Long,
        dueTime: Int? = null,
        minute: Int = 0
    ): Boolean = when (this) {
        TODAY -> dueDate != null && dueDate <= today
        TOMORROW -> dueDate == today + 1
        // The priority flag is what marks a task as "for the week", whatever its date.
        WEEK_PRIORITY -> priority == 1
        NO_DATE -> dueDate == null
        ALL_ACTIVE -> dueDate == null || dueDate > today ||
            (dueDate == today && (dueTime == null || dueTime >= minute))
    }
}
