package dev.maksym.todo.di

import android.content.Context
import androidx.room.Room
import dev.maksym.todo.calendar.CalendarSyncRunner
import dev.maksym.todo.data.AppDatabase
import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.reminders.AlarmReminderScheduler
import dev.maksym.todo.reminders.ReminderScheduler
import dev.maksym.todo.widget.GlanceWidgetUpdater
import dev.maksym.todo.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.time.Clock
import java.time.Instant
import java.time.ZoneId

class AppContainer(context: Context) {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val clock: Clock = SystemZoneClock()

    private val database = Room.databaseBuilder(
        context.applicationContext,
        AppDatabase::class.java,
        "todo.db"
    ).addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3, AppDatabase.MIGRATION_3_4).build()

    val widgetUpdater: WidgetUpdater = GlanceWidgetUpdater(context.applicationContext)

    val reminderScheduler: ReminderScheduler = AlarmReminderScheduler(
        context = context.applicationContext,
        repositoryProvider = { taskRepository },
        clock = clock
    )

    val calendarSync = CalendarSyncRunner(
        context.applicationContext, database.taskDao(), appScope, reminderScheduler, widgetUpdater
    )

    val taskRepository: TaskRepository = TaskRepository(
        dao = database.taskDao(),
        scheduler = reminderScheduler,
        widgetUpdater = widgetUpdater,
        clock = clock,
        syncCalendar = calendarSync::sync
    )
}

/** Zone is never cached: getZone() re-reads ZoneId.systemDefault() on every call, so a live TIMEZONE_CHANGED is picked up without recreating the clock. */
private class SystemZoneClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()
    override fun withZone(zone: ZoneId): Clock = this
    override fun instant(): Instant = Instant.now()
}
