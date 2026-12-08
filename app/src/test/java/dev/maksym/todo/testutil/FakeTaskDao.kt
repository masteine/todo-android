package dev.maksym.todo.testutil

import dev.maksym.todo.data.Task
import dev.maksym.todo.data.TaskDao
import dev.maksym.todo.data.TaskTabPosition
import dev.maksym.todo.domain.TaskFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class FakeTaskDao : TaskDao {
    val tasks = mutableMapOf<Long, Task>()
    private val positions = MutableStateFlow<Map<Pair<Int, Long>, Long>>(emptyMap())
    private var nextId = 1L
    private val flow = MutableStateFlow<List<Task>>(emptyList())

    override suspend fun insert(task: Task): Long {
        val id = nextId++
        tasks[id] = task.copy(id = id)
        flow.value = tasks.values.toList()
        return id
    }

    override suspend fun update(task: Task) {
        tasks[task.id] = task
        flow.value = tasks.values.toList()
    }

    override suspend fun delete(task: Task) {
        tasks.remove(task.id)
        positions.value = positions.value.filterKeys { it.second != task.id }
        flow.value = tasks.values.toList()
    }

    override suspend fun getById(id: Long): Task? = tasks[id]

    override fun observeByFilter(filterCode: Int, today: Long, minute: Int): Flow<List<Task>> {
        val filter = TaskFilter.entries[filterCode]
        return combine(flow, positions) { list, saved ->
            list.filter { !it.isDone && filter.matches(it.dueDate, it.priority, today, it.dueTime, minute) }
                .sortedWith(compareBy<Task> { saved[filterCode to it.id] ?: Long.MAX_VALUE }
                    .thenBy { it.dueDate == null || it.dueDate >= today }
                    .thenByDescending { it.priority }
                    .thenBy { it.dueDate == null }
                    .thenBy { it.dueDate }
                    .thenBy { it.dueTime }
                    .thenByDescending { it.createdAt }
                    .thenByDescending { it.id })
        }
    }

    override suspend fun orderedTaskIds(filterCode: Int, today: Long, minute: Int): List<Long> =
        observeByFilter(filterCode, today, minute).first().map { it.id }

    override suspend fun tabPositions(filterCode: Int): List<TaskTabPosition> =
        positions.value.filterKeys { it.first == filterCode }.map { (key, value) ->
            TaskTabPosition(filterCode, key.second, value)
        }

    override suspend fun savePositions(positions: List<TaskTabPosition>) {
        this.positions.value += positions.associate { (it.filterCode to it.taskId) to it.position }
    }

    override fun observeArchive(): Flow<List<Task>> = flow.map { list -> list.filter { it.isDone } }

    override suspend fun getActiveWithReminders(): List<Task> =
        tasks.values.filter { !it.isDone && it.dueDate != null && it.signalTime != null }

    override suspend fun getActiveDatedTasks(): List<Task> =
        tasks.values.filter { !it.isDone && it.dueDate != null }
}
