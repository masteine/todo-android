package dev.maksym.todo.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tasks",
    indices = [Index(value = ["isDone", "dueDate"])]
)
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String? = null,
    val dueDate: Long? = null,
    val dueTime: Int? = null,
    val priority: Int = 0,
    val isDone: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long
)
