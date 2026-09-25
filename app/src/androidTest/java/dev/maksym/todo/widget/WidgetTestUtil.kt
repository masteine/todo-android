package dev.maksym.todo.widget

import androidx.test.platform.app.InstrumentationRegistry
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * `connectedDebugAndroidTest` reinstalls the app on every run, which resets the
 * `appwidget grantbind` app-op each time. Granting it here via UiAutomation's shell access makes
 * bindAppWidgetIdIfAllowed() work regardless of any earlier manual `adb shell appwidget grantbind`.
 */
fun grantAppWidgetBindForTest(packageName: String) {
    val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    val descriptor = automation.executeShellCommand("appwidget grantbind --package $packageName --user 0")
    BufferedReader(InputStreamReader(android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor))).use { it.readText() }
}
