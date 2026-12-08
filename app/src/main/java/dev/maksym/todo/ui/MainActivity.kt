package dev.maksym.todo.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.maksym.todo.TodoApp
import dev.maksym.todo.ui.archive.ArchiveScreen
import dev.maksym.todo.ui.tasks.TaskListScreen
import dev.maksym.todo.ui.theme.TodoTheme
import kotlinx.coroutines.launch

private enum class Screen { LIST, ARCHIVE }

class MainActivity : ComponentActivity() {

    // Set from a widget row or notification tap; consumed (reset to null) by the task list.
    private var openTaskId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) openTaskId = taskIdFrom(intent)
        val container = (application as TodoApp).container
        setContent {
            TodoTheme {
                var screen by rememberSaveable { mutableStateOf(Screen.LIST) }
                BackHandler(enabled = screen == Screen.ARCHIVE) { screen = Screen.LIST }

                // Fixes force-stop/permission-revocation/OEM app kills, after which no
                // broadcast tells us alarms are gone.
                LaunchedEffect(Unit) {
                    container.appScope.launch { container.reminderScheduler.syncAll() }
                }

                when (screen) {
                    Screen.LIST -> TaskListScreen(
                        onOpenArchive = { screen = Screen.ARCHIVE },
                        openTaskId = openTaskId,
                        onOpenTaskHandled = { openTaskId = null }
                    )
                    Screen.ARCHIVE -> ArchiveScreen(onBack = { screen = Screen.LIST })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        (application as TodoApp).container.calendarSync.requestSync()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        taskIdFrom(intent)?.let { openTaskId = it }
    }

    companion object {
        const val EXTRA_TASK_ID = "task_id"

        fun taskUri(taskId: Long): Uri = Uri.parse("todo://task/$taskId")

        // Accepts both the todo://task/<id> data URI and the task_id extra.
        private fun taskIdFrom(intent: Intent?): Long? {
            val data = intent?.data
            if (data != null && data.scheme == "todo" && data.host == "task") {
                data.lastPathSegment?.toLongOrNull()?.let { return it }
            }
            return intent?.getLongExtra(EXTRA_TASK_ID, -1L)?.takeIf { it != -1L }
        }
    }
}
