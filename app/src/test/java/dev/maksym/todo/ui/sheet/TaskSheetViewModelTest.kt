package dev.maksym.todo.ui.sheet

import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.testutil.FakePermissionRequester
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class TaskSheetViewModelTest {

    private lateinit var dao: FakeTaskDao
    private lateinit var repository: TaskRepository
    private lateinit var permissionRequester: FakePermissionRequester
    private lateinit var viewModel: TaskSheetViewModel
    private val clock: Clock = Clock.fixed(Instant.parse("2026-09-24T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        dao = FakeTaskDao()
        repository = TaskRepository(dao, FakeReminderScheduler(), FakeWidgetUpdater(), clock)
        permissionRequester = FakePermissionRequester()
        viewModel = TaskSheetViewModel(repository, clock, permissionRequester)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `saving a blank title reports an error and does not create a task`() = runTest {
        viewModel.setTitle("   ")

        viewModel.save()

        assertTrue(viewModel.uiState.value.titleError)
        assertTrue(dao.tasks.isEmpty())
    }

    @Test
    fun `save creates a new task with the entered fields`() = runTest {
        viewModel.setTitle("Buy milk")
        viewModel.setDueToday()

        viewModel.save()

        val saved = dao.tasks.values.single()
        assertEquals("Buy milk", saved.title)
        assertEquals(LocalDate.now(clock).toEpochDay(), saved.dueDate)
    }

    @Test
    fun `startEdit loads the task and save updates it`() = runTest {
        val id = repository.createTask(title = "Original")
        val task = dao.tasks.getValue(id)

        viewModel.startEdit(task)
        viewModel.setTitle("Updated")
        viewModel.save()

        assertEquals("Updated", dao.tasks.getValue(id).title)
    }

    @Test
    fun `dismissing the edit sheet keeps a toggled priority`() = runTest {
        val id = repository.createTask(title = "task", priority = 1)
        viewModel.startEdit(dao.tasks.getValue(id))

        viewModel.togglePriority()
        viewModel.dismiss()

        assertEquals(0, dao.tasks.getValue(id).priority)

        viewModel.startEdit(dao.tasks.getValue(id))
        viewModel.togglePriority()
        viewModel.dismiss()

        assertEquals(1, dao.tasks.getValue(id).priority)
    }

    @Test
    fun `dismissing the edit sheet with a blank title leaves the task unchanged`() = runTest {
        val id = repository.createTask(title = "task")
        viewModel.startEdit(dao.tasks.getValue(id))

        viewModel.setTitle("  ")
        viewModel.togglePriority()
        viewModel.dismiss()

        assertEquals("task", dao.tasks.getValue(id).title)
        assertEquals(0, dao.tasks.getValue(id).priority)
    }

    @Test
    fun `dismissing the create sheet does not create a task`() = runTest {
        viewModel.startCreate(dueDate = null, priority = 1)
        viewModel.setTitle("task")

        viewModel.dismiss()

        assertTrue(dao.tasks.isEmpty())
    }

    @Test
    fun `clearing the due date also clears the due time`() = runTest {
        val id = repository.createTask(title = "task", dueDate = 100L, dueTime = 540)
        val task = dao.tasks.getValue(id)
        viewModel.startEdit(task)

        viewModel.clearDueDate()

        assertNull(viewModel.uiState.value.dueDate)
        assertNull(viewModel.uiState.value.dueTime)

        viewModel.save()

        val saved = dao.tasks.getValue(id)
        assertNull(saved.dueDate)
        assertNull(saved.dueTime)
    }

    @Test
    fun `delete removes the task being edited`() = runTest {
        val id = repository.createTask(title = "task")
        viewModel.startEdit(dao.tasks.getValue(id))

        viewModel.delete()

        assertTrue(dao.tasks.isEmpty())
    }

    @Test
    fun `saving a task without a time never requests the notification permission`() = runTest {
        viewModel.setTitle("task")
        viewModel.setDueToday()

        viewModel.save()

        assertEquals(0, permissionRequester.requestCount)
    }

    @Test
    fun `setting a time for the first time requests the notification permission once`() = runTest {
        viewModel.setTitle("task")
        viewModel.setDueToday()

        viewModel.setDueTime(9 * 60)
        assertEquals(1, permissionRequester.requestCount)

        viewModel.setDueTime(10 * 60)
        assertEquals(1, permissionRequester.requestCount)
    }

    @Test
    fun `save persists a reminder time separate from the due time`() = runTest {
        viewModel.setTitle("task")
        viewModel.setDueToday()
        viewModel.setDueTime(18 * 60)
        viewModel.setReminderTime(17 * 60 + 30)

        viewModel.save()

        val saved = dao.tasks.values.single()
        assertEquals(18 * 60, saved.dueTime)
        assertEquals(17 * 60 + 30, saved.reminderTime)
    }

    @Test
    fun `clearing the due date also clears the reminder time`() = runTest {
        val id = repository.createTask(title = "task", dueDate = 100L, reminderTime = 480)
        viewModel.startEdit(dao.tasks.getValue(id))

        viewModel.clearDueDate()
        viewModel.save()

        assertNull(dao.tasks.getValue(id).reminderTime)
    }

    @Test
    fun `permission is requested once when the first signal is set, whichever time sets it`() = runTest {
        viewModel.setTitle("task")
        viewModel.setDueToday()

        viewModel.setReminderTime(9 * 60)
        assertEquals(1, permissionRequester.requestCount)

        viewModel.setDueTime(10 * 60)
        assertEquals(1, permissionRequester.requestCount)
    }

    @Test
    fun `setting a signal on an undated task dates it today when the time is still ahead`() = runTest {
        viewModel.setTitle("task")

        viewModel.setReminderTime(18 * 60)
        viewModel.save()

        val saved = dao.tasks.values.single()
        assertEquals(LocalDate.now(clock).toEpochDay(), saved.dueDate)
        assertEquals(18 * 60, saved.reminderTime)
    }

    @Test
    fun `setting a time on an undated task dates it tomorrow when the time has passed`() = runTest {
        viewModel.setTitle("task")

        viewModel.setDueTime(8 * 60)

        assertEquals(LocalDate.now(clock).plusDays(1).toEpochDay(), viewModel.uiState.value.dueDate)
    }

    @Test
    fun `setting a time keeps an already chosen date`() = runTest {
        viewModel.setTitle("task")
        viewModel.setDueToday()

        viewModel.setReminderTime(8 * 60)

        assertEquals(LocalDate.now(clock).toEpochDay(), viewModel.uiState.value.dueDate)
    }

    @Test
    fun `setDueDate picks any date`() = runTest {
        viewModel.setTitle("task")
        val date = LocalDate.now(clock).plusDays(10).toEpochDay()

        viewModel.setDueDate(date)
        viewModel.save()

        assertEquals(date, dao.tasks.values.single().dueDate)
    }

    @Test
    fun `a signal keeps its own date apart from the due date`() = runTest {
        val today = LocalDate.now(clock).toEpochDay()
        viewModel.setTitle("task")
        viewModel.setDueDate(today + 5)

        viewModel.setReminderTime(19 * 60, today + 4)
        viewModel.save()

        val saved = dao.tasks.values.single()
        assertEquals(today + 5, saved.dueDate)
        assertEquals(today + 4, saved.reminderDate)
        assertEquals(19 * 60, saved.reminderTime)
    }

    @Test
    fun `a dated signal on an undated task gives the task that date`() = runTest {
        val today = LocalDate.now(clock).toEpochDay()
        viewModel.setTitle("task")

        viewModel.setReminderTime(19 * 60, today + 2)
        viewModel.save()

        val saved = dao.tasks.values.single()
        assertEquals(today + 2, saved.dueDate)
        assertEquals(today + 2, saved.reminderDate)
    }

    @Test
    fun `clearing the signal or the due date clears the reminder date`() = runTest {
        val today = LocalDate.now(clock).toEpochDay()
        viewModel.setTitle("task")
        viewModel.setDueDate(today + 5)
        viewModel.setReminderTime(19 * 60, today + 4)

        viewModel.setReminderTime(null)
        assertNull(viewModel.uiState.value.reminderDate)

        viewModel.setReminderTime(19 * 60, today + 4)
        viewModel.clearDueDate()
        assertNull(viewModel.uiState.value.reminderDate)
    }
}
