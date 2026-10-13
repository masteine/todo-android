package dev.maksym.todo.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import dev.maksym.todo.data.Task
import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.widget.MidnightRefreshReceiver
import java.time.Clock
import java.time.Instant

interface ReminderScheduler {
    fun schedule(task: Task)
    fun cancel(taskId: Long)
    suspend fun syncAll()
}

class NoOpReminderScheduler : ReminderScheduler {
    override fun schedule(task: Task) = Unit
    override fun cancel(taskId: Long) = Unit
    override suspend fun syncAll() = Unit
}

class AlarmReminderScheduler(
    private val context: Context,
    // A provider, not a direct reference: AppContainer wires TaskRepository and this scheduler
    // into each other, so the repository isn't constructed yet when this class is.
    private val repositoryProvider: () -> TaskRepository,
    private val clock: Clock
) : ReminderScheduler {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    override fun schedule(task: Task) {
        cancel(task.id)
        val signalDate = task.signalDate ?: return
        val signalTime = task.signalTime ?: return
        if (task.isDone) return
        val instant = reminderInstant(signalDate, signalTime, clock.zone)
        if (!instant.isAfter(clock.instant())) return
        val pendingIntent = reminderPendingIntent(task.id, signalDate, signalTime)
        scheduleAt(pendingIntent, instant.toEpochMilli())
    }

    override fun cancel(taskId: Long) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            reminderIntent(taskId),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }

    override suspend fun syncAll() {
        val now = clock.instant()
        for (task in repositoryProvider().getActiveTasksWithReminders()) {
            val signalDate = task.signalDate ?: continue
            val signalTime = task.signalTime ?: continue
            val instant = reminderInstant(signalDate, signalTime, clock.zone)
            if (instant.isAfter(now)) {
                scheduleAt(reminderPendingIntent(task.id, signalDate, signalTime), instant.toEpochMilli())
            } else {
                cancel(task.id)
            }
        }
        scheduleMidnightRefresh(now)
    }

    private fun scheduleMidnightRefresh(now: Instant) {
        val instant = nextMidnightRefresh(now, clock.zone)
        scheduleAt(midnightPendingIntent(), instant.toEpochMilli())
    }

    private fun scheduleAt(pendingIntent: PendingIntent, triggerAtMillis: Long) {
        try {
            // Before API 31 exact alarms need no special permission.
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    private fun reminderIntent(taskId: Long, dueDate: Long? = null, dueTime: Int? = null): Intent =
        Intent(context, ReminderReceiver::class.java).apply {
            data = Uri.parse("todo://task/$taskId/remind")
            putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
            if (dueDate != null) putExtra(ReminderReceiver.EXTRA_DUE_DATE, dueDate)
            if (dueTime != null) putExtra(ReminderReceiver.EXTRA_DUE_TIME, dueTime)
        }

    private fun reminderPendingIntent(taskId: Long, dueDate: Long, dueTime: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            reminderIntent(taskId, dueDate, dueTime),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

    private fun midnightPendingIntent(): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, MidnightRefreshReceiver::class.java).apply { data = Uri.parse("todo://midnight") },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
}
