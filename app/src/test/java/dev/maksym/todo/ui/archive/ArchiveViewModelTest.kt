package dev.maksym.todo.ui.archive

import app.cash.turbine.test
import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.testutil.FakeReminderScheduler
import dev.maksym.todo.testutil.FakeTaskDao
import dev.maksym.todo.testutil.FakeWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class ArchiveViewModelTest {

    private lateinit var dao: FakeTaskDao
    private lateinit var repository: TaskRepository
    private val clock: Clock = Clock.fixed(Instant.parse("2026-09-24T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        dao = FakeTaskDao()
        repository = TaskRepository(dao, FakeReminderScheduler(), FakeWidgetUpdater(), clock)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `archive lists completed tasks and updates after restore`() = runTest {
        val id = repository.createTask(title = "done task")
        repository.completeTask(id)
        val viewModel = ArchiveViewModel(repository)

        viewModel.archive.test {
            val initial = awaitItem()
            assertTrue(initial.any { it.id == id })

            viewModel.restore(id)

            val afterRestore = awaitItem()
            assertTrue(afterRestore.none { it.id == id })
        }
    }

    @Test
    fun `delete removes the task from the archive`() = runTest {
        val id = repository.createTask(title = "done task")
        repository.completeTask(id)
        val viewModel = ArchiveViewModel(repository)

        viewModel.archive.test {
            awaitItem()
            viewModel.delete(id)
            val afterDelete = awaitItem()
            assertTrue(afterDelete.none { it.id == id })
        }
    }
}
