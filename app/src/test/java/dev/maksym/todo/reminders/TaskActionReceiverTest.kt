package dev.maksym.todo.reminders

import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.testutil.FakeReminderScheduler
import dev.maksym.todo.testutil.FakeTaskDao
import dev.maksym.todo.testutil.FakeWidgetUpdater
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class TaskActionReceiverTest {

    private lateinit var dao: FakeTaskDao
    private lateinit var repository: TaskRepository
    private val clock: Clock = Clock.fixed(Instant.parse("2026-09-24T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        dao = FakeTaskDao()
        repository = TaskRepository(dao, FakeReminderScheduler(), FakeWidgetUpdater(), clock)
    }

    @Test
    fun `handle archives the task`() = runTest {
        val id = repository.createTask(title = "task", dueDate = 100L, dueTime = 540)

        TaskActionReceiver.handle(repository, id)

        assertTrue(dao.tasks.getValue(id).isDone)
    }
}
