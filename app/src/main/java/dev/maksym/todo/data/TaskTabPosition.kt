package dev.maksym.todo.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "task_tab_positions",
    primaryKeys = ["filterCode", "taskId"],
    foreignKeys = [ForeignKey(
        entity = Task::class,
        parentColumns = ["id"],
        childColumns = ["taskId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index("taskId")]
)
data class TaskTabPosition(val filterCode: Int, val taskId: Long, val position: Long)
