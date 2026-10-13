package dev.maksym.todo.ui.tasks

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val UK: Locale = Locale.forLanguageTag("uk")
private val dayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", UK)
private val headerFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE, d MMMM", UK)

fun formatTime(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

fun formatDue(dueDate: Long?, dueTime: Int?, today: Long): String? {
    if (dueDate == null) return null
    val day = when (dueDate) {
        today -> "Сьогодні"
        today + 1 -> "Завтра"
        today - 1 -> "вчора"
        else -> {
            val date = LocalDate.ofEpochDay(dueDate)
            val weekday = date.dayOfWeek.getDisplayName(TextStyle.SHORT, UK).replaceFirstChar { it.uppercase() }
            val year = if (date.year != LocalDate.ofEpochDay(today).year) " ${date.year}" else ""
            "$weekday, ${date.format(dayMonth)}$year"
        }
    }
    return if (dueTime != null) "$day, ${formatTime(dueTime)}" else day
}

fun formatHeaderDate(today: Long): String =
    LocalDate.ofEpochDay(today).format(headerFormat).replaceFirstChar { it.uppercase() }

fun formatTaskCount(n: Int): String {
    val m10 = n % 10
    val m100 = n % 100
    return when {
        m10 == 1 && m100 != 11 -> "$n справа"
        m10 in 2..4 && m100 !in 12..14 -> "$n справи"
        else -> "$n справ"
    }
}

fun formatArchiveDay(date: LocalDate, today: LocalDate): String = when (date) {
    today -> "Сьогодні"
    today.minusDays(1) -> "Вчора"
    else -> {
        val year = if (date.year != today.year) " ${date.year}" else ""
        date.format(dayMonth) + year
    }
}
