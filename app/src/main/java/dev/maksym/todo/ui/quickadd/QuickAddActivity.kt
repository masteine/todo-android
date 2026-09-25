package dev.maksym.todo.ui.quickadd

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import dev.maksym.todo.R
import dev.maksym.todo.TodoApp
import dev.maksym.todo.domain.TaskFilter
import dev.maksym.todo.domain.defaultsFor
import dev.maksym.todo.ui.theme.TodoTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

class QuickAddActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as TodoApp).container
        val filterOrdinal = intent.getIntExtra(EXTRA_FILTER, TaskFilter.TODAY.ordinal)
        val filter = TaskFilter.entries[filterOrdinal]
        val defaults = defaultsFor(filter, LocalDate.now(container.clock).toEpochDay())

        setContent {
            TodoTheme {
                var title by remember { mutableStateOf("") }
                val focusRequester = remember { FocusRequester() }
                val keyboardController = LocalSoftwareKeyboardController.current

                LaunchedEffect(Unit) {
                    focusRequester.requestFocus()
                    keyboardController?.show()
                }

                fun save() {
                    val trimmed = title.trim()
                    if (trimmed.isEmpty()) {
                        finish()
                        return
                    }
                    lifecycleScope.launch {
                        container.taskRepository.createTask(
                            title = trimmed,
                            dueDate = defaults.dueDate,
                            priority = defaults.priority
                        )
                        finish()
                    }
                }

                Surface(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(stringResource(R.string.task_hint)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            keyboardController?.hide()
                            save()
                        }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .testTag("quickadd_title_field")
                    )
                }
            }
        }
    }

    companion object {
        const val EXTRA_FILTER = "filter"
        const val EXTRA_MODE = "mode"
        const val MODE_TEXT = "text"
        const val MODE_VOICE = "voice"
    }
}
