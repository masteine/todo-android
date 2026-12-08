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

        val result = widgetItems(tasks, TaskFilter.TODAY, today, minute = 0)

        assertEquals(listOf("today"), result.map { it.title })
    }

    @Test
    fun `keeps tab order for current entries and excludes passed deadlines`() {
        val tasks = listOf(
            task(1, "undated"),
            task(2, "yesterday", dueDate = today - 1),
            task(3, "passed minute", dueDate = today, dueTime = 480),
            task(4, "future priority", dueDate = today + 2, priority = 1),
            task(5, "current minute", dueDate = today, dueTime = 481),
            task(6, "today", dueDate = today)
        )

        val result = widgetItems(tasks, TaskFilter.ALL_ACTIVE, today, minute = 481)

        assertEquals(listOf("undated", "future priority", "current minute", "today"), result.map { it.title })
    }

    @Test
    fun `limits the number of returned items`() {
        val tasks = (1..30L).map { task(it, "task $it", dueDate = today) }

        val result = widgetItems(tasks, TaskFilter.TODAY, today, minute = 0, limit = 20)

        assertEquals(20, result.size)
    }
}
