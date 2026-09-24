package dev.maksym.todo.ui.sheet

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
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.maksym.todo.R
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
                    TextButton(onClick = viewModel::clearDueDate) {
                        Text(stringResource(R.string.action_clear_date))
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
