package dev.maksym.todo.ui.tasks

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.maksym.todo.R
import dev.maksym.todo.di.rememberAppContainer
import dev.maksym.todo.domain.TaskFilter
import dev.maksym.todo.domain.defaultsFor
import dev.maksym.todo.reminders.SystemPermissionRequester
import dev.maksym.todo.ui.calendar.CalendarSyncDialog
import dev.maksym.todo.ui.components.EmptyKind
import dev.maksym.todo.ui.components.EmptyState
import dev.maksym.todo.ui.sheet.TaskSheet
import dev.maksym.todo.ui.sheet.TaskSheetViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val COMPLETE_ANIMATION_MS = 650L

// Same order as the pills in FilterRow; a horizontal swipe steps through it.
private val FILTER_ORDER = listOf(TaskFilter.ALL_ACTIVE, TaskFilter.TODAY, TaskFilter.WEEK_PRIORITY, TaskFilter.NO_DATE)

@Composable
fun TaskListScreen(onOpenArchive: () -> Unit, openTaskId: Long? = null, onOpenTaskHandled: () -> Unit = {}) {
    val context = LocalContext.current
    val container = rememberAppContainer()
    val permissionRequester = remember { SystemPermissionRequester(context) }
    val viewModel: TaskListViewModel = viewModel(
        factory = TaskListViewModel.factory(container.taskRepository, container.clock) {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }
    )
    val sheetViewModel: TaskSheetViewModel = viewModel(
        factory = TaskSheetViewModel.factory(container.taskRepository, container.clock, permissionRequester)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var reordering by rememberSaveable(uiState.filter) { mutableStateOf(false) }
    BackHandler(enabled = reordering) { reordering = false }
    var sheetVisible by rememberSaveable { mutableStateOf(false) }
    var calendarVisible by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val completedTemplate = stringResource(R.string.snackbar_completed)
    val undoLabel = stringResource(R.string.snackbar_undo)
    val scope = rememberCoroutineScope()

    // Rows play the check-and-strike animation before the repository call removes them.
    var completing by remember { mutableStateOf(emptySet<Long>()) }
    val submitted = remember { mutableSetOf<Long>() }
    val completingNow by rememberUpdatedState(completing)

    LaunchedEffect(uiState.tasks) {
        val present = uiState.tasks.mapTo(HashSet()) { it.id }
        completing = completing.filterTo(HashSet()) { it in present }
        submitted.retainAll(present)
    }

    DisposableEffect(Unit) {
        onDispose { (completingNow - submitted).forEach(viewModel::completeTask) }
    }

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

    // Deep link from a widget row or a reminder notification: open that task's sheet.
    LaunchedEffect(openTaskId) {
        val id = openTaskId ?: return@LaunchedEffect
        container.taskRepository.getTask(id)?.takeIf { !it.isDone }?.let { task ->
            sheetViewModel.startEdit(task)
            sheetVisible = true
        }
        onOpenTaskHandled()
    }

    val fabLift by animateDpAsState(
        if (snackbarHostState.currentSnackbarData != null) 72.dp else 0.dp,
        label = "fabLift"
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data -> CompletedSnackbar(data) }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    val defaults = defaultsFor(uiState.filter, uiState.today)
                    sheetViewModel.startCreate(defaults.dueDate, defaults.priority)
                    sheetVisible = true
                },
                shape = MaterialTheme.shapes.large,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier
                    .padding(bottom = fabLift)
                    .size(64.dp)
                    .testTag("fab_add")
            ) {
                Icon(
                    Icons.Filled.Add,
                    contentDescription = stringResource(R.string.cd_add_task),
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    ) { padding ->
        val currentFilter by rememberUpdatedState(uiState.filter)
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .pointerInput(Unit) {
                    val threshold = 64.dp.toPx()
                    var total = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { total = 0f },
                        onDragEnd = {
                            if (kotlin.math.abs(total) > threshold) {
                                val step = if (total < 0) 1 else -1
                                FILTER_ORDER.getOrNull(FILTER_ORDER.indexOf(currentFilter) + step)
                                    ?.let(viewModel::setFilter)
                            }
                        },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            total += amount
                        }
                    )
                }
        ) {
            val openCount = uiState.tasks.count { it.id !in completing }
            TodoHeader(
                subtitle = "${formatHeaderDate(uiState.today)} · ${formatTaskCount(openCount)}",
                reordering = reordering,
                canReorder = openCount > 1 && completing.isEmpty(),
                onToggleReorder = { reordering = !reordering },
                onOpenCalendar = { calendarVisible = true },
                onOpenArchive = onOpenArchive
            )
            FilterRow(selected = uiState.filter, count = openCount, onSelect = viewModel::setFilter)
            ExactAlarmBanner()
            if (uiState.tasks.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(bottom = 120.dp), contentAlignment = Alignment.Center) {
                    EmptyState(
                        kind = EmptyKind.TASKS,
                        title = stringResource(
                            if (uiState.filter == TaskFilter.TODAY) R.string.empty_today else R.string.empty_other
                        ),
                        subtitle = stringResource(R.string.empty_hint)
                    )
                }
            } else {
                key(uiState.filter) {
                    TaskDragList(
                        tasks = uiState.tasks,
                        enabled = completing.isEmpty(),
                        onDrop = viewModel::moveTaskTo
                    ) { index, task, rowModifier ->
                        TaskRow(
                            task = task,
                            today = uiState.today,
                            notificationsAllowed = uiState.notificationsAllowed,
                            completing = task.id in completing,
                            onToggleDone = {
                                if (task.id !in completing) {
                                    completing = completing + task.id
                                    scope.launch {
                                        delay(COMPLETE_ANIMATION_MS)
                                        submitted += task.id
                                        viewModel.completeTask(task.id)
                                    }
                                }
                            },
                            onClick = {
                                sheetViewModel.startEdit(task)
                                sheetVisible = true
                            },
                            onMove = if (reordering) { offset -> viewModel.moveTask(task.id, offset) } else null,
                            canMoveUp = index > 0 && completing.isEmpty(),
                            canMoveDown = index < uiState.tasks.lastIndex && completing.isEmpty(),
                            modifier = rowModifier
                        )
                    }
                }
            }
        }
    }

    if (sheetVisible) {
        TaskSheet(
            viewModel = sheetViewModel,
            today = uiState.today,
            onDismiss = { sheetVisible = false }
        )
    }
    if (calendarVisible) {
        CalendarSyncDialog(onDismiss = { calendarVisible = false })
    }
}

