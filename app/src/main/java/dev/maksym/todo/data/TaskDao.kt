package dev.maksym.todo.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Insert
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Delete
    suspend fun delete(task: Task)

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getById(id: Long): Task?

    @Query("SELECT tasks.* " + TAB_QUERY)
    fun observeByFilter(filterCode: Int, today: Long, minute: Int = 0): Flow<List<Task>>

    @Query("SELECT tasks.id " + TAB_QUERY)
    suspend fun orderedTaskIds(filterCode: Int, today: Long, minute: Int): List<Long>

    @Query("SELECT * FROM task_tab_positions WHERE filterCode = :filterCode")
    suspend fun tabPositions(filterCode: Int): List<TaskTabPosition>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun savePositions(positions: List<TaskTabPosition>)

    @Transaction
    suspend fun moveTask(filterCode: Int, today: Long, minute: Int, taskId: Long, offset: Int) {
        require(offset == -1 || offset == 1)
        val ids = orderedTaskIds(filterCode, today, minute)
        val from = ids.indexOf(taskId)
        persistMove(filterCode, ids, from, from + offset)
    }

    @Transaction
    suspend fun moveTaskTo(filterCode: Int, today: Long, minute: Int, taskId: Long, targetId: Long) {
        val ids = orderedTaskIds(filterCode, today, minute)
        persistMove(filterCode, ids, ids.indexOf(taskId), ids.indexOf(targetId))
    }

    @Query("SELECT * FROM tasks WHERE isDone = 1 ORDER BY completedAt DESC")
    fun observeArchive(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isDone = 0 AND dueDate IS NOT NULL AND (dueTime IS NOT NULL OR reminderTime IS NOT NULL)")
    suspend fun getActiveWithReminders(): List<Task>

    @Query("SELECT * FROM tasks WHERE isDone = 0 AND dueDate IS NOT NULL")
    suspend fun getActiveDatedTasks(): List<Task>

    @Transaction
    suspend fun applyCalendarEdit(original: Task, updated: Task): Boolean {
        if (getById(original.id) != original) return false
        update(updated)
        return true
    }

    // An open editor can outlive an incoming calendar edit.
    @Transaction
    suspend fun saveSheetEdit(original: Task, edited: Task): Task? {
        val current = getById(original.id) ?: return null
        val changedDeadline = edited.dueDate != original.dueDate || edited.dueTime != original.dueTime
        val merged = edited.copy(
            title = if (edited.title == original.title) current.title else edited.title,
            notes = if (edited.notes == original.notes) current.notes else edited.notes,
            dueDate = if (changedDeadline) edited.dueDate else current.dueDate,
            dueTime = if (changedDeadline) edited.dueTime else current.dueTime,
            isDone = current.isDone,
            completedAt = current.completedAt
        )
        update(merged)
        return merged
    }
}

private suspend fun TaskDao.persistMove(filterCode: Int, ids: List<Long>, from: Int, to: Int) {
    if (from !in ids.indices || to !in ids.indices || from == to) return
    val saved = tabPositions(filterCode).associate { it.taskId to it.position }
    var next = (saved.values.maxOrNull() ?: -1L) + 1
    // Shift visible tasks through their slots, leaving temporarily hidden tasks in place.
    val slots = ids.map { saved[it] ?: next++ }
    val reordered = ids.toMutableList()
    val moved = reordered.removeAt(from)
    reordered.add(to, moved)
    savePositions(reordered.mapIndexedNotNull { index, id ->
        val position = slots[index]
        if (saved[id] == position) null else TaskTabPosition(filterCode, id, position)
    })
}

// filterCode follows TaskFilter.ordinal (TODAY=0, WEEK_PRIORITY=1, NO_DATE=2, ALL_ACTIVE=3, TOMORROW=4).
private const val TAB_QUERY = """
    FROM tasks LEFT JOIN task_tab_positions AS p ON p.taskId = tasks.id AND p.filterCode = :filterCode
    WHERE isDone = 0 AND (
        (:filterCode = 0 AND dueDate <= :today) OR
        (:filterCode = 1 AND priority = 1) OR
        (:filterCode = 2 AND dueDate IS NULL) OR
        (:filterCode = 3 AND (dueDate IS NULL OR dueDate > :today OR
            (dueDate = :today AND (dueTime IS NULL OR dueTime >= :minute)))) OR
        (:filterCode = 4 AND dueDate = :today + 1)
    )
    ORDER BY p.position IS NULL, p.position,
        CASE WHEN dueDate < :today THEN 0 ELSE 1 END, priority DESC,
        dueDate IS NULL, dueDate, dueTime, createdAt DESC, tasks.id DESC
"""
