package dev.maksym.todo.widget

import dev.maksym.todo.data.Task
import dev.maksym.todo.domain.TaskFilter
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetItemsTest {

    private val today = 19_000L

    private fun task(
        id: Long,
        title: String,
        dueDate: Long? = null,
        dueTime: Int? = null,
        priority: Int = 0,
        isDone: Boolean = false,
        createdAt: Long = 0L
    ) = Task(
        id = id,
        title = title,
        dueDate = dueDate,
        dueTime = dueTime,
        priority = priority,
        isDone = isDone,
        createdAt = createdAt
    )

    @Test
    fun `filters by the given filter and excludes done tasks`() {
        val tasks = listOf(
            task(1, "today", dueDate = today),
            task(2, "future", dueDate = today + 10),
            task(3, "done today", dueDate = today, isDone = true)
        )

        val result = widgetItems(tasks, TaskFilter.TODAY, today)

        assertEquals(listOf("today"), result.map { it.title })
    }

    @Test
    fun `sorts overdue first, then priority desc, then dueDate asc, then dueTime asc, then createdAt desc`() {
        val tasks = listOf(
            task(1, "low today", dueDate = today, priority = 0, createdAt = 1),
            task(2, "overdue", dueDate = today - 5, priority = 0, createdAt = 2),
            task(3, "high today", dueDate = today, priority = 1, createdAt = 3),
            task(4, "high today with time", dueDate = today, priority = 1, dueTime = 480, createdAt = 4),
            task(5, "high today newer", dueDate = today, priority = 1, createdAt = 5)
        )

        val result = widgetItems(tasks, TaskFilter.ALL_ACTIVE, today)

        assertEquals(
            listOf("overdue", "high today newer", "high today", "high today with time", "low today"),
            result.map { it.title }
        )
    }

    @Test
    fun `limits the number of returned items`() {
        val tasks = (1..30L).map { task(it, "task $it", dueDate = today) }

        val result = widgetItems(tasks, TaskFilter.TODAY, today, limit = 20)

        assertEquals(20, result.size)
    }
}
