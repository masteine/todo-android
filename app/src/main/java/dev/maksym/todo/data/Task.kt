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
    // Minutes since midnight on dueDate when the reminder should sound; null means "use dueTime".
    val reminderTime: Int? = null,
    // Epoch day on which reminderTime sounds; null means "on dueDate". Only meaningful with reminderTime.
    val reminderDate: Long? = null,
    val priority: Int = 0,
    val isDone: Boolean = false,
    val completedAt: Long? = null,
    val createdAt: Long
) {
    /** When the reminder sounds (minutes since midnight on dueDate), or null if there is none. */
    val signalTime: Int? get() = reminderTime ?: dueTime

    /** The day the reminder sounds (epoch day), or null if there is no reminder. */
    val signalDate: Long? get() = if (reminderTime != null) reminderDate ?: dueDate else dueDate?.takeIf { dueTime != null }
}
