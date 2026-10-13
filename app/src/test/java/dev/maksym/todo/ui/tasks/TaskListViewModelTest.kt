package dev.maksym.todo.ui.tasks

import app.cash.turbine.test
import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.domain.TaskFilter
import dev.maksym.todo.testutil.FakeReminderScheduler
import dev.maksym.todo.testutil.FakeTaskDao
import dev.maksym.todo.testutil.FakeWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class TaskListViewModelTest {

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
    fun `uiState reflects the active filter's tasks`() = runTest {
        val today = LocalDate.now(clock).toEpochDay()
        repository.createTask(title = "today task", dueDate = today)
        repository.createTask(title = "no date task")

        val viewModel = TaskListViewModel(repository, clock, initialFilter = TaskFilter.TODAY)

        assertEquals(setOf("today task"), viewModel.uiState.value.tasks.map { it.title }.toSet())

        viewModel.setFilter(TaskFilter.NO_DATE)

        assertEquals(setOf("no date task"), viewModel.uiState.value.tasks.map { it.title }.toSet())
    }

    @Test
    fun `completing a task removes it from the active list and emits an undo event`() = runTest {
        val viewModel = TaskListViewModel(repository, clock, initialFilter = TaskFilter.ALL_ACTIVE)
        val id = repository.createTask(title = "to complete")

        viewModel.events.test {
            viewModel.completeTask(id)
            val event = awaitItem()
            assertTrue(event is TaskListEvent.TaskCompleted)
            assertEquals(id, (event as TaskListEvent.TaskCompleted).taskId)
        }

        assertTrue(dao.tasks.getValue(id).isDone)
        assertFalse(viewModel.uiState.value.tasks.any { it.id == id })
    }

    @Test
    fun `undoComplete restores a completed task`() = runTest {
        val id = repository.createTask(title = "task")
        repository.completeTask(id)
        val viewModel = TaskListViewModel(repository, clock, initialFilter = TaskFilter.ALL_ACTIVE)

        viewModel.undoComplete(id)

        assertFalse(dao.tasks.getValue(id).isDone)
        assertTrue(viewModel.uiState.value.tasks.any { it.id == id })
    }

    @Test
    fun `uiState reports whether notifications are allowed`() = runTest {
        val denied = TaskListViewModel(repository, clock, notificationsAllowed = { false })
        val granted = TaskListViewModel(repository, clock, notificationsAllowed = { true })

        assertFalse(denied.uiState.value.notificationsAllowed)
        assertTrue(granted.uiState.value.notificationsAllowed)
    }
}
