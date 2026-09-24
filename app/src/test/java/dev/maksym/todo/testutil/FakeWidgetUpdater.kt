package dev.maksym.todo.testutil

import dev.maksym.todo.widget.WidgetUpdater

class FakeWidgetUpdater : WidgetUpdater {
    var updateCount = 0
    override suspend fun requestUpdate() { updateCount++ }
}
