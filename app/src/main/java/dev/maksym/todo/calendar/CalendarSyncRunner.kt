package dev.maksym.todo.calendar

import android.content.Context
import android.util.Log
import dev.maksym.todo.data.TaskDao
import dev.maksym.todo.reminders.ReminderScheduler
import dev.maksym.todo.widget.WidgetUpdater
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class CalendarSyncStatus { IDLE, SYNCING, ERROR }

class CalendarSyncRunner(
    private val context: Context,
    private val dao: TaskDao,
    private val scope: CoroutineScope,
    private val reminders: ReminderScheduler,
    private val widgets: WidgetUpdater
) {
    private val provider = GoogleTaskCalendar(context)
    private val prefs = context.getSharedPreferences("google_calendar", Context.MODE_PRIVATE)
    private val lock = Mutex()
    private val selected = MutableStateFlow(selection()?.id)
    val selectedCalendarId = selected.asStateFlow()
    private val syncStatus = MutableStateFlow(CalendarSyncStatus.IDLE)
    val status = syncStatus.asStateFlow()

    suspend fun calendars(): List<TaskCalendarChoice> = withContext(Dispatchers.IO) { provider.calendars() }

    fun select(calendar: TaskCalendarChoice?) {
        val editor = prefs.edit()
        if (calendar == null) editor.remove(SELECTED) else editor.putLong(SELECTED, calendar.id)
        editor.putString(ACCOUNT, calendar?.account)
        editor.putString(NAME, calendar?.calendarName)
        editor.apply()
        selected.value = calendar?.id
        requestSync()
    }

    fun requestSync() {
        scope.launch { sync() }
    }

    suspend fun sync() = withContext(Dispatchers.IO) {
        lock.withLock {
            val target = selection()
            CalendarChangeService.updateRegistration(context, target != null)
            val managed = prefs.getStringSet(MANAGED, emptySet()).orEmpty().toMutableSet()
            if (target == null && managed.isEmpty()) return@withLock
            syncStatus.value = CalendarSyncStatus.SYNCING
            try {
                if (target != null) {
                    // Persist ownership before writing events so an interrupted switch can resume.
                    if (managed.add(target.id.toString())) storeManaged(managed)
                    syncTasks(target)
                }
                for (id in managed.toList()) {
                    if (id == target?.id?.toString()) continue
                    provider.disconnect(id.toLong())
                    managed.remove(id)
                    storeManaged(managed)
                }
                syncStatus.value = CalendarSyncStatus.IDLE
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Log.w("CalendarSync", "Calendar synchronization failed (${failure.javaClass.simpleName})")
                syncStatus.value = CalendarSyncStatus.ERROR
            }
        }
    }

    private suspend fun syncTasks(target: TaskCalendarChoice) {
        var changed = false
        try {
            provider.reconcile(target, dao.getActiveDatedTasks()) { original, updated ->
                // Bypass the repository's outbound sync while holding the sync lock.
                if (target != selection() || !dao.applyCalendarEdit(original, updated)) return@reconcile false
                changed = true
                reminders.schedule(updated)
                true
            }
        } finally {
            if (changed) widgets.requestUpdate()
        }
    }

    private fun selection(): TaskCalendarChoice? {
        val values = prefs.all
        val id = values[SELECTED] as? Long ?: return null
        val account = values[ACCOUNT] as? String ?: return null
        val name = values[NAME] as? String ?: return null
        return TaskCalendarChoice(id = id, name = name, account = account, calendarName = name)
    }

    private fun storeManaged(ids: Set<String>) {
        check(prefs.edit().putStringSet(MANAGED, ids.toSet()).commit()) { "Cannot persist managed calendars" }
    }

    private companion object {
        const val SELECTED = "selectedCalendarId"
        const val ACCOUNT = "selectedCalendarAccount"
        const val NAME = "selectedCalendarName"
        const val MANAGED = "managedCalendarIds"
    }
}
