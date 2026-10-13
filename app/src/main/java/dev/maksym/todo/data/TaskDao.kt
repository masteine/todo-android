package dev.maksym.todo.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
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

    // filterCode is dev.maksym.todo.domain.TaskFilter.ordinal (TODAY=0, WEEK_PRIORITY=1, NO_DATE=2, ALL_ACTIVE=3).
    @Query(
        """
        SELECT * FROM tasks
        WHERE isDone = 0 AND (
            (:filterCode = 0 AND dueDate IS NOT NULL AND dueDate <= :today) OR
            (:filterCode = 1 AND priority = 1 AND (dueDate IS NULL OR dueDate <= :weekEnd)) OR
            (:filterCode = 2 AND dueDate IS NULL) OR
            (:filterCode = 3)
        )
        ORDER BY
            CASE WHEN dueDate IS NOT NULL AND dueDate < :today THEN 0 ELSE 1 END,
            priority DESC,
            dueDate IS NULL,
            dueDate ASC,
            dueTime ASC,
            createdAt DESC
        """
    )
    fun observeByFilter(filterCode: Int, today: Long, weekEnd: Long): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isDone = 1 ORDER BY completedAt DESC")
    fun observeArchive(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE isDone = 0 AND dueDate IS NOT NULL AND (dueTime IS NOT NULL OR reminderTime IS NOT NULL)")
    suspend fun getActiveWithReminders(): List<Task>
}
