package dev.maksym.todo.ui.sheet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.maksym.todo.data.Task
import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.reminders.PermissionRequester
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime

data class TaskSheetUiState(
    val originalTask: Task? = null,
    val title: String = "",
    val notes: String = "",
    val dueDate: Long? = null,
    val dueTime: Int? = null,
    val reminderTime: Int? = null,
    val reminderDate: Long? = null,
    val priority: Int = 0,
    val expanded: Boolean = false,
    val titleError: Boolean = false
) {
    val isEditing: Boolean get() = originalTask != null
    val hasSignal: Boolean get() = (reminderTime ?: dueTime) != null
}

sealed interface TaskSheetEvent {
    data object Saved : TaskSheetEvent
    data object Deleted : TaskSheetEvent
}

class TaskSheetViewModel(
    private val repository: TaskRepository,
    private val clock: Clock,
    private val permissionRequester: PermissionRequester
) : ViewModel() {

    private val _uiState = MutableStateFlow(TaskSheetUiState())
    val uiState: StateFlow<TaskSheetUiState> = _uiState.asStateFlow()

    private val _events = Channel<TaskSheetEvent>(Channel.BUFFERED)
    val events: Flow<TaskSheetEvent> = _events.receiveAsFlow()

    fun startCreate(dueDate: Long?, priority: Int) {
        _uiState.value = TaskSheetUiState(dueDate = dueDate, priority = priority)
    }

    fun startEdit(task: Task) {
        _uiState.value = TaskSheetUiState(
            originalTask = task,
            title = task.title,
            notes = task.notes.orEmpty(),
            dueDate = task.dueDate,
            dueTime = task.dueTime,
            reminderTime = task.reminderTime,
            reminderDate = task.reminderDate,
            priority = task.priority,
            expanded = true
        )
    }

    fun setTitle(title: String) {
        _uiState.update { it.copy(title = title, titleError = false) }
    }

    fun setNotes(notes: String) {
        _uiState.update { it.copy(notes = notes) }
    }

    fun togglePriority() {
        _uiState.update { it.copy(priority = if (it.priority == 1) 0 else 1) }
    }

    fun setDueToday() {
        _uiState.update { it.copy(dueDate = LocalDate.now(clock).toEpochDay()) }
    }

    fun setDueTomorrow() {
        _uiState.update { it.copy(dueDate = LocalDate.now(clock).plusDays(1).toEpochDay()) }
    }

    fun setDueDate(epochDay: Long) {
        _uiState.update { it.copy(dueDate = epochDay) }
    }

    // Invariant: dueTime/reminderTime != null requires dueDate != null (also enforced in TaskRepository),
    // so clearing the date must clear the times atomically or save() would throw.
    fun clearDueDate() {
        _uiState.update { it.copy(dueDate = null, dueTime = null, reminderTime = null, reminderDate = null) }
    }

    // A time needs a date. Picking one on an undated task takes the next day on which that time is
    // still ahead, so the signal can actually fire.
    private fun dateForTime(state: TaskSheetUiState, minutes: Int?): Long? {
        if (state.dueDate != null || minutes == null) return state.dueDate
        val now = LocalTime.now(clock)
        val today = LocalDate.now(clock)
        val day = if (minutes > now.hour * 60 + now.minute) today else today.plusDays(1)
        return day.toEpochDay()
    }

    // POST_NOTIFICATIONS is requested when a signal is first enabled, not at app start.
    fun setDueTime(minutes: Int?) {
        val wasSilent = _uiState.value.hasSignal.not()
        _uiState.update { it.copy(dueDate = dateForTime(it, minutes), dueTime = minutes) }
        if (minutes != null && wasSilent) {
            permissionRequester.requestPostNotifications()
        }
    }

    // [date] is the day the signal sounds; null means "on the due date". An undated task takes the
    // signal's day as its due date.
    fun setReminderTime(minutes: Int?, date: Long? = null) {
        val wasSilent = _uiState.value.hasSignal.not()
        _uiState.update {
            if (minutes == null) {
                it.copy(reminderTime = null, reminderDate = null)
            } else {
                val dueDate = it.dueDate ?: date ?: dateForTime(it, minutes)
                it.copy(dueDate = dueDate, reminderTime = minutes, reminderDate = date)
            }
        }
        if (minutes != null && wasSilent) {
            permissionRequester.requestPostNotifications()
        }
    }

    fun expand() {
        _uiState.update { it.copy(expanded = true) }
    }

    fun toggleExpanded() {
        _uiState.update { it.copy(expanded = !it.expanded) }
    }

    fun save() {
        val state = _uiState.value
        val trimmedTitle = state.title.trim()
        if (trimmedTitle.isEmpty()) {
            _uiState.update { it.copy(titleError = true) }
            return
        }
        viewModelScope.launch {
            persist(state, trimmedTitle)
            _events.send(TaskSheetEvent.Saved)
        }
    }

    // Closing the edit sheet (back, swipe, tap outside) keeps the edits instead of dropping them.
    // No Saved event: the sheet is already gone, and a buffered event would close the next one.
    // A new task is not created this way, so a stray swipe can't add one.
    fun dismiss() {
        val state = _uiState.value
        val original = state.originalTask ?: return
        val trimmedTitle = state.title.trim()
        if (trimmedTitle.isEmpty() || state.toTask(original, trimmedTitle) == original) return
        viewModelScope.launch { persist(state, trimmedTitle) }
    }

    private suspend fun persist(state: TaskSheetUiState, trimmedTitle: String) {
        val original = state.originalTask
        if (original == null) {
            repository.createTask(
                title = trimmedTitle,
                notes = state.notes.ifBlank { null },
                dueDate = state.dueDate,
                dueTime = state.dueTime,
                priority = state.priority,
                reminderTime = state.reminderTime,
                reminderDate = state.reminderDate
            )
        } else {
            repository.updateTask(state.toTask(original, trimmedTitle), original)
        }
    }

    private fun TaskSheetUiState.toTask(original: Task, trimmedTitle: String) = original.copy(
        title = trimmedTitle,
        notes = notes.ifBlank { null },
        dueDate = dueDate,
        dueTime = dueTime,
        reminderTime = reminderTime,
        reminderDate = reminderDate,
        priority = priority
    )

    fun delete() {
        val id = _uiState.value.originalTask?.id ?: return
        viewModelScope.launch {
            repository.deleteTask(id)
            _events.send(TaskSheetEvent.Deleted)
        }
    }

    companion object {
        fun factory(repository: TaskRepository, clock: Clock, permissionRequester: PermissionRequester) =
            viewModelFactory {
                initializer { TaskSheetViewModel(repository, clock, permissionRequester) }
            }
    }
}
