package dev.maksym.todo.ui.tasks

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.maksym.todo.R
import dev.maksym.todo.di.rememberAppContainer
import dev.maksym.todo.domain.TaskFilter
import dev.maksym.todo.domain.defaultsFor
import dev.maksym.todo.ui.sheet.TaskSheet
import dev.maksym.todo.ui.sheet.TaskSheetViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(onOpenArchive: () -> Unit) {
    val container = rememberAppContainer()
    val viewModel: TaskListViewModel = viewModel(
        factory = TaskListViewModel.factory(container.taskRepository, container.clock)
    )
    val sheetViewModel: TaskSheetViewModel = viewModel(
        factory = TaskSheetViewModel.factory(container.taskRepository, container.clock)
    )
    val uiState by viewModel.uiState.collectAsState()
    var sheetVisible by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val completedTemplate = stringResource(R.string.snackbar_completed)
    val undoLabel = stringResource(R.string.snackbar_undo)

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is TaskListEvent.TaskCompleted -> {
                    val result = snackbarHostState.showSnackbar(
                        message = String.format(completedTemplate, event.title),
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.undoComplete(event.taskId)
                    }
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                modifier = Modifier.testTag("fab_add"),
                onClick = {
                    val defaults = defaultsFor(uiState.filter, uiState.today)
                    sheetViewModel.startCreate(defaults.dueDate, defaults.priority)
                    sheetVisible = true
                }
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_add_task))
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenArchive) {
                        Icon(Icons.Filled.Archive, contentDescription = stringResource(R.string.cd_archive))
                    }
                }
            )
            FilterRow(selected = uiState.filter, onSelect = viewModel::setFilter)
            if (uiState.tasks.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.empty_today))
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize().testTag("task_list")) {
                    items(uiState.tasks, key = { it.id }) { task ->
                        TaskRow(
                            task = task,
                            today = uiState.today,
                            onToggleDone = { viewModel.completeTask(task.id) },
                            onClick = {
                                sheetViewModel.startEdit(task)
                                sheetVisible = true
                            }
                        )
                    }
                }
            }
        }
    }

    if (sheetVisible) {
        TaskSheet(
            viewModel = sheetViewModel,
            onDismiss = { sheetVisible = false }
        )
    }
}

@Composable
private fun FilterRow(selected: TaskFilter, onSelect: (TaskFilter) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selected == TaskFilter.TODAY,
            onClick = { onSelect(TaskFilter.TODAY) },
            label = { Text(stringResource(R.string.filter_today)) }
        )
        FilterChip(
            selected = selected == TaskFilter.WEEK_PRIORITY,
            onClick = { onSelect(TaskFilter.WEEK_PRIORITY) },
            label = { Text(stringResource(R.string.filter_week_priority)) }
        )
        FilterChip(
            selected = selected == TaskFilter.NO_DATE,
            onClick = { onSelect(TaskFilter.NO_DATE) },
            label = { Text(stringResource(R.string.filter_no_date)) }
        )
        FilterChip(
            selected = selected == TaskFilter.ALL_ACTIVE,
            onClick = { onSelect(TaskFilter.ALL_ACTIVE) },
            label = { Text(stringResource(R.string.filter_all_active)) }
        )
    }
}
