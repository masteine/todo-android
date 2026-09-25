package dev.maksym.todo.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.maksym.todo.TodoApp
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.seconds

// syncAll() reschedules the next 00:00:05 alarm too, so this is idempotent even if it fires late.
class MidnightRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as TodoApp
        val pendingResult = goAsync()
        app.container.appScope.launch {
            try {
                withTimeout(9.seconds) {
                    app.container.widgetUpdater.requestUpdate()
                    app.container.reminderScheduler.syncAll()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
