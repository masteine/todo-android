package dev.maksym.todo.calendar

import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import dev.maksym.todo.data.Task
import dev.maksym.todo.reminders.reminderInstant
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.UUID

data class TaskCalendarChoice(val id: Long, val name: String, val account: String, val calendarName: String)

// Run on the serialized sync worker. Each provider write carries the same ownership check
// used to read the event, so retries never depend on a potentially recycled event row ID.
class GoogleTaskCalendar(context: Context) {
    private val resolver = context.contentResolver
    private val packageName = context.packageName
    private val prefs = context.getSharedPreferences("google_calendar", Context.MODE_PRIVATE)
    private val markerPrefix: String by lazy {
        val identity = prefs.getString("installation", null) ?: UUID.randomUUID().toString().also {
            check(prefs.edit().putString("installation", it).commit())
        }
        "todo://$packageName/$identity/tasks/"
    }

    fun calendars(): List<TaskCalendarChoice> {
        val cursor = checkNotNull(resolver.query(
            Calendars.CONTENT_URI,
            arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME, Calendars.NAME),
            "${Calendars.ACCOUNT_TYPE}=? AND ${Calendars.SYNC_EVENTS}=1 AND ${Calendars.CALENDAR_ACCESS_LEVEL}>=?",
            arrayOf("com.google", Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
            "${Calendars.ACCOUNT_NAME}, ${Calendars.CALENDAR_DISPLAY_NAME}"
        ))
        return cursor.use {
            buildList {
                while (it.moveToNext()) {
                    val account = it.getString(2)
                    add(TaskCalendarChoice(it.getLong(0), it.getString(1) ?: account, account, it.getString(3).orEmpty()))
                }
            }
        }
    }

    suspend fun reconcile(
        choice: TaskCalendarChoice,
        tasks: List<Task>,
        applyEdit: suspend (original: Task, updated: Task) -> Boolean
    ) {
        check(calendars().any {
            it.id == choice.id && it.account == choice.account && it.calendarName == choice.calendarName
        }) { "Calendar is unavailable for sync" }
        val calendarId = choice.id
        val zone = ZoneId.systemDefault()
        val active = tasks.filter { !it.isDone && it.dueDate != null }.associateBy { it.id }
        val pending = active.toMutableMap()
        for (event in ownedEvents(calendarId)) {
            val task = pending.remove(event.taskId)
            val args = eventArgs(calendarId, event)
            if (task == null) {
                resolver.delete(Events.CONTENT_URI, EVENT_BY_ID, args)
                continue
            }
            val key = baselineKey(calendarId, task.id)
            val last = prefs.getString(key, null)?.let(::JSONObject)
            val merged = event.fields.merge(task, last, zone)
            if (merged != task) check(applyEdit(task, merged)) { "Task changed during sync" }
            val updated = event.fields.withTask(merged, zone)
            val changes = updated.values(event.fields)
            if (changes.size() > 0) {
                check(resolver.update(Events.CONTENT_URI, changes, EVENT_BY_ID, args) == 1) {
                    "Calendar event changed during sync"
                }
            }
            rememberBaseline(key, merged, updated.start)
        }
        for ((id, task) in pending) {
            val fields = EventFields.from(task, zone)
            val marker = markerPrefix + id
            val values = fields.values().apply {
                put(Events.CALENDAR_ID, calendarId)
                put(Events.CUSTOM_APP_PACKAGE, packageName)
                put(Events.CUSTOM_APP_URI, marker)
                put(Events.UID_2445, marker)
            }
            checkNotNull(resolver.insert(Events.CONTENT_URI, values)) { "Calendar event insert failed" }
            rememberBaseline(baselineKey(calendarId, id), task, fields.start)
        }
        forgetMissing(calendarId, active.keys)
    }

    fun disconnect(calendarId: Long) {
        val exists = checkNotNull(resolver.query(
            Calendars.CONTENT_URI, arrayOf(Calendars._ID), "${Calendars._ID}=?",
            arrayOf(calendarId.toString()), null
        )).use { it.moveToFirst() }
        if (exists) {
            check(calendars().any { it.id == calendarId }) { "Calendar is unavailable for sync" }
            for (event in ownedEvents(calendarId)) {
                resolver.delete(Events.CONTENT_URI, EVENT_BY_ID, eventArgs(calendarId, event))
            }
        }
        forgetMissing(calendarId, emptySet())
    }

    private fun eventArgs(calendarId: Long, event: OwnedEvent): Array<String> {
        val marker = markerPrefix + event.taskId
        return arrayOf(event.rowId.toString(), calendarId.toString(), packageName, marker, marker)
    }

    private fun baselineKey(calendarId: Long, taskId: Long) = "linked/$calendarId/$taskId"

    private fun rememberBaseline(key: String, task: Task, start: Long) {
        val snapshot = JSONObject()
            .put("title", task.title)
            .put("notes", task.notes.orEmpty())
            .put("day", requireNotNull(task.dueDate))
            .put("minute", task.dueTime ?: -1)
            .put("start", start)
            .toString()
        if (prefs.getString(key, null) != snapshot) check(prefs.edit().putString(key, snapshot).commit())
    }

