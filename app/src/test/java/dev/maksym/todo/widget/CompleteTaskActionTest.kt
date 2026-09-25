package dev.maksym.todo.widget

import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.testutil.FakeReminderScheduler
import dev.maksym.todo.testutil.FakeTaskDao
import dev.maksym.todo.testutil.FakeWidgetUpdater
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class CompleteTaskActionTest {

    private lateinit var dao: FakeTaskDao
    private lateinit var repository: TaskRepository
    private lateinit var scheduler: FakeReminderScheduler
    private lateinit var widgetUpdater: FakeWidgetUpdater
    private val clock: Clock = Clock.fixed(Instant.parse("2026-09-24T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        dao = FakeTaskDao()
        scheduler = FakeReminderScheduler()
        widgetUpdater = FakeWidgetUpdater()
        repository = TaskRepository(dao, scheduler, widgetUpdater, clock)
    }

    @Test
    fun `handle marks the task done and requests exactly one widget update`() = runTest {
        val id = repository.createTask(title = "task")
        val updateCountBefore = widgetUpdater.updateCount

        CompleteTaskAction.handle(repository, scheduler, id)

        assertTrue(dao.tasks.getValue(id).isDone)
        assertEquals(updateCountBefore + 1, widgetUpdater.updateCount)
    }
}
