package dev.maksym.todo.testutil

import dev.maksym.todo.data.Task
import dev.maksym.todo.data.TaskDao
import dev.maksym.todo.domain.TaskFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeTaskDao : TaskDao {
    val tasks = mutableMapOf<Long, Task>()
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
        flow.value = tasks.values.toList()
    }

    override suspend fun getById(id: Long): Task? = tasks[id]

    override fun observeByFilter(filterCode: Int, today: Long, weekEnd: Long): Flow<List<Task>> {
        val filter = TaskFilter.entries[filterCode]
        return flow.map { list ->
            list.filter { !it.isDone && filter.matches(it.dueDate, it.priority, today) }
        }
    }

    override fun observeArchive(): Flow<List<Task>> = flow.map { list -> list.filter { it.isDone } }

    override suspend fun getActiveWithReminders(): List<Task> =
        tasks.values.filter { !it.isDone && it.dueDate != null && it.signalTime != null }
}