    private fun forgetMissing(calendarId: Long, active: Set<Long>) {
        val prefix = "linked/$calendarId/"
        val stale = prefs.all.keys.filter { it.startsWith(prefix) && it.removePrefix(prefix).toLong() !in active }
        if (stale.isEmpty()) return
        val editor = prefs.edit()
        stale.forEach { editor.remove(it) }
        check(editor.commit())
    }

    private fun ownedEvents(calendarId: Long): List<OwnedEvent> {
        // The iCalendar UID also identifies our event if a sync adapter omits app-specific fields.
        val pattern = "$markerPrefix%"
        val cursor = checkNotNull(resolver.query(
            Events.CONTENT_URI,
            arrayOf(
                Events._ID, Events.CUSTOM_APP_URI, Events.UID_2445, Events.TITLE, Events.DESCRIPTION,
                Events.DTSTART, Events.DTEND, Events.ALL_DAY, Events.EVENT_TIMEZONE
            ),
            "${Events.CALENDAR_ID}=? AND ${Events.DELETED}=0 AND " +
                "((${Events.CUSTOM_APP_PACKAGE}=? AND ${Events.CUSTOM_APP_URI} LIKE ?) OR ${Events.UID_2445} LIKE ?)",
            arrayOf(calendarId.toString(), packageName, pattern, pattern), Events._ID
        ))
        return cursor.use {
            buildList {
                while (it.moveToNext()) {
                    val id = taskId(it.getString(1)) ?: taskId(it.getString(2)) ?: continue
                    add(OwnedEvent(it.getLong(0), id, EventFields(
                        it.getString(3).orEmpty(), it.getString(4).orEmpty(), it.getLong(5),
                        it.getLong(6), it.getInt(7) != 0, it.getString(8).orEmpty()
                    )))
                }
            }
        }
    }

    private fun taskId(marker: String?): Long? =
        marker?.takeIf { it.startsWith(markerPrefix) }?.substring(markerPrefix.length)?.toLongOrNull()

    private data class OwnedEvent(val rowId: Long, val taskId: Long, val fields: EventFields)

    private companion object {
        const val EVENT_BY_ID = "${Events._ID}=? AND ${Events.CALENDAR_ID}=? AND ${Events.DELETED}=0 AND " +
            "((${Events.CUSTOM_APP_PACKAGE}=? AND ${Events.CUSTOM_APP_URI}=?) OR ${Events.UID_2445}=?)"
    }
}

internal data class EventFields(
    val title: String,
    val notes: String,
    val start: Long,
    val end: Long,
    val allDay: Boolean,
    val timezone: String
) {
    private fun localStart(zone: ZoneId) =
        Instant.ofEpochMilli(start).atZone(if (allDay) ZoneOffset.UTC else zone)

    // Keep independent edits and prefer local changes on a same-field conflict. Existing links
    // from before two-way sync have no baseline, so take their current calendar values once.
    fun merge(task: Task, last: JSONObject?, zone: ZoneId): Task {
        val local = localStart(zone)
        val day = local.toLocalDate().toEpochDay()
        val minute = if (allDay) null else local.hour * 60 + local.minute
        // A device timezone change alone should preserve the task's wall-clock deadline.
        val rescheduled = last == null || start != last.getLong("start") ||
            allDay != (last.getInt("minute") == -1)
        return task.copy(
            title = if (title.isNotBlank() && (last == null || task.title == last.getString("title"))) {
                title.trim()
            } else task.title,
            notes = if (last == null || task.notes.orEmpty() == last.getString("notes")) {
                notes.ifBlank { null }
            } else task.notes,
            dueDate = if (rescheduled && (last == null || task.dueDate == last.getLong("day"))) day else task.dueDate,
            dueTime = if (rescheduled && (last == null || (task.dueTime ?: -1) == last.getInt("minute"))) {
                minute
            } else task.dueTime
        )
    }

    fun withTask(task: Task, zone: ZoneId): EventFields {
        val desired = from(task, zone)
        if (desired.allDay != allDay) return desired
        val local = localStart(zone)
        val sameTime = local.toLocalDate().toEpochDay() == task.dueDate &&
            (allDay || local.hour * 60 + local.minute == task.dueTime)
        if (sameTime || desired.start == start) return copy(title = desired.title, notes = desired.notes)
        // Keep the calendar's chosen duration when moving an event of the same kind.
        return desired.copy(end = if (end > start) desired.start + (end - start) else end)
    }

    fun values(previous: EventFields? = null) = ContentValues().apply {
        if (title != previous?.title) put(Events.TITLE, title)
        if (notes != previous?.notes) put(Events.DESCRIPTION, notes)
        if (start != previous?.start) put(Events.DTSTART, start)
        if (end != previous?.end) put(Events.DTEND, end)
        if (allDay != previous?.allDay) put(Events.ALL_DAY, if (allDay) 1 else 0)
        if (timezone != previous?.timezone) put(Events.EVENT_TIMEZONE, timezone)
    }

    companion object {
        fun from(task: Task, zone: ZoneId): EventFields {
            val day = requireNotNull(task.dueDate)
            val time = task.dueTime
            val timezone = if (time == null) ZoneId.of("UTC") else zone
            val start = reminderInstant(day, time ?: 0, timezone)
            val end = start.plusSeconds(if (time == null) 86400L else 1800L)
            return EventFields(task.title, task.notes.orEmpty(), start.toEpochMilli(), end.toEpochMilli(),
                time == null, timezone.id)
        }
    }
}
