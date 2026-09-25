package dev.maksym.todo.voice

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SpeechToTextContractTest {

    private val contract = SpeechToTextContract()

    @Test
    fun `createIntent requests Ukrainian free-form speech without offline preference`() {
        val intent = contract.createIntent(ApplicationProvider.getApplicationContext(), Unit)

        assertEquals(RecognizerIntent.ACTION_RECOGNIZE_SPEECH, intent.action)
        assertEquals("uk-UA", intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE))
        assertEquals(
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            intent.getStringExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL)
        )
        assertFalse(intent.hasExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE))
    }

    @Test
    fun `parseResult returns the first recognized phrase on success`() {
        val resultIntent = Intent().putStringArrayListExtra(
            RecognizerIntent.EXTRA_RESULTS,
            arrayListOf("купити молоко", "купити молокао")
        )

        val text = contract.parseResult(Activity.RESULT_OK, resultIntent)

        assertEquals("купити молоко", text)
    }

    @Test
    fun `parseResult returns null when cancelled`() {
        assertNull(contract.parseResult(Activity.RESULT_CANCELED, null))
    }

    @Test
    fun `parseResult returns null when there are no results`() {
        val resultIntent = Intent()
        assertNull(contract.parseResult(Activity.RESULT_OK, resultIntent))
    }

    @Test
    fun `truncateForTitle leaves short text untouched`() {
        assertEquals("купити молоко", truncateForTitle("купити молоко"))
    }

    @Test
    fun `truncateForTitle caps long text with an ellipsis`() {
        val long = "a".repeat(250)
        val truncated = truncateForTitle(long, maxLength = 200)
        assertEquals(200, truncated.length)
        assertEquals('…', truncated.last())
    }
}
