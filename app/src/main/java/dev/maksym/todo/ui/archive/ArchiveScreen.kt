package dev.maksym.todo.ui.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.maksym.todo.R
import dev.maksym.todo.data.Task
import dev.maksym.todo.di.rememberAppContainer
import dev.maksym.todo.ui.components.EmptyKind
import dev.maksym.todo.ui.components.EmptyState
import dev.maksym.todo.ui.tasks.formatArchiveDay
import dev.maksym.todo.ui.tasks.formatTime
import dev.maksym.todo.ui.theme.semantic
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private sealed interface ArchiveItem {
    data class Header(val label: String) : ArchiveItem
    data class Entry(val task: Task, val time: String) : ArchiveItem
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(onBack: () -> Unit) {
    val container = rememberAppContainer()
    val viewModel: ArchiveViewModel = viewModel(factory = ArchiveViewModel.factory(container.taskRepository))
    val archive by viewModel.archive.collectAsState()
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(container.clock)
    val rows = remember(archive, today) { groupByDay(archive, zone, today) }

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            Row(
                modifier = Modifier.fillMaxWidth().height(64.dp).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.cd_back))
                }
                Text(
                    stringResource(R.string.cd_archive),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { heading() }
                )
            }
            if (archive.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(bottom = 120.dp), contentAlignment = Alignment.Center) {
                    EmptyState(
                        kind = EmptyKind.ARCHIVE,
                        title = stringResource(R.string.empty_archive),
                        subtitle = stringResource(R.string.empty_archive_hint)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("archive_list"),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(
                        rows,
                        key = {
                            when (it) {
                                is ArchiveItem.Header -> "header_${it.label}"
                                is ArchiveItem.Entry -> it.task.id
                            }
                        }
                    ) { item ->
                        when (item) {
                            is ArchiveItem.Header -> DayHeader(item.label)
                            is ArchiveItem.Entry -> ArchiveRow(
                                task = item.task,
                                time = item.time,
                                onRestore = { viewModel.restore(item.task.id) },
                                onDelete = { viewModel.delete(item.task.id) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun groupByDay(tasks: List<Task>, zone: ZoneId, today: LocalDate): List<ArchiveItem> {
    val result = mutableListOf<ArchiveItem>()
    var currentDay: LocalDate? = null
    for (task in tasks) {
        val completed = Instant.ofEpochMilli(task.completedAt ?: task.createdAt).atZone(zone)
        if (completed.toLocalDate() != currentDay) {
            currentDay = completed.toLocalDate()
            result += ArchiveItem.Header(formatArchiveDay(currentDay, today))
        }
        result += ArchiveItem.Entry(task, formatTime(completed.hour * 60 + completed.minute))
    }
    return result
}

@Composable
private fun DayHeader(label: String) {
    Text(
        text = label.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 0.dp)
            .semantics { heading() }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchiveRow(
    task: Task,
    time: String,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )
    val scheme = MaterialTheme.colorScheme

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        modifier = modifier.clip(MaterialTheme.shapes.medium),
        backgroundContent = {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) scheme.error
                        else Color.Transparent
                    )
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = scheme.onError)
                Text(
                    stringResource(R.string.cd_delete_forever),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onError
                )
            }
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(scheme.background)
                .heightIn(min = 60.dp)
                .padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(26.dp).background(scheme.surfaceContainerHighest, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.semantic.doneMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurfaceVariant,
                    textDecoration = TextDecoration.LineThrough,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("archive_row_${task.id}")
                )
                Text(
                    stringResource(R.string.archive_done_at, time),
                    style = dev.maksym.todo.ui.theme.RowMetaStyle,
                    color = scheme.onSurfaceVariant
                )
            }
            TextButton(
                onClick = onRestore,
                modifier = Modifier.height(40.dp),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.textButtonColors(
                    containerColor = scheme.surfaceContainerHigh,
                    contentColor = scheme.primary
                ),
                contentPadding = PaddingValues(start = 10.dp, end = 12.dp)
            ) {
                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(
                    stringResource(R.string.action_restore),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
    }
}
