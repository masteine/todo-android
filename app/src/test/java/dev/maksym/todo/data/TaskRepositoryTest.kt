package dev.maksym.todo.data

import dev.maksym.todo.testutil.FakeReminderScheduler
import dev.maksym.todo.testutil.FakeTaskDao
import dev.maksym.todo.testutil.FakeWidgetUpdater
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class TaskRepositoryTest {

    private lateinit var dao: FakeTaskDao
    private lateinit var scheduler: FakeReminderScheduler
    private lateinit var widgetUpdater: FakeWidgetUpdater
    private lateinit var repository: TaskRepository
    private val fixedClock: Clock = Clock.fixed(Instant.parse("2026-09-24T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        dao = FakeTaskDao()
        scheduler = FakeReminderScheduler()
        widgetUpdater = FakeWidgetUpdater()
        repository = TaskRepository(dao, scheduler, widgetUpdater, fixedClock)
    }

    @Test
    fun `createTask rejects a blank title`() = runTest {
        try {
            repository.createTask(title = "   ")
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `createTask rejects a time without a date`() = runTest {
        try {
            repository.createTask(title = "task", dueDate = null, dueTime = 540)
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun `createTask trims the title, schedules a reminder and requests a widget update`() = runTest {
        val id = repository.createTask(title = "  Buy milk  ", dueDate = 100L, dueTime = 540)

        val saved = dao.tasks.getValue(id)
        assertEquals("Buy milk", saved.title)
        assertTrue(scheduler.scheduled.contains(id))
        assertEquals(1, widgetUpdater.updateCount)
    }

    @Test
    fun `completeTask marks done, cancels the reminder and requests a widget update`() = runTest {
        val id = repository.createTask(title = "task", dueDate = 100L, dueTime = 540)

        repository.completeTask(id)

        val task = dao.tasks.getValue(id)
        assertTrue(task.isDone)
        assertEquals(fixedClock.instant().toEpochMilli(), task.completedAt)
        assertTrue(scheduler.cancelled.contains(id))
        assertEquals(2, widgetUpdater.updateCount)
    }

    @Test
    fun `restoreTask clears the done state and reschedules`() = runTest {
        val id = repository.createTask(title = "task", dueDate = 100L, dueTime = 540)
        repository.completeTask(id)

        repository.restoreTask(id)

        val task = dao.tasks.getValue(id)
        assertFalse(task.isDone)
        assertNull(task.completedAt)
        assertEquals(2, scheduler.scheduled.count { it == id })
    }

    @Test
    fun `deleteTask removes the task and cancels its reminder`() = runTest {
        val id = repository.createTask(title = "task", dueDate = 100L, dueTime = 540)

        repository.deleteTask(id)

        assertTrue(dao.tasks.isEmpty())
        assertTrue(scheduler.cancelled.contains(id))
    }

    @Test
    fun `updateTask enforces the when invariant`() = runTest {
        val id = repository.createTask(title = "task")
        val task = dao.tasks.getValue(id)

        try {
            repository.updateTask(task.copy(dueDate = null, dueTime = 540))
            fail("Expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            // expected
        }
    }
}
