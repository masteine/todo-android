package dev.maksym.todo.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.maksym.todo.data.Task
import dev.maksym.todo.data.TaskRepository
import dev.maksym.todo.domain.TaskFilter
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

data class TaskListUiState(
    val filter: TaskFilter = TaskFilter.ALL_ACTIVE,
    val tasks: List<Task> = emptyList(),
    val today: Long = 0,
    val notificationsAllowed: Boolean = true
)

sealed interface TaskListEvent {
    data class TaskCompleted(val taskId: Long, val title: String) : TaskListEvent
}

class TaskListViewModel(
    private val repository: TaskRepository,
    private val clock: Clock,
    private val notificationsAllowed: () -> Boolean = { true },
    initialFilter: TaskFilter = TaskFilter.ALL_ACTIVE
) : ViewModel() {

    private val filter = MutableStateFlow(initialFilter)

    private val _events = Channel<TaskListEvent>(Channel.BUFFERED)
    val events: Flow<TaskListEvent> = _events.receiveAsFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<TaskListUiState> = filter
        .flatMapLatest { f ->
            repository.observeTasks(f).map { tasks ->
                TaskListUiState(
                    filter = f,
                    tasks = tasks,
                    today = LocalDate.now(clock).toEpochDay(),
                    notificationsAllowed = notificationsAllowed()
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), TaskListUiState(filter = initialFilter))

    fun setFilter(newFilter: TaskFilter) {
        filter.value = newFilter
    }

    fun moveTask(taskId: Long, offset: Int) {
        val tab = uiState.value.filter
        viewModelScope.launch { repository.moveTask(tab, taskId, offset) }
    }

    fun moveTaskTo(taskId: Long, targetId: Long) {
        val tab = uiState.value.filter
        viewModelScope.launch { repository.moveTaskTo(tab, taskId, targetId) }
    }

    fun completeTask(id: Long) {
        val task = uiState.value.tasks.find { it.id == id } ?: return
        viewModelScope.launch {
            repository.completeTask(id)
            _events.send(TaskListEvent.TaskCompleted(id, task.title))
        }
    }

    fun undoComplete(id: Long) {
        viewModelScope.launch { repository.restoreTask(id) }
    }

    companion object {
        fun factory(repository: TaskRepository, clock: Clock, notificationsAllowed: () -> Boolean) =
            viewModelFactory {
                initializer { TaskListViewModel(repository, clock, notificationsAllowed) }
            }
    }
}
