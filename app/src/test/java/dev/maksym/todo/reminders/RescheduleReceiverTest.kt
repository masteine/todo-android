package dev.maksym.todo.reminders

import android.app.AlarmManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.testutil.FakeReminderScheduler
import dev.maksym.todo.testutil.FakeTaskDao
import dev.maksym.todo.testutil.FakeWidgetUpdater
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
class RescheduleReceiverTest {

    // Mirrors AppContainer's SystemZoneClock: zone tracks TimeZone.getDefault() live, "now" is fixed for the test.
    private class SystemZoneTestClock(private val fixedInstant: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneId.systemDefault()
        override fun withZone(zone: ZoneId): Clock = this
        override fun instant(): Instant = fixedInstant
    }

    private lateinit var context: Context
    private lateinit var alarmManager: AlarmManager
    private lateinit var dao: FakeTaskDao
    private lateinit var repository: TaskRepository
    private lateinit var scheduler: AlarmReminderScheduler
    private val clock = SystemZoneTestClock(Instant.parse("2026-09-24T05:00:00Z"))
    private val originalTimeZone: TimeZone = TimeZone.getDefault()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        dao = FakeTaskDao()
        repository = TaskRepository(dao, FakeReminderScheduler(), FakeWidgetUpdater(), clock)
        scheduler = AlarmReminderScheduler(context, { repository }, clock)
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun `TIMEZONE_CHANGED reschedules the alarm at the moment in the new zone`() = runTest {
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Kyiv"))
        val today = LocalDate.now(clock).toEpochDay()
        repository.createTask(title = "task", dueDate = today, dueTime = 20 * 60)
        scheduler.syncAll()
        val firstAlarm = shadowOf(alarmManager).nextScheduledAlarm!!.triggerAtTime

        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
        RescheduleReceiver.handle(scheduler)
        val secondAlarm = shadowOf(alarmManager).nextScheduledAlarm!!.triggerAtTime

        assertNotEquals(firstAlarm, secondAlarm)
    }
}
