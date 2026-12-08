package dev.maksym.todo.calendar

import android.content.ContentProvider
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.ProviderInfo
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.CalendarContract
import androidx.test.core.app.ApplicationProvider
import dev.maksym.todo.data.Task
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowContentResolver
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class GoogleTaskCalendarTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val db = SQLiteDatabase.create(null)
    private val calendar = GoogleTaskCalendar(context)
    private val task = Task(id = 17, title = "A", dueDate = LocalDate.of(2026, 10, 25).toEpochDay(), createdAt = 1)
    private var updates = 0

    @Before
    fun setUp() {
        db.execSQL("""CREATE TABLE calendars (_id INTEGER PRIMARY KEY, calendar_displayName TEXT, name TEXT,
            account_name TEXT, account_type TEXT, sync_events INTEGER, calendar_access_level INTEGER)""")
        db.execSQL("""CREATE TABLE events (_id INTEGER PRIMARY KEY, calendar_id INTEGER, deleted INTEGER DEFAULT 0,
            customAppPackage TEXT, customAppUri TEXT, uid2445 TEXT, title TEXT, description TEXT, dtstart INTEGER,
            dtend INTEGER, allDay INTEGER, eventTimezone TEXT)""")
        db.execSQL("INSERT INTO calendars VALUES (1,'Tasks','tasks','me','com.google',1,700)")
        db.execSQL("INSERT INTO calendars VALUES (2,'Local','local','me','LOCAL',1,700)")
        db.execSQL("INSERT INTO calendars VALUES (3,'Holidays','holidays','me','com.google',1,200)")
        db.execSQL("INSERT INTO calendars VALUES (4,'Inactive','inactive','me','com.google',0,700)")
        val provider = object : ContentProvider() {
            override fun onCreate() = true
            override fun getType(uri: Uri): String? = null
            override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                               selectionArgs: Array<out String>?, sortOrder: String?) =
                db.query(requireNotNull(uri.lastPathSegment), projection, selection, selectionArgs, null, null, sortOrder)
            override fun insert(uri: Uri, values: ContentValues?) =
                ContentUris.withAppendedId(uri, db.insertOrThrow(requireNotNull(uri.lastPathSegment), null, values))
            override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int {
                updates++
                return db.update(requireNotNull(uri.lastPathSegment), values, selection, selectionArgs)
            }
            override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) =
                db.delete(requireNotNull(uri.lastPathSegment), selection, selectionArgs)
        }
        provider.attachInfo(context, ProviderInfo().apply { authority = CalendarContract.AUTHORITY })
        ShadowContentResolver.registerProviderInternal(CalendarContract.AUTHORITY, provider)
    }

    @After
    fun tearDown() = db.close()

    private fun titles() = db.rawQuery("SELECT title FROM events ORDER BY _id", null).use {
        buildList { while (it.moveToNext()) add(it.getString(0)) }
    }

    private fun sync(choice: TaskCalendarChoice, tasks: List<Task>): List<Task> = runBlocking {
        val edits = mutableListOf<Task>()
        calendar.reconcile(choice, tasks) { original, updated ->
            check(original in tasks)
            edits.add(updated)
        }
        edits
    }

    @Test
    fun `mirrors only active dated tasks and never modifies personal calendar events`() {
        val choice = calendar.calendars().single()
        assertEquals(TaskCalendarChoice(1, "Tasks", "me", "tasks"), choice)
        db.execSQL("INSERT INTO events(calendar_id,title) VALUES (1,'Personal')")
        sync(choice, listOf(task, task.copy(id = 2, dueDate = null), task.copy(id = 3, isDone = true)))
        assertEquals(listOf("Personal", "A"), titles())
        sync(choice, listOf(task))
        assertEquals(0, updates)
        assertEquals(listOf("Personal", "A"), titles())

        // Simulate the sync adapter round-tripping the iCalendar UID without the Android app link.
        db.execSQL("UPDATE events SET customAppUri=NULL, customAppPackage=NULL")
        sync(choice, listOf(task.copy(title = "B", dueTime = 600)))
        assertEquals(1, updates)
        assertEquals(listOf("Personal", "B"), titles())
        sync(choice, listOf(task.copy(dueDate = null)))
        assertEquals(listOf("Personal"), titles())
        sync(choice, listOf(task))
        calendar.disconnect(choice.id)
        assertEquals(listOf("Personal"), titles())
    }

    @Test
    fun `never exports into a recycled calendar ID`() {
        val choice = calendar.calendars().single()
        db.execSQL("UPDATE calendars SET account_name='different' WHERE _id=1")
        assertThrows(IllegalStateException::class.java) { sync(choice, listOf(task)) }
        assertEquals(emptyList<String>(), titles())
    }

    @Test
    fun `imports only linked calendar edits and preserves independent changes and event duration`() {
        val choice = calendar.calendars().single()
        val original = task.copy(priority = 1, reminderTime = 480)
        sync(choice, listOf(original))
        val moved = original.copy(dueDate = original.dueDate!! + 1, dueTime = 9 * 60)
        val fields = EventFields.from(moved, ZoneId.systemDefault())
        val hour = 3_600_000L
        db.update("events", fields.copy(title = "Calendar", notes = "Calendar note", end = fields.start + hour)
            .values(), null, null)
        db.execSQL("INSERT INTO events(calendar_id,title) VALUES (1,'Personal')")

        val merged = sync(choice, listOf(original.copy(title = "TODO"))).single()
        assertEquals(moved.copy(title = "TODO", notes = "Calendar note"), merged)
        assertEquals(listOf("TODO", "Personal"), titles())
        assertEquals(emptyList<Task>(), sync(choice, listOf(merged)))
        assertEquals(1, updates)

        sync(choice, listOf(merged.copy(dueTime = 600)))
        db.rawQuery("SELECT dtend - dtstart FROM events WHERE title='TODO'", null).use {
            check(it.moveToFirst())
            assertEquals(hour, it.getLong(0))
        }
    }

    @Test
    fun `legacy calendar changes are imported once and a failed task write is safe to retry`() {
        val choice = calendar.calendars().single()
        sync(choice, listOf(task))
        context.getSharedPreferences("google_calendar", Context.MODE_PRIVATE)
            .edit().remove("linked/1/17").commit()
        db.execSQL("UPDATE events SET title='Calendar',dtstart=dtstart+86400000,dtend=dtend+86400000")
        assertThrows(IllegalStateException::class.java) {
            runBlocking { calendar.reconcile(choice, listOf(task)) { _, _ -> false } }
        }
        val edited = sync(choice, listOf(task)).single()
        assertEquals(task.copy(title = "Calendar", dueDate = task.dueDate!! + 1), edited)
        assertEquals(0, updates)
        assertEquals(emptyList<Task>(), sync(choice, listOf(edited)))
        sync(choice, listOf(edited.copy(title = "TODO")))
        assertEquals(listOf("TODO"), titles())
    }

    @Test
    fun `all-day and timed events use the right day on a daylight saving transition`() {
        val zone = ZoneId.of("Europe/Kyiv")
        val allDay = EventFields.from(task, zone)
        assertEquals("UTC", allDay.timezone)
        assertEquals(Instant.parse("2026-10-25T00:00:00Z").toEpochMilli(), allDay.start)
        assertEquals(Instant.parse("2026-10-26T00:00:00Z").toEpochMilli(), allDay.end)
        val timed = EventFields.from(task.copy(dueTime = 9 * 60), zone)
        assertEquals(zone.id, timed.timezone)
        assertEquals(Instant.parse("2026-10-25T07:00:00Z").toEpochMilli(), timed.start)
        assertEquals(Instant.parse("2026-10-25T07:30:00Z").toEpochMilli(), timed.end)
    }
}
