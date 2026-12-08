package dev.maksym.todo.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dev.maksym.todo.TodoApp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

// Handles BOOT_COMPLETED, MY_PACKAGE_REPLACED, TIMEZONE_CHANGED, TIME_SET, and the
// exact-alarm-permission-granted broadcast — all cases where alarms may be gone or stale
// with no other signal, so a full syncAll() is the only reliable fix.
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "onReceive: ${intent.action}, resyncing alarms")
        val app = context.applicationContext as TodoApp
        val pendingResult = goAsync()
        app.container.appScope.launch {
            try {
                withTimeout(9.seconds) {
                    handle(app.container.reminderScheduler)
                    app.container.calendarSync.sync()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "RescheduleReceiver"

        suspend fun handle(scheduler: ReminderScheduler) {
            scheduler.syncAll()
        }
    }
}
