package dev.maksym.todo.widget

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.intPreferencesKey
import dev.maksym.todo.domain.TaskFilter

val FILTER_PREF_KEY = intPreferencesKey("filter_ordinal")

internal val widgetFilterOrder = listOf(
    TaskFilter.TODAY,
    TaskFilter.TOMORROW,
    TaskFilter.WEEK_PRIORITY,
    TaskFilter.NO_DATE,
    TaskFilter.ALL_ACTIVE
)

internal fun filterOf(prefs: Preferences): TaskFilter =
    TaskFilter.entries.getOrNull(prefs[FILTER_PREF_KEY] ?: TaskFilter.TODAY.ordinal) ?: TaskFilter.TODAY
