package dev.maksym.todo.ui.quickadd

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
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
import dev.maksym.todo.ui.components.TodoTextField
import dev.maksym.todo.ui.theme.TodoTheme
import dev.maksym.todo.voice.SpeechToTextContract
import dev.maksym.todo.voice.truncateForTitle
import kotlinx.coroutines.launch
import java.time.LocalDate

class QuickAddActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val container = (application as TodoApp).container
        val filterOrdinal = intent.getIntExtra(EXTRA_FILTER, TaskFilter.TODAY.ordinal)
        val filter = TaskFilter.entries[filterOrdinal]
        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_TEXT
        val defaults = defaultsFor(filter, LocalDate.now(container.clock).toEpochDay())

        setContent {
            TodoTheme {
                var title by remember { mutableStateOf("") }
                var voiceUnavailable by remember { mutableStateOf(false) }
                val focusRequester = remember { FocusRequester() }
                val keyboardController = LocalSoftwareKeyboardController.current
                val context = LocalContext.current
                val voiceUnavailableMessage = stringResource(R.string.voice_unavailable)

                fun save(text: String) {
                    val trimmed = text.trim()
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

                val speechLauncher = rememberLauncherForActivityResult(SpeechToTextContract()) { result ->
                    if (result != null) {
                        val recognized = truncateForTitle(result)
                        if (mode == MODE_VOICE) {
                            // Widget voice entry: auto-save, no confirmation step (3.7).
                            Toast.makeText(context, recognized, Toast.LENGTH_SHORT).show()
                            save(recognized)
                        } else {
                            title = recognized
                        }
                    } else {
                        voiceUnavailable = true
                    }
                }

                LaunchedEffect(mode) {
                    if (mode == MODE_VOICE) {
                        try {
                            speechLauncher.launch(Unit)
                        } catch (e: ActivityNotFoundException) {
                            voiceUnavailable = true
                        }
                    }
                }

                LaunchedEffect(mode, voiceUnavailable) {
                    if (mode != MODE_VOICE || voiceUnavailable) {
                        focusRequester.requestFocus()
                        keyboardController?.show()
                    }
                }

                if (mode != MODE_VOICE || voiceUnavailable) {
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        TodoTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = if (voiceUnavailable) voiceUnavailableMessage else stringResource(R.string.task_hint),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = {
                                keyboardController?.hide()
                                save(title)
                            }),
                            modifier = Modifier
                                .padding(12.dp)
                                .focusRequester(focusRequester)
                                .testTag("quickadd_title_field")
                        )
                    }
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
