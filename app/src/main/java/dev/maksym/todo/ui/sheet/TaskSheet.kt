package dev.maksym.todo.ui.sheet

import android.content.ActivityNotFoundException
import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.maksym.todo.R
import dev.maksym.todo.ui.components.TodoTextField
import dev.maksym.todo.ui.tasks.formatDue
import dev.maksym.todo.ui.tasks.formatTime
import dev.maksym.todo.ui.theme.semantic
import dev.maksym.todo.voice.SpeechToTextContract
import dev.maksym.todo.voice.truncateForTitle
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskSheet(
    viewModel: TaskSheetViewModel,
    today: Long,
    onDismiss: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val sheetState = rememberModalBottomSheetState()
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val voiceUnavailableMessage = stringResource(R.string.voice_unavailable)
    val scheme = MaterialTheme.colorScheme

    val speechLauncher = rememberLauncherForActivityResult(SpeechToTextContract()) { result ->
        if (result != null) {
            viewModel.setTitle(truncateForTitle(result))
        } else {
            Toast.makeText(context, voiceUnavailableMessage, Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { onDismiss() }
    }

    LaunchedEffect(Unit) {
        // The sheet's entrance animation must settle before the field can take focus.
        delay(150)
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    ModalBottomSheet(
        onDismissRequest = {
            viewModel.dismiss()
            onDismiss()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = scheme.surfaceContainerLow,
        scrimColor = scheme.scrim.copy(alpha = 0.32f),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .background(scheme.outlineVariant, RoundedCornerShape(2.dp))
            )
        }
    ) {
        Column(
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(if (uiState.isEditing) R.string.sheet_edit else R.string.sheet_new),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                SignalButtonAndDialog(
                    time = uiState.reminderTime,
                    date = uiState.reminderDate,
                    dueDate = uiState.dueDate,
                    today = today,
                    onSignalSelected = { date, minutes -> viewModel.setReminderTime(minutes, date) }
                )
            }

            TodoTextField(
                value = uiState.title,
                onValueChange = viewModel::setTitle,
                label = stringResource(R.string.task_hint),
                placeholder = stringResource(R.string.task_placeholder),
                errorText = if (uiState.titleError) stringResource(R.string.task_error) else null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = {
                    keyboardController?.hide()
                    viewModel.save()
                }),
                trailingIcon = {
                    IconButton(
                        onClick = {
                            try {
                                speechLauncher.launch(Unit)
                            } catch (e: ActivityNotFoundException) {
                                Toast.makeText(context, voiceUnavailableMessage, Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.testTag("sheet_voice_input")
                    ) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = stringResource(R.string.cd_voice_input),
                            tint = scheme.onSurfaceVariant
                        )
                    }
                },
                modifier = Modifier
                    .focusRequester(focusRequester)
                    .testTag("sheet_title_field")
            )

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val todaySelected = uiState.dueDate == today
                val tomorrowSelected = uiState.dueDate == today + 1
                SheetChip(
                    label = stringResource(R.string.chip_today),
                    selected = todaySelected,
                    icon = if (todaySelected) Icons.Filled.Check else null,
                    onClick = viewModel::setDueToday
                )
                SheetChip(
                    label = stringResource(R.string.chip_tomorrow),
                    selected = tomorrowSelected,
                    icon = if (tomorrowSelected) Icons.Filled.Check else null,
                    onClick = viewModel::setDueTomorrow
                )
                DateChipAndDialog(
                    dueDate = uiState.dueDate,
                    today = today,
                    onDateSelected = viewModel::setDueDate
                )
                SheetChip(
                    label = stringResource(R.string.chip_priority),
                    selected = uiState.priority == 1,
                    icon = Icons.Filled.Flag,
                    selectedContainer = MaterialTheme.semantic.priorityContainer,
                    selectedContent = scheme.onTertiaryContainer,
                    iconTint = if (uiState.priority == 1) MaterialTheme.semantic.priority else null,
                    onClick = viewModel::togglePriority
                )
            }

            TextButton(
                onClick = viewModel::toggleExpanded,
                modifier = Modifier.offset(x = (-8).dp).height(44.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)
            ) {
                Text(
                    stringResource(if (uiState.expanded) R.string.action_less else R.string.action_more_details),
                    style = MaterialTheme.typography.labelLarge
                )
                Icon(
                    if (uiState.expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(uiState.expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    TodoTextField(
                        value = uiState.notes,
                        onValueChange = viewModel::setNotes,
                        label = stringResource(R.string.notes_hint),
                        singleLine = false,
                        minHeight = 96.dp
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeChipAndDialog(
                            time = uiState.dueTime,
                            emptyLabel = stringResource(R.string.chip_time),
                            clearLabel = stringResource(R.string.action_clear_time),
                            icon = Icons.Outlined.Schedule,
                            chipTag = "sheet_time_chip",
                            confirmTag = "sheet_time_confirm",
                            onTimeSelected = viewModel::setDueTime
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (uiState.dueDate != null) {
                            QuietAction(
                                label = stringResource(R.string.action_clear_date),
                                icon = Icons.Outlined.EventBusy,
                                color = scheme.onSurfaceVariant,
                                onClick = viewModel::clearDueDate
                            )
                        } else {
                            Box {}
                        }
                        if (uiState.isEditing) {
                            QuietAction(
                                label = stringResource(R.string.action_delete),
                                icon = Icons.Outlined.Delete,
                                color = scheme.error,
                                onClick = viewModel::delete,
                                modifier = Modifier.testTag("sheet_delete")
                            )
                        }
                    }
                }
            }

            Button(
                onClick = viewModel::save,
                shape = MaterialTheme.shapes.medium,
                colors = ButtonDefaults.buttonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("sheet_save")
            ) {
                Text(
                    stringResource(R.string.action_save),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun QuietAction(
    label: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.height(44.dp),
        shape = MaterialTheme.shapes.small,
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 8.dp, end = 12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Text(
            label,
            color = color,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selectedContainer: Color = MaterialTheme.colorScheme.primaryContainer,
    selectedContent: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    iconTint: Color? = null
) {
    val scheme = MaterialTheme.colorScheme
    val content = if (selected) selectedContent else scheme.onSurfaceVariant
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.height(40.dp),
        shape = MaterialTheme.shapes.small,
        color = if (selected) selectedContainer else Color.Transparent,
        contentColor = content,
        border = if (selected) null else BorderStroke(1.5.dp, scheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(start = if (icon != null) 10.dp else 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = iconTint ?: content, modifier = Modifier.size(18.dp))
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeChipAndDialog(
    time: Int?,
    emptyLabel: String,
    clearLabel: String,
    icon: ImageVector,
    chipTag: String,
    confirmTag: String,
    onTimeSelected: (Int?) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    SheetChip(
        label = time?.let { formatTime(it) } ?: emptyLabel,
        selected = time != null,
        icon = icon,
        onClick = { showDialog = true },
        modifier = Modifier.testTag(chipTag)
    )

    if (time != null) {
        TextButton(onClick = { onTimeSelected(null) }) {
            Text(clearLabel)
        }
    }

    if (showDialog) {
        val initialMinutes = time ?: (9 * 60)
        val state = rememberTimePickerState(
            initialHour = initialMinutes / 60,
            initialMinute = initialMinutes % 60,
            is24Hour = true
        )
        Dialog(onDismissRequest = { showDialog = false }) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(modifier = Modifier.padding(24.dp)) {
                    TimePicker(state = state)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showDialog = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        TextButton(
                            onClick = {
                                onTimeSelected(state.hour * 60 + state.minute)
                                showDialog = false
                            },
                            modifier = Modifier.testTag(confirmTag)
                        ) {
                            Text(stringResource(R.string.action_ok))
                        }
                    }
                }
            }
        }
    }
}

// Material3's DatePicker works in UTC milliseconds at midnight; epoch days map onto them exactly.
private const val MILLIS_PER_DAY = 24 * 60 * 60 * 1000L
private val UK_LOCALE: Locale = Locale.forLanguageTag("uk")

@Composable
private fun DateChipAndDialog(
    dueDate: Long?,
    today: Long,
    onDateSelected: (Long) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    val custom = dueDate != null && dueDate != today && dueDate != today + 1

    SheetChip(
        label = if (custom) formatDue(dueDate, null, today).orEmpty() else stringResource(R.string.chip_date),
        selected = custom,
        icon = Icons.Outlined.CalendarMonth,
        onClick = { showDialog = true },
        modifier = Modifier.testTag("sheet_date_chip")
    )

    if (showDialog) {
        DatePickerModal(
            initialDate = dueDate ?: today,
            minDate = null,
            confirmTag = "sheet_date_confirm",
            onDismiss = { showDialog = false },
            onConfirm = {
                onDateSelected(it)
                showDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerModal(
    initialDate: Long,
    minDate: Long?,
    confirmTag: String,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    // The app is Ukrainian-only, so the calendar follows it rather than the system locale. Month and
    // weekday names are formatted with LocalConfiguration's locale, hence the override below.
    val configuration = LocalConfiguration.current
    val ukConfiguration = remember(configuration) {
        Configuration(configuration).apply { setLocale(UK_LOCALE) }
    }
    val state = remember {
        DatePickerState(
            locale = UK_LOCALE,
            initialSelectedDateMillis = initialDate * MILLIS_PER_DAY,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    minDate == null || utcTimeMillis / MILLIS_PER_DAY >= minDate
            }
        )
    }
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { state.selectedDateMillis?.let { onConfirm(it / MILLIS_PER_DAY) } },
                enabled = state.selectedDateMillis != null,
                modifier = Modifier.testTag(confirmTag)
            ) {
                Text(stringResource(R.string.action_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    ) {
        CompositionLocalProvider(LocalConfiguration provides ukConfiguration) {
            DatePicker(
                state = state,
                title = {
                    Text(
                        stringResource(R.string.date_picker_title),
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                    )
                },
                // The text-entry mode's labels come from the system locale; keep the calendar only.
                showModeToggle = false
            )
        }
    }
}

// The signal picks its own day (today, tomorrow or any later date) plus a time. A signal without
// its own day sounds on the due date. The bell lights up in primary while a signal is set.
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SignalButtonAndDialog(
    time: Int?,
    date: Long?,
    dueDate: Long?,
    today: Long,
    onSignalSelected: (date: Long?, minutes: Int?) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    IconButton(onClick = { showDialog = true }, modifier = Modifier.testTag("sheet_signal_button")) {
        Icon(
            if (time != null) Icons.Filled.Notifications else Icons.Outlined.Notifications,
            contentDescription = time?.let { formatDue(date ?: dueDate ?: today, it, today) }
                ?: stringResource(R.string.chip_signal),
            tint = if (time != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    }

    if (showDialog) {
        val initialMinutes = time ?: (9 * 60)
        val timeState = rememberTimePickerState(
            initialHour = initialMinutes / 60,
            initialMinute = initialMinutes % 60,
            is24Hour = true
        )
        var day by remember { mutableStateOf((date ?: dueDate ?: today).coerceAtLeast(today)) }
        var showDatePicker by remember { mutableStateOf(false) }

        Dialog(onDismissRequest = { showDialog = false }) {
            Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val custom = day != today && day != today + 1
                        SheetChip(
                            label = stringResource(R.string.chip_today),
                            selected = day == today,
                            onClick = { day = today },
                            modifier = Modifier.testTag("signal_day_today")
                        )
                        SheetChip(
                            label = stringResource(R.string.chip_tomorrow),
                            selected = day == today + 1,
                            onClick = { day = today + 1 },
                            modifier = Modifier.testTag("signal_day_tomorrow")
                        )
                        SheetChip(
                            label = if (custom) formatDue(day, null, today).orEmpty() else stringResource(R.string.chip_date),
                            selected = custom,
                            icon = Icons.Outlined.CalendarMonth,
                            onClick = { showDatePicker = true },
                            modifier = Modifier.testTag("signal_day_pick")
                        )
                    }
                    TimePicker(state = timeState)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        if (time != null) {
                            TextButton(onClick = {
                                onSignalSelected(null, null)
                                showDialog = false
                            }) {
                                Text(stringResource(R.string.action_clear_signal))
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { showDialog = false }) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        TextButton(
                            onClick = {
                                onSignalSelected(day, timeState.hour * 60 + timeState.minute)
                                showDialog = false
                            },
                            modifier = Modifier.testTag("sheet_signal_confirm")
                        ) {
                            Text(stringResource(R.string.action_ok))
                        }
                    }
                }
            }
        }

        if (showDatePicker) {
            DatePickerModal(
                initialDate = day,
                minDate = today,
                confirmTag = "signal_date_confirm",
                onDismiss = { showDatePicker = false },
                onConfirm = {
                    day = it
                    showDatePicker = false
                }
            )
        }
    }
}
