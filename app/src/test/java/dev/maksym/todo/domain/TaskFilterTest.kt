package dev.maksym.todo.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class TaskFilterTest {

    private val today = 19_000L
    private val yesterday = today - 1
    private val plusSix = today + 6
    private val plusSeven = today + 7

    @Test
    fun `TODAY matches overdue and today, not future or undated`() {
        assertEquals(true, TaskFilter.TODAY.matches(yesterday, priority = 0, today = today))
        assertEquals(true, TaskFilter.TODAY.matches(today, priority = 0, today = today))
        assertEquals(false, TaskFilter.TODAY.matches(today + 1, priority = 0, today = today))
        assertEquals(false, TaskFilter.TODAY.matches(null, priority = 0, today = today))
    }

    @Test
    fun `task due today with a reminder time still matches TODAY`() {
        // dueTime is not a matches() parameter: the invariant (dueTime != null implies dueDate != null)
        // guarantees dueDate = today is enough to place such a task in TODAY.
        assertEquals(true, TaskFilter.TODAY.matches(today, priority = 0, today = today))
    }

    @Test
    fun `WEEK_PRIORITY requires priority 1 and due within today plus six, or no date`() {
        assertEquals(true, TaskFilter.WEEK_PRIORITY.matches(null, priority = 1, today = today))
        assertEquals(true, TaskFilter.WEEK_PRIORITY.matches(yesterday, priority = 1, today = today))
        assertEquals(true, TaskFilter.WEEK_PRIORITY.matches(today, priority = 1, today = today))
        assertEquals(true, TaskFilter.WEEK_PRIORITY.matches(plusSix, priority = 1, today = today))
        assertEquals(false, TaskFilter.WEEK_PRIORITY.matches(plusSeven, priority = 1, today = today))
        assertEquals(false, TaskFilter.WEEK_PRIORITY.matches(today, priority = 0, today = today))
    }

    @Test
    fun `NO_DATE matches only tasks without a due date`() {
        assertEquals(true, TaskFilter.NO_DATE.matches(null, priority = 0, today = today))
        assertEquals(false, TaskFilter.NO_DATE.matches(today, priority = 0, today = today))
    }

    @Test
    fun `ALL_ACTIVE matches everything regardless of date or priority`() {
        assertEquals(true, TaskFilter.ALL_ACTIVE.matches(null, priority = 0, today = today))
        assertEquals(true, TaskFilter.ALL_ACTIVE.matches(plusSeven, priority = 1, today = today))
        assertEquals(true, TaskFilter.ALL_ACTIVE.matches(yesterday, priority = 0, today = today))
    }
}
