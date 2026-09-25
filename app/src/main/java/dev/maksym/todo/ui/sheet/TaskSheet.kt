package dev.maksym.todo.ui.sheet

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import dev.maksym.todo.R
import dev.maksym.todo.voice.SpeechToTextContract
import dev.maksym.todo.voice.truncateForTitle
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskSheet(
    viewModel: TaskSheetViewModel,
    onDismiss: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val sheetState = rememberModalBottomSheetState()
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val voiceUnavailableMessage = stringResource(R.string.voice_unavailable)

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

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(modifier = Modifier.padding(16.dp)) {
            OutlinedTextField(
                value = uiState.title,
                onValueChange = viewModel::setTitle,
                label = { Text(stringResource(R.string.task_hint)) },
                isError = uiState.titleError,
                singleLine = true,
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
                        Icon(Icons.Filled.Mic, contentDescription = stringResource(R.string.cd_voice_input))
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("sheet_title_field")
            )

            Spacer(Modifier.height(8.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = viewModel::setDueToday, label = { Text(stringResource(R.string.chip_today)) })
                AssistChip(onClick = viewModel::setDueTomorrow, label = { Text(stringResource(R.string.chip_tomorrow)) })
                FilterChip(
                    selected = uiState.priority == 1,
                    onClick = viewModel::togglePriority,
                    label = { Text(stringResource(R.string.chip_priority)) }
                )
            }

            if (!uiState.expanded && !uiState.isEditing) {
                TextButton(onClick = viewModel::expand) {
                    Text(stringResource(R.string.action_more_details))
                }
            }

            if (uiState.expanded) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = uiState.notes,
                    onValueChange = viewModel::setNotes,
                    label = { Text(stringResource(R.string.notes_hint)) },
                    modifier = Modifier.fillMaxWidth()
                )

                if (uiState.dueDate != null) {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        TextButton(onClick = viewModel::clearDueDate) {
                            Text(stringResource(R.string.action_clear_date))
                        }
                        TimeChipAndDialog(
                            dueTime = uiState.dueTime,
                            onTimeSelected = viewModel::setDueTime
                        )
                    }
                }

                if (uiState.isEditing) {
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = viewModel::delete,
                        modifier = Modifier.testTag("sheet_delete")
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.action_delete))
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            Button(
                onClick = viewModel::save,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheet_save")
            ) {
                Text(stringResource(R.string.action_save))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeChipAndDialog(dueTime: Int?, onTimeSelected: (Int?) -> Unit) {
    var showDialog by remember { mutableStateOf(false) }

    AssistChip(
        onClick = { showDialog = true },
        label = { Text(dueTime?.let { formatMinutes(it) } ?: stringResource(R.string.chip_time)) },
        modifier = Modifier.testTag("sheet_time_chip")
    )

    if (dueTime != null) {
        TextButton(onClick = { onTimeSelected(null) }) {
            Text(stringResource(R.string.action_clear_time))
        }
    }

    if (showDialog) {
        val initialMinutes = dueTime ?: (9 * 60)
        val state = rememberTimePickerState(
            initialHour = initialMinutes / 60,
            initialMinute = initialMinutes % 60,
            is24Hour = true
        )
        Dialog(onDismissRequest = { showDialog = false }) {
            Surface(shape = MaterialTheme.shapes.large) {
                Column(modifier = Modifier.padding(16.dp)) {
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
                            modifier = Modifier.testTag("sheet_time_confirm")
                        ) {
                            Text(stringResource(R.string.action_ok))
                        }
                    }
                }
            }
        }
    }
}

private fun formatMinutes(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return "%02d:%02d".format(h, m)
}
