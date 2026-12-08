package dev.maksym.todo.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuickAddDefaultsTest {

    private val today = 19_000L

    @Test
    fun `TODAY defaults to due date today, normal priority`() {
        val defaults = defaultsFor(TaskFilter.TODAY, today)
        assertEquals(today, defaults.dueDate)
        assertEquals(0, defaults.priority)
    }

    @Test
    fun `TOMORROW defaults to the next calendar day at normal priority`() {
        assertEquals(QuickAddDefaults(dueDate = today + 1), defaultsFor(TaskFilter.TOMORROW, today))
    }

    @Test
    fun `WEEK_PRIORITY defaults to high priority without a date`() {
        val defaults = defaultsFor(TaskFilter.WEEK_PRIORITY, today)
        assertNull(defaults.dueDate)
        assertEquals(1, defaults.priority)
    }

    @Test
    fun `NO_DATE defaults to no date and normal priority`() {
        val defaults = defaultsFor(TaskFilter.NO_DATE, today)
        assertNull(defaults.dueDate)
        assertEquals(0, defaults.priority)
    }

    @Test
    fun `ALL_ACTIVE defaults to no date and normal priority`() {
        val defaults = defaultsFor(TaskFilter.ALL_ACTIVE, today)
        assertNull(defaults.dueDate)
        assertEquals(0, defaults.priority)
    }
}
