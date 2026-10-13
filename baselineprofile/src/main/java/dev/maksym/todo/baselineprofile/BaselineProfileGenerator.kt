package dev.maksym.todo.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

/**
 * Generates app/src/main/baseline-prof.txt by exercising the app's critical path: cold start,
 * opening the quick-add sheet, and scrolling the task list. Emulator numbers are approximate
 * only (plan section 0); this only produces the profile, it isn't a pass/fail perf gate.
 */
class BaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun generate() = baselineProfileRule.collect(packageName = "dev.maksym.todo") {
        pressHome()
        startActivityAndWait()

        val device = device
        device.wait(Until.hasObject(By.desc("Додати завдання")), 5_000)

        val fab = device.findObject(By.desc("Додати завдання"))
        fab?.click()
        device.wait(Until.hasObject(By.clazz("android.widget.EditText")), 5_000)
        device.pressBack()

        val list = device.findObject(By.scrollable(true))
        list?.scroll(androidx.test.uiautomator.Direction.DOWN, 1.0f)
    }
}
