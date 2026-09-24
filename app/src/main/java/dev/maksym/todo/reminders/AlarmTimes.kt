package dev.maksym.todo.reminders

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * dueDate is epochDay, dueTime is minutes since midnight. During a DST spring-forward gap
 * (the local time doesn't exist), LocalDateTime.atZone's default resolver shifts it forward
 * by the gap length, matching how the OS would interpret the same local wall-clock time.
 */
fun reminderInstant(dueDate: Long, dueTime: Int, zone: ZoneId): Instant {
    val date = LocalDate.ofEpochDay(dueDate)
    val time = LocalTime.of(dueTime / 60, dueTime % 60)
    return LocalDateTime.of(date, time).atZone(zone).toInstant()
}
