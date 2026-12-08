package dev.maksym.todo.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.maksym.todo.domain.TaskFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TaskDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: TaskDao

    private val today = 19_000L

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.taskDao()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun task(
        title: String,
        dueDate: Long? = null,
        dueTime: Int? = null,
        priority: Int = 0,
        createdAt: Long = 0L
    ) = Task(title = title, dueDate = dueDate, dueTime = dueTime, priority = priority, createdAt = createdAt)

    @Test
    fun `sheet and calendar edits preserve each other's changes and ignore stale imports`() = runBlocking {
        val id = dao.insert(task("Task", dueDate = today))
        val original = dao.getById(id)!!
        val moved = original.copy(dueDate = today + 1, dueTime = 540)
        assertTrue(dao.applyCalendarEdit(original, moved))
        dao.saveSheetEdit(original, original.copy(title = "Edited"))
        assertEquals(false, dao.applyCalendarEdit(moved, original))
        assertEquals(moved.copy(title = "Edited"), dao.getById(id))
    }

    @Test
    fun `TODAY filter includes overdue and today, excludes future and undated`() = runBlocking {
        dao.insert(task("overdue", dueDate = today - 1))
        dao.insert(task("today", dueDate = today))
        dao.insert(task("future", dueDate = today + 1))
        dao.insert(task("undated"))

        val result = dao.observeByFilter(TaskFilter.TODAY.ordinal, today).first()

        assertEquals(setOf("overdue", "today"), result.map { it.title }.toSet())
    }

    @Test
    fun `task due today with a reminder time is included in TODAY`() = runBlocking {
        dao.insert(task("with time", dueDate = today, dueTime = 9 * 60))

        val result = dao.observeByFilter(TaskFilter.TODAY.ordinal, today).first()

        assertEquals(listOf("with time"), result.map { it.title })
    }

    @Test
    fun `TOMORROW shows only unfinished tasks due on the next calendar day`() = runBlocking {
        dao.insert(task("today", dueDate = today))
        dao.insert(task("tomorrow morning", dueDate = today + 1, dueTime = 8 * 60))
        dao.insert(task("tomorrow all day", dueDate = today + 1))
        dao.insert(task("done tomorrow", dueDate = today + 1).copy(isDone = true))
        dao.insert(task("day after tomorrow", dueDate = today + 2, priority = 1))
        dao.insert(task("without date"))

        val result = dao.observeByFilter(TaskFilter.TOMORROW.ordinal, today, minute = 23 * 60).first()

        assertEquals(setOf("tomorrow morning", "tomorrow all day"), result.map { it.title }.toSet())
    }

    @Test
    fun `WEEK_PRIORITY includes every priority task regardless of date`() = runBlocking {
        dao.insert(task("priority today", dueDate = today, priority = 1))
        dao.insert(task("priority plus six", dueDate = today + 6, priority = 1))
        dao.insert(task("priority plus seven", dueDate = today + 7, priority = 1))
        dao.insert(task("priority no date", priority = 1))
        dao.insert(task("normal priority", dueDate = today))

        val result = dao.observeByFilter(TaskFilter.WEEK_PRIORITY.ordinal, today).first()

        assertEquals(
            setOf("priority today", "priority plus six", "priority plus seven", "priority no date"),
            result.map { it.title }.toSet()
        )
    }

    @Test
    fun `NO_DATE filter returns only undated tasks`() = runBlocking {
        dao.insert(task("undated"))
        dao.insert(task("dated", dueDate = today))

        val result = dao.observeByFilter(TaskFilter.NO_DATE.ordinal, today).first()

        assertEquals(listOf("undated"), result.map { it.title })
    }

    @Test
    fun `ALL_ACTIVE shows upcoming, undated and all-day tasks until their deadlines pass`() = runBlocking {
        dao.insert(task("past day", dueDate = today - 1))
        dao.insert(task("past minute", dueDate = today, dueTime = 599))
        dao.insert(task("now", dueDate = today, dueTime = 600))
        dao.insert(task("all day", dueDate = today).copy(reminderTime = 400))
        dao.insert(task("future", dueDate = today + 1))
        dao.insert(task("undated"))

        val filter = TaskFilter.ALL_ACTIVE.ordinal
        fun names(tasks: List<Task>) = tasks.map { it.title }.toSet()
        assertEquals(setOf("now", "all day", "future", "undated"), names(dao.observeByFilter(filter, today, 600).first()))
        assertEquals(setOf("all day", "future", "undated"), names(dao.observeByFilter(filter, today, 601).first()))
        assertEquals(setOf("future", "undated"), names(dao.observeByFilter(filter, today + 1, 0).first()))
    }

    @Test
    fun `moves persist independently per tab and newly visible tasks follow ranked tasks`() = runBlocking {
        val first = dao.insert(task("first", dueDate = today, createdAt = 3))
        val second = dao.insert(task("second", dueDate = today, createdAt = 2))
        val third = dao.insert(task("third", dueDate = today, createdAt = 1))
        val all = TaskFilter.ALL_ACTIVE.ordinal
        val day = TaskFilter.TODAY.ordinal
        suspend fun order(filter: Int) = dao.observeByFilter(filter, today).first().map { it.id }

        dao.moveTask(all, today, 0, first, -1)
        assertTrue(dao.tabPositions(all).isEmpty())
        dao.moveTask(all, today, 0, second, -1)
        assertEquals(listOf(second, first, third), order(all))
        assertEquals(listOf(first, second, third), order(day))

        val later = dao.insert(task("new", dueDate = today, priority = 1))
        assertEquals(listOf(second, first, third, later), order(all))
        assertEquals(listOf(later, first, second, third), order(day))
        dao.update(dao.getById(first)!!.copy(isDone = true))
        dao.moveTask(all, today, 0, third, -1)
        dao.update(dao.getById(first)!!.copy(isDone = false))
        assertEquals(listOf(third, first, second, later), order(all))
        dao.delete(dao.getById(second)!!)
        assertTrue(dao.tabPositions(all).none { it.taskId == second })
    }

    @Test
    fun `drop moves to target index in either direction and ignores a target that left the tab`() = runBlocking {
        val all = TaskFilter.ALL_ACTIVE.ordinal
        val day = TaskFilter.TODAY.ordinal
        val ids = (0..4).map { dao.insert(task("item $it", dueDate = today, createdAt = 5L - it)) }
        val (a, b, c, d, e) = ids
        suspend fun visible(tab: Int) = dao.orderedTaskIds(tab, today, 0)

        dao.moveTaskTo(all, today, 0, a, e)
        assertEquals(listOf(b, c, d, e, a), visible(all))
        dao.update(dao.getById(c)!!.copy(isDone = true))
        dao.moveTaskTo(all, today, 0, a, c)
        assertEquals(listOf(b, d, e, a), visible(all))
        dao.moveTaskTo(all, today, 0, a, b)
        assertEquals(listOf(a, b, d, e), visible(all))
        dao.update(dao.getById(c)!!.copy(isDone = false))
        assertEquals(listOf(a, c, b, d, e), visible(all))
        assertEquals(ids, visible(day))
    }

    @Test
    fun `existing version 3 tasks survive upgrade and can be reordered`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "task-tab-order-migration.db"
        context.deleteDatabase(name)
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { legacy ->
                legacy.execSQL("""CREATE TABLE tasks (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, title TEXT NOT NULL, notes TEXT,
                    dueDate INTEGER, dueTime INTEGER, reminderTime INTEGER, reminderDate INTEGER,
                    priority INTEGER NOT NULL, isDone INTEGER NOT NULL, completedAt INTEGER, createdAt INTEGER NOT NULL
                )""")
                legacy.execSQL("CREATE INDEX index_tasks_isDone_dueDate ON tasks(isDone, dueDate)")
                legacy.execSQL("INSERT INTO tasks(title,priority,isDone,createdAt) VALUES ('older',0,0,1), ('newer',0,0,2)")
                legacy.version = 3
            }
            fun open() = Room.databaseBuilder(context, AppDatabase::class.java, name)
                .allowMainThreadQueries().addMigrations(AppDatabase.MIGRATION_3_4).build()
            val tab = TaskFilter.NO_DATE.ordinal
            val migrated = open()
            try {
                val dao = migrated.taskDao()
                val tasks = dao.observeByFilter(tab, today).first()
                assertEquals(listOf("newer", "older"), tasks.map { it.title })
                dao.moveTask(tab, today, 0, tasks.last().id, -1)
            } finally {
                migrated.close()
            }
            val reopened = open()
            try {
                assertEquals(listOf("older", "newer"), reopened.taskDao().observeByFilter(tab, today).first().map { it.title })
            } finally {
                reopened.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test
    fun `done tasks are excluded from active filters`() = runBlocking {
        val id = dao.insert(task("done", dueDate = today))
        dao.update(dao.getById(id)!!.copy(isDone = true, completedAt = 100L))

        val result = dao.observeByFilter(TaskFilter.ALL_ACTIVE.ordinal, today).first()

        assertTrue(result.isEmpty())
    }

    @Test
    fun `archive orders completed tasks by completedAt descending`() = runBlocking {
        val id1 = dao.insert(task("first done"))
        val id2 = dao.insert(task("second done"))
        dao.update(dao.getById(id1)!!.copy(isDone = true, completedAt = 100L))
        dao.update(dao.getById(id2)!!.copy(isDone = true, completedAt = 200L))

        val archive = dao.observeArchive().first()

        assertEquals(listOf("second done", "first done"), archive.map { it.title })
    }

    @Test
    fun `overdue then higher priority sort before the rest`() = runBlocking {
        dao.insert(task("low priority today", dueDate = today, priority = 0, createdAt = 1))
        dao.insert(task("overdue", dueDate = today - 5, priority = 0, createdAt = 2))
        dao.insert(task("high priority today", dueDate = today, priority = 1, createdAt = 3))

        val result = dao.observeByFilter(TaskFilter.TODAY.ordinal, today).first()

        assertEquals(
            listOf("overdue", "high priority today", "low priority today"),
            result.map { it.title }
        )
    }
}
