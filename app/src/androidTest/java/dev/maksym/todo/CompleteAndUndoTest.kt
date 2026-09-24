package dev.maksym.todo

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.maksym.todo.ui.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class CompleteAndUndoTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val title = "Complete-undo test ${System.currentTimeMillis()}"
    private var taskId: Long = 0

    @Before
    fun seedTask() {
        val app = InstrumentationRegistry.getInstrumentation()
            .targetContext.applicationContext as TodoApp
        val today = LocalDate.now(app.container.clock).toEpochDay()
        runBlocking {
            taskId = app.container.taskRepository.createTask(title = title, dueDate = today)
        }
    }

    @Test
    fun completingATaskShowsUndoSnackbarAndRestoresOnTap() {
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("task_checkbox_$taskId").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText("Скасувати").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Скасувати").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(title).assertIsDisplayed()
    }
}
