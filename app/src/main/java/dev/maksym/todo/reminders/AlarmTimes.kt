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

/** The next 00:00:05 local time strictly after [now] (5s past midnight so "today" has already rolled over). */
fun nextMidnightRefresh(now: Instant, zone: ZoneId): Instant {
    val today = now.atZone(zone).toLocalDate()
    val todayRefresh = today.atTime(0, 0, 5).atZone(zone).toInstant()
    return if (todayRefresh.isAfter(now)) todayRefresh else today.plusDays(1).atTime(0, 0, 5).atZone(zone).toInstant()
}