@Composable
private fun TodoHeader(
    subtitle: String,
    reordering: Boolean,
    canReorder: Boolean,
    onToggleReorder: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenArchive: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().height(64.dp).padding(start = 20.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f).semantics { heading() }
            )
            IconButton(
                onClick = onToggleReorder,
                enabled = reordering || canReorder,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    if (reordering) Icons.Filled.Check else Icons.Outlined.SwapVert,
                    contentDescription = stringResource(
                        if (reordering) R.string.action_finish_reorder else R.string.action_reorder
                    )
                )
            }
            IconButton(onClick = onOpenCalendar, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Outlined.CalendarMonth,
                    contentDescription = stringResource(R.string.google_calendar),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onOpenArchive, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Outlined.Archive,
                    contentDescription = stringResource(R.string.cd_archive),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp)
        )
    }
}

@Composable
private fun FilterRow(selected: TaskFilter, count: Int, onSelect: (TaskFilter) -> Unit) {
    val scroll = rememberScrollState()
    // Keep the selected pill on screen when a swipe picks one past the edge.
    LaunchedEffect(selected) {
        scroll.animateScrollTo(scroll.maxValue * FILTER_ORDER.indexOf(selected) / (FILTER_ORDER.size - 1))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterPill(selected == TaskFilter.ALL_ACTIVE, count, stringResource(R.string.filter_all_active)) {
            onSelect(TaskFilter.ALL_ACTIVE)
        }
        FilterPill(selected == TaskFilter.TODAY, count, stringResource(R.string.filter_today)) {
            onSelect(TaskFilter.TODAY)
        }
        FilterPill(selected == TaskFilter.WEEK_PRIORITY, count, stringResource(R.string.filter_week_priority)) {
            onSelect(TaskFilter.WEEK_PRIORITY)
        }
        FilterPill(selected == TaskFilter.NO_DATE, count, stringResource(R.string.filter_no_date)) {
            onSelect(TaskFilter.NO_DATE)
        }
    }
}

@Composable
private fun FilterPill(selected: Boolean, count: Int, label: String, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.height(40.dp),
        colors = FilterChipDefaults.filterChipColors(
            containerColor = scheme.surfaceContainerHigh,
            labelColor = scheme.onSurfaceVariant,
            selectedContainerColor = scheme.primary,
            selectedLabelColor = scheme.onPrimary
        ),
        border = null,
        label = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                )
                if (selected) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.onPrimary,
                        contentColor = scheme.primary,
                        modifier = Modifier.defaultMinSize(minWidth = 24.dp, minHeight = 24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
                            Text(
                                text = count.toString(),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    lineHeight = 14.sp,
                                    lineHeightStyle = LineHeightStyle(
                                        alignment = LineHeightStyle.Alignment.Center,
                                        trim = LineHeightStyle.Trim.Both
                                    )
                                ),
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun CompletedSnackbar(data: SnackbarData) {
    val scheme = MaterialTheme.colorScheme
    Snackbar(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.small,
        containerColor = scheme.inverseSurface,
        contentColor = scheme.inverseOnSurface,
        actionContentColor = scheme.inversePrimary,
        action = {
            data.visuals.actionLabel?.let { label ->
                TextButton(onClick = { data.performAction() }, modifier = Modifier.heightIn(min = 44.dp)) {
                    Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = RoundedCornerShape(11.dp), color = scheme.inversePrimary, contentColor = scheme.inverseSurface) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.padding(4.dp).size(14.dp))
            }
            Text(
                text = data.visuals.message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
    }
}

// Only API 31-32 can have exact-alarm scheduling revoked by the user; API 33+ relies on
// USE_EXACT_ALARM, which is granted automatically and can't be revoked.
@Composable
private fun ExactAlarmBanner() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || Build.VERSION.SDK_INT > Build.VERSION_CODES.S_V2) return
    val context = LocalContext.current
    val alarmManager = remember { context.getSystemService(Context.ALARM_SERVICE) as AlarmManager }
    if (alarmManager.canScheduleExactAlarms()) return

    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.banner_exact_alarm),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = {
                context.startActivity(
                    android.content.Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                )
            }) {
                Text(stringResource(R.string.action_settings))
            }
        }
    }
}
