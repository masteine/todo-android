package dev.maksym.todo.ui.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.maksym.todo.data.Task
import dev.maksym.todo.data.TaskRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ArchiveViewModel(private val repository: TaskRepository) : ViewModel() {

    val archive: StateFlow<List<Task>> = repository.observeArchive()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun restore(id: Long) {
        viewModelScope.launch { repository.restoreTask(id) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.deleteTask(id) }
    }

    companion object {
        fun factory(repository: TaskRepository) = viewModelFactory {
            initializer { ArchiveViewModel(repository) }
        }
    }
}
