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
        assertEquals(true, TaskFilter.TODAY.matches(today, priority = 0, today = today, dueTime = 420, minute = 600))
    }

    @Test
    fun `WEEK_PRIORITY requires priority 1 regardless of date`() {
        assertEquals(true, TaskFilter.WEEK_PRIORITY.matches(null, priority = 1, today = today))
        assertEquals(true, TaskFilter.WEEK_PRIORITY.matches(yesterday, priority = 1, today = today))
        assertEquals(true, TaskFilter.WEEK_PRIORITY.matches(today, priority = 1, today = today))
        assertEquals(true, TaskFilter.WEEK_PRIORITY.matches(plusSix, priority = 1, today = today))
        assertEquals(true, TaskFilter.WEEK_PRIORITY.matches(plusSeven, priority = 1, today = today))
        assertEquals(false, TaskFilter.WEEK_PRIORITY.matches(today, priority = 0, today = today))
    }

    @Test
    fun `NO_DATE matches only tasks without a due date`() {
        assertEquals(true, TaskFilter.NO_DATE.matches(null, priority = 0, today = today))
        assertEquals(false, TaskFilter.NO_DATE.matches(today, priority = 0, today = today))
    }

    @Test
    fun `ALL_ACTIVE includes undated and unexpired tasks through their due minute`() {
        assertEquals(true, TaskFilter.ALL_ACTIVE.matches(null, priority = 0, today = today))
        assertEquals(true, TaskFilter.ALL_ACTIVE.matches(plusSeven, priority = 1, today = today))
        assertEquals(false, TaskFilter.ALL_ACTIVE.matches(yesterday, priority = 0, today = today))
        assertEquals(true, TaskFilter.ALL_ACTIVE.matches(today, 0, today, dueTime = null, minute = 1439))
        assertEquals(false, TaskFilter.ALL_ACTIVE.matches(today, 1, today, dueTime = 594, minute = 595))
        assertEquals(true, TaskFilter.ALL_ACTIVE.matches(today, 0, today, dueTime = 595, minute = 595))
        assertEquals(true, TaskFilter.ALL_ACTIVE.matches(today, 0, today, dueTime = 596, minute = 595))
    }
}
