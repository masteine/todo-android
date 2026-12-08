package dev.maksym.todo.calendar

import android.Manifest
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.util.Log
import dev.maksym.todo.TodoApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The system watches the provider even when TODO's process is gone. */
class CalendarChangeService : JobService() {
    private var running: Job? = null
    private val container get() = (application as TodoApp).container

    private fun enabled() = container.calendarSync.selectedCalendarId.value != null && hasAccess(this)

    override fun onStartJob(params: JobParameters): Boolean {
        if (!enabled()) return false
        running = container.appScope.launch(Dispatchers.Main) {
            container.calendarSync.sync()
            running = null
            // Replacing the running job transfers changes received during sync to the new watch.
            // A successful replacement also finishes this job.
            if (!enabled()) jobFinished(params, false)
            else if (!schedule(this@CalendarChangeService)) jobFinished(params, true)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean {
        val interrupted = running ?: return false
        running = null
        interrupted.cancel()
        return enabled()
    }

    companion object {
        private const val JOB_ID = 0x544F444F

        fun updateRegistration(context: Context, selected: Boolean) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            val registered = scheduler.getPendingJob(JOB_ID) != null
            if (selected && hasAccess(context)) {
                if (!registered) schedule(context)
            } else if (registered) {
                scheduler.cancel(JOB_ID)
            }
        }

        private fun hasAccess(context: Context) =
            context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED &&
                context.checkSelfPermission(Manifest.permission.WRITE_CALENDAR) == PackageManager.PERMISSION_GRANTED

        private fun schedule(context: Context): Boolean {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return false
            // Some providers notify the authority itself instead of the changed event URI.
            val trigger = JobInfo.TriggerContentUri(
                CalendarContract.CONTENT_URI,
                JobInfo.TriggerContentUri.FLAG_NOTIFY_FOR_DESCENDANTS
            )
            val watch = JobInfo.Builder(JOB_ID, ComponentName(context, CalendarChangeService::class.java))
                .addTriggerContentUri(trigger)
                .setTriggerContentUpdateDelay(2_000)
                .setTriggerContentMaxDelay(15_000)
                .build()
            return try {
                scheduler.schedule(watch) == JobScheduler.RESULT_SUCCESS
            } catch (failure: RuntimeException) {
                Log.w("CalendarSync", "Cannot watch calendar changes (${failure.javaClass.simpleName})")
                false
            }
        }
    }
}
