package dev.maksym.todo.voice

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.result.contract.ActivityResultContract

/**
 * No EXTRA_PREFER_OFFLINE: that would force an offline engine and break voice input entirely
 * when the device has no offline uk-UA package (a stock, un-rooted phone usually doesn't).
 * Leaving it unset allows the network path, matching A7 in the plan.
 */
class SpeechToTextContract : ActivityResultContract<Unit, String?>() {

    override fun createIntent(context: Context, input: Unit): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "uk-UA")
        }

    override fun parseResult(resultCode: Int, intent: Intent?): String? {
        if (resultCode != Activity.RESULT_OK) return null
        return intent?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
    }
}

private const val MAX_VOICE_TITLE_LENGTH = 200

/** The whole recognized phrase becomes the title verbatim (no sentence splitting), just capped. */
fun truncateForTitle(text: String, maxLength: Int = MAX_VOICE_TITLE_LENGTH): String =
    if (text.length <= maxLength) text else text.take(maxLength - 1).trimEnd() + "…"
