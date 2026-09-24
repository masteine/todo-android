package dev.maksym.todo.widget

interface WidgetUpdater {
    suspend fun requestUpdate()
}

class NoOpWidgetUpdater : WidgetUpdater {
    override suspend fun requestUpdate() = Unit
}
