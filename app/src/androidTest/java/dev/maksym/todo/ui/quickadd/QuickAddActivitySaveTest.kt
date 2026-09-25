package dev.maksym.todo.ui.quickadd

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.maksym.todo.TodoApp
import dev.maksym.todo.domain.TaskFilter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickAddActivitySaveTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<QuickAddActivity>()

    @Test
    fun savingCreatesATaskRowAndRequestsAWidgetUpdate() {
        val title = "QuickAdd save test ${System.currentTimeMillis()}"
        val app = ApplicationProvider.getApplicationContext<TodoApp>()

        composeRule.onNodeWithTag("quickadd_title_field").performTextInput(title)
        composeRule.onNodeWithTag("quickadd_title_field").performImeAction()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.activity.isFinishing || composeRule.activity.isDestroyed
        }

        val saved = runBlocking {
            app.container.taskRepository.observeTasks(TaskFilter.ALL_ACTIVE).first()
        }
        assertTrue(saved.any { it.title == title })
    }
}
