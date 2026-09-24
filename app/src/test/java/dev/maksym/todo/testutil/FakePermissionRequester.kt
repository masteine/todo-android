package dev.maksym.todo.testutil

import dev.maksym.todo.reminders.PermissionRequester

class FakePermissionRequester : PermissionRequester {
    var requestCount = 0
    override fun requestPostNotifications() { requestCount++ }
}
