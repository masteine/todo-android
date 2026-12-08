package dev.maksym.todo.ui.calendar

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.maksym.todo.R
import dev.maksym.todo.calendar.CalendarSyncStatus
import dev.maksym.todo.calendar.TaskCalendarChoice
import dev.maksym.todo.di.rememberAppContainer
import kotlinx.coroutines.CancellationException

private val permissions = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

private fun hasCalendarAccess(context: Context) = permissions.all {
    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
}

@Composable
fun CalendarSyncDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val sync = rememberAppContainer().calendarSync
    val selected by sync.selectedCalendarId.collectAsState()
    val status by sync.status.collectAsState()
    var choice by rememberSaveable(selected) { mutableStateOf(selected) }
    var granted by remember { mutableStateOf(hasCalendarAccess(context)) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var calendars by remember { mutableStateOf<List<TaskCalendarChoice>?>(null) }
    var loadFailed by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        granted = hasCalendarAccess(context)
        denied = !granted
    }
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted = hasCalendarAccess(context)
                refresh++
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(granted, refresh) {
        calendars = null
        loadFailed = false
        if (granted) {
            try {
                calendars = sync.calendars()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                granted = hasCalendarAccess(context)
                loadFailed = granted
            }
        }
    }

    val chosenCalendar = calendars.orEmpty().find { it.id == choice }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.google_calendar)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(stringResource(R.string.calendar_sync_explanation))
                if (!granted) {
                    Text(stringResource(R.string.calendar_permission_hint))
                    TextButton(onClick = { launcher.launch(permissions) }) {
                        Text(stringResource(R.string.calendar_permission_action))
                    }
                    if (denied) {
                        Text(stringResource(R.string.calendar_permission_settings))
                        TextButton(onClick = {
                            val uri = Uri.fromParts("package", context.packageName, null)
                            context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, uri))
                        }) { Text(stringResource(R.string.action_settings)) }
                    }
                    if (selected != null) {
                        Text(stringResource(R.string.calendar_cleanup_permission))
                        TextButton(onClick = { sync.select(null) }) {
                            Text(stringResource(R.string.calendar_disable))
                        }
                    }
                } else {
                    when {
                        loadFailed -> Text(stringResource(R.string.calendar_load_error))
                        calendars == null -> Text(stringResource(R.string.calendar_loading))
                        calendars.orEmpty().isEmpty() -> Text(stringResource(R.string.calendar_none))
                    }
                    if (calendars != null) {
                        if (selected != null && calendars.orEmpty().none { it.id == selected }) {
                            Text(stringResource(R.string.calendar_missing))
                        }
                        Column(Modifier.selectableGroup()) {
                            CalendarOption(stringResource(R.string.calendar_sync_off), null, choice == null) {
                                choice = null
                            }
                            for (calendar in calendars.orEmpty()) {
                                CalendarOption(calendar.name, calendar.account, choice == calendar.id) {
                                    choice = calendar.id
                                }
                            }
                        }
                    }
                    if (selected != null && choice != selected) {
                        Text(stringResource(R.string.calendar_move_hint))
                    }
                    when (status) {
                        CalendarSyncStatus.SYNCING -> Text(stringResource(R.string.calendar_syncing))
                        CalendarSyncStatus.ERROR -> Text(stringResource(R.string.calendar_sync_error))
                        CalendarSyncStatus.IDLE -> Unit
                    }
                    if (loadFailed || calendars?.isEmpty() == true || status == CalendarSyncStatus.ERROR) {
                        TextButton(onClick = {
                            refresh++
                            sync.requestSync()
                        }) { Text(stringResource(R.string.calendar_retry)) }
                    }
                }
            }
        },
        confirmButton = {
            if (selected != choice && granted) {
                TextButton(
                    onClick = { sync.select(chosenCalendar) },
                    enabled = choice == null || chosenCalendar != null
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.calendar_close)) }
        }
    )
}

@Composable
private fun CalendarOption(label: String, account: String?, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Column {
            Text(label)
            if (account != null && label != account) {
                Text(account, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
