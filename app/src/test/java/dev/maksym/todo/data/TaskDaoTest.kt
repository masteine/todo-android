package dev.maksym.todo.data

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
    fun `TODAY filter includes overdue and today, excludes future and undated`() = runBlocking {
        dao.insert(task("overdue", dueDate = today - 1))
        dao.insert(task("today", dueDate = today))
        dao.insert(task("future", dueDate = today + 1))
        dao.insert(task("undated"))

        val result = dao.observeByFilter(TaskFilter.TODAY.ordinal, today, today + 6).first()

        assertEquals(setOf("overdue", "today"), result.map { it.title }.toSet())
    }

    @Test
    fun `task due today with a reminder time is included in TODAY`() = runBlocking {
        dao.insert(task("with time", dueDate = today, dueTime = 9 * 60))

        val result = dao.observeByFilter(TaskFilter.TODAY.ordinal, today, today + 6).first()

        assertEquals(listOf("with time"), result.map { it.title })
    }

    @Test
    fun `WEEK_PRIORITY includes priority tasks within six days or without a date, excludes plus seven`() = runBlocking {
        dao.insert(task("priority today", dueDate = today, priority = 1))
        dao.insert(task("priority plus six", dueDate = today + 6, priority = 1))
        dao.insert(task("priority plus seven", dueDate = today + 7, priority = 1))
        dao.insert(task("priority no date", priority = 1))
        dao.insert(task("normal priority", dueDate = today))

        val result = dao.observeByFilter(TaskFilter.WEEK_PRIORITY.ordinal, today, today + 6).first()

        assertEquals(
            setOf("priority today", "priority plus six", "priority no date"),
            result.map { it.title }.toSet()
        )
    }

    @Test
    fun `NO_DATE filter returns only undated tasks`() = runBlocking {
        dao.insert(task("undated"))
        dao.insert(task("dated", dueDate = today))

        val result = dao.observeByFilter(TaskFilter.NO_DATE.ordinal, today, today + 6).first()

        assertEquals(listOf("undated"), result.map { it.title })
    }

    @Test
    fun `ALL_ACTIVE returns every not-done task regardless of date`() = runBlocking {
        dao.insert(task("a", dueDate = today - 10))
        dao.insert(task("b", dueDate = today + 30))
        dao.insert(task("c"))

        val result = dao.observeByFilter(TaskFilter.ALL_ACTIVE.ordinal, today, today + 6).first()

        assertEquals(3, result.size)
    }

    @Test
    fun `done tasks are excluded from active filters`() = runBlocking {
        val id = dao.insert(task("done", dueDate = today))
        dao.update(dao.getById(id)!!.copy(isDone = true, completedAt = 100L))

        val result = dao.observeByFilter(TaskFilter.ALL_ACTIVE.ordinal, today, today + 6).first()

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

        val result = dao.observeByFilter(TaskFilter.ALL_ACTIVE.ordinal, today, today + 6).first()

        assertEquals(
            listOf("overdue", "high priority today", "low priority today"),
            result.map { it.title }
        )
    }
}
