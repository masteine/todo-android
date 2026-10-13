package dev.maksym.todo.reminders

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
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
import org.robolectric.Shadows.shadowOf
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class ReminderReceiverTest {

    private lateinit var context: Context
    private lateinit var dao: FakeTaskDao
    private lateinit var repository: TaskRepository
    private val clock: Clock = Clock.fixed(Instant.parse("2026-09-24T10:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        dao = FakeTaskDao()
        repository = TaskRepository(dao, FakeReminderScheduler(), FakeWidgetUpdater(), clock)
    }

    private fun notificationCount(): Int =
        shadowOf(context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).allNotifications.size

    @Test
    fun `an inactive task does not show a notification`() = runTest {
        val id = repository.createTask(title = "task", dueDate = 100L, dueTime = 540)
        repository.completeTask(id)

        ReminderReceiver.handle(repository, context, id, 100L, 540)

        assertEquals(0, notificationCount())
    }

    @Test
    fun `late delivery with matching extras still shows a notification`() = runTest {
        val id = repository.createTask(title = "task", dueDate = 100L, dueTime = 540)

        ReminderReceiver.handle(repository, context, id, 100L, 540)

        assertEquals(1, notificationCount())
    }

    @Test
    fun `mismatched extras from a stale alarm do not show a notification`() = runTest {
        repository.createTask(title = "task", dueDate = 100L, dueTime = 540)

        ReminderReceiver.handle(repository, context, 1L, 999L, 999)

        assertTrue(notificationCount() == 0)
    }

    @Test
    fun `an alarm for the reminderTime shows a notification, one for the dueTime does not`() = runTest {
        val id = repository.createTask(title = "task", dueDate = 100L, dueTime = 540, reminderTime = 480)

        ReminderReceiver.handle(repository, context, id, 100L, 540)
        assertEquals(0, notificationCount())

        ReminderReceiver.handle(repository, context, id, 100L, 480)
        assertEquals(1, notificationCount())
    }

    @Test
    fun `an alarm on the reminderDate shows a notification, one on the dueDate does not`() = runTest {
        val id = repository.createTask(title = "task", dueDate = 100L, reminderTime = 480, reminderDate = 98L)

        ReminderReceiver.handle(repository, context, id, 100L, 480)
        assertEquals(0, notificationCount())

        ReminderReceiver.handle(repository, context, id, 98L, 480)
        assertEquals(1, notificationCount())
    }
}
