package dev.maksym.todo.voice

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.maksym.todo.ui.MainActivity
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class VoiceInputIntentTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun setUp() {
        Intents.init()
    }

    @After
    fun tearDown() {
        Intents.release()
    }

    @Test
    fun stubbedRecognitionResultFillsTitleAndSavingCreatesTheTask() {
        val title = "Купити молоко ${System.currentTimeMillis()}"
        val resultData = Intent().putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(title))
        intending(hasAction(RecognizerIntent.ACTION_RECOGNIZE_SPEECH))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, resultData))

        composeRule.onNodeWithTag("fab_add").performClick()
        composeRule.onNodeWithTag("sheet_voice_input").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("sheet_save").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText(title).assertIsDisplayed()
    }

    @Test
    fun cancelledRecognitionDoesNotCrashAndKeepsTheTextFieldUsable() {
        intending(hasAction(RecognizerIntent.ACTION_RECOGNIZE_SPEECH))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))

        composeRule.onNodeWithTag("fab_add").performClick()
        composeRule.onNodeWithTag("sheet_voice_input").performClick()

        // No crash, and the sheet's text field is still there for a manual fallback.
        composeRule.onNodeWithTag("sheet_title_field").assertIsDisplayed()
    }
}
