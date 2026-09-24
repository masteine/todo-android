package dev.maksym.todo.ui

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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
                    Screen.LIST -> TaskListScreen(onOpenArchive = { screen = Screen.ARCHIVE })
                    Screen.ARCHIVE -> ArchiveScreen(onBack = { screen = Screen.LIST })
                }
            }
        }
    }
}
