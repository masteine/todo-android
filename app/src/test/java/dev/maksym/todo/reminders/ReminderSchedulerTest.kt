package dev.maksym.todo.reminders

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.testutil.FakeTaskDao
import dev.maksym.todo.testutil.FakeWidgetUpdater
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class ReminderSchedulerTest {

    private lateinit var context: Context
    private lateinit var alarmManager: AlarmManager
    private lateinit var shadowAlarmManager: ShadowAlarmManager
    private lateinit var dao: FakeTaskDao
    private lateinit var repository: TaskRepository
    private lateinit var scheduler: AlarmReminderScheduler
    private val clock: Clock = Clock.fixed(Instant.parse("2026-09-24T05:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        shadowAlarmManager = shadowOf(alarmManager)
        dao = FakeTaskDao()
        repository = TaskRepository(dao, NoOpReminderScheduler(), FakeWidgetUpdater(), clock)
        scheduler = AlarmReminderScheduler(context, { repository }, clock)
    }

    @Test
    fun `schedule sets an exact alarm for a future reminder`() = runTest {
        val id = repository.createTask(title = "task", dueDate = LocalDate.now(clock).toEpochDay(), dueTime = 20 * 60)
        val task = dao.tasks.getValue(id)

        scheduler.schedule(task)

        assertNotNull(shadowAlarmManager.nextScheduledAlarm)
    }

    @Test
    fun `schedule does nothing for a past reminder`() = runTest {
        val id = repository.createTask(
            title = "task",
            dueDate = LocalDate.now(clock).toEpochDay() - 1,
            dueTime = 0
        )
        val task = dao.tasks.getValue(id)

        scheduler.schedule(task)

        assertNull(shadowAlarmManager.nextScheduledAlarm)
    }

    @Test
    fun `cancel removes a scheduled alarm`() = runTest {
        val id = repository.createTask(title = "task", dueDate = LocalDate.now(clock).toEpochDay(), dueTime = 20 * 60)
        val task = dao.tasks.getValue(id)
        scheduler.schedule(task)
        assertNotNull(shadowAlarmManager.nextScheduledAlarm)

        scheduler.cancel(id)

        assertNull(shadowAlarmManager.nextScheduledAlarm)
    }

    @Test
    fun `syncAll_isIdempotent schedules the same alarms when run twice`() = runTest {
        repository.createTask(title = "task1", dueDate = LocalDate.now(clock).toEpochDay(), dueTime = 20 * 60)
        repository.createTask(title = "task2", dueDate = LocalDate.now(clock).toEpochDay(), dueTime = 21 * 60)

        scheduler.syncAll()
        val countAfterFirst = shadowAlarmManager.scheduledAlarms.size

        scheduler.syncAll()
        val countAfterSecond = shadowAlarmManager.scheduledAlarms.size

        assertEquals(countAfterFirst, countAfterSecond)
    }

    @Config(sdk = [31])
    @Test
    fun `falls back to an inexact alarm when exact alarms are not permitted on API 31`() = runTest {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        val id = repository.createTask(title = "task", dueDate = LocalDate.now(clock).toEpochDay(), dueTime = 20 * 60)
        val task = dao.tasks.getValue(id)

        scheduler.schedule(task)

        val nextAlarm = shadowAlarmManager.nextScheduledAlarm
        assertNotNull(nextAlarm)
        assertEquals(AlarmManager.RTC_WAKEUP, nextAlarm!!.type)
    }

    @Test
    fun `reminderTime overrides dueTime for when the alarm fires`() = runTest {
        val today = LocalDate.now(clock).toEpochDay()
        val id = repository.createTask(title = "task", dueDate = today, dueTime = 22 * 60, reminderTime = 20 * 60)

        scheduler.schedule(dao.tasks.getValue(id))

        val expected = reminderInstant(today, 20 * 60, clock.zone).toEpochMilli()
        assertEquals(expected, shadowAlarmManager.nextScheduledAlarm!!.triggerAtTime)
    }

    @Test
    fun `reminderTime alone schedules an alarm without a dueTime`() = runTest {
        val today = LocalDate.now(clock).toEpochDay()
        val id = repository.createTask(title = "task", dueDate = today, reminderTime = 20 * 60)

        scheduler.schedule(dao.tasks.getValue(id))

        val expected = reminderInstant(today, 20 * 60, clock.zone).toEpochMilli()
        assertEquals(expected, shadowAlarmManager.nextScheduledAlarm!!.triggerAtTime)
    }

    @Test
    fun `syncAll schedules tasks that only have a reminderTime`() = runTest {
        repository.createTask(title = "task", dueDate = LocalDate.now(clock).toEpochDay(), reminderTime = 20 * 60)

        scheduler.syncAll()

        assertNotNull(shadowAlarmManager.nextScheduledAlarm)
    }

    @Test
    fun `reminderDate moves the alarm to a day before the due date`() = runTest {
        val today = LocalDate.now(clock).toEpochDay()
        val id = repository.createTask(
            title = "task",
            dueDate = today + 3,
            dueTime = 10 * 60,
            reminderTime = 20 * 60,
            reminderDate = today + 2
        )

        scheduler.schedule(dao.tasks.getValue(id))

        val expected = reminderInstant(today + 2, 20 * 60, clock.zone).toEpochMilli()
        assertEquals(expected, shadowAlarmManager.nextScheduledAlarm!!.triggerAtTime)
    }
}
