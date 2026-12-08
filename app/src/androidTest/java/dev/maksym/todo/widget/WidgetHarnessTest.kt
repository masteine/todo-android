package dev.maksym.todo.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import androidx.test.core.app.ActivityScenario
import kotlinx.coroutines.flow.first
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import dev.maksym.todo.TodoApp
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/**
 * Hosts the real widget via AppWidgetHost/AppWidgetHostView instead of pinning it through the
 * launcher: on this emulator image, AppWidgetManager.requestPinAppWidget's launcher dialog
 * (AddItemActivity <-> AllowBindAppWidgetActivity) never resolves in headless (-no-window) mode
 * (confirmed by repeated manual runs). AppWidgetHost still exercises the real
 * AppWidgetManager/RemoteViews/Glance pipeline our production WidgetUpdater and actions go
 * through, just without needing a working home-screen placement flow.
 *
 * Known flakiness (see plan ADR 8.1): androidx.glance.session.SessionWorker occasionally fails
 * with "IllegalStateException: No session available for key appWidget-N" or takes 5-15s under
 * this custom host's rapid allocate/bind/delete widget-id lifecycle, instead of the near-instant
 * update a real launcher host sees. This looks like a real Glance session-management race
 * (matches the plan's already-flagged risk of "known Glance bugs with session state"), not a bug
 * in our code — confirmed correct behavior (right task archived, WidgetUpdater called once) in
 * every run where the session succeeded.
 */
@RunWith(AndroidJUnit4::class)
class WidgetHarnessTest {

    private lateinit var context: Context
    private lateinit var host: AppWidgetHost
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var scenario: ActivityScenario<HarnessActivity>
    private lateinit var device: UiDevice
    private val taskTitle = "Harness task ${System.currentTimeMillis()}"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val app = context.applicationContext as TodoApp
        grantAppWidgetBindForTest(context.packageName)

        runBlocking {
            val today = LocalDate.now(app.container.clock).toEpochDay()
            app.container.taskRepository.createTask(title = taskTitle, dueDate = today)
        }

        host = AppWidgetHost(context, HOST_ID)
        host.startListening()
        appWidgetId = host.allocateAppWidgetId()
        val provider = ComponentName(context, TodoWidgetReceiver::class.java)
        val bound = AppWidgetManager.getInstance(context).bindAppWidgetIdIfAllowed(appWidgetId, provider)
        check(bound) {
            "bindAppWidgetIdIfAllowed returned false; run " +
                "'adb shell appwidget grantbind --package dev.maksym.todo --user 0' first."
        }

        val info = AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)
        scenario = ActivityScenario.launch(HarnessActivity::class.java)
        scenario.onActivity { activity ->
            val hostView: AppWidgetHostView = host.createView(activity, appWidgetId, info)
            activity.container.addView(hostView)
        }
        device.waitForIdle()
    }

    @After
    fun tearDown() {
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) host.deleteAppWidgetId(appWidgetId)
        host.stopListening()
        if (::scenario.isInitialized) scenario.close()
    }

    @Test
    fun widgetShowsTheSeededTaskAndCheckboxCompletesIt() {
        assertTrue(
            "Expected the widget to render '$taskTitle'",
            device.wait(Until.hasObject(By.textContains(taskTitle)), 5_000)
        )

        val completeButton = device.findObject(By.desc("Позначити виконаним: $taskTitle"))
        assertTrue("Expected a completion action for the seeded task", completeButton != null)
        val clickAt = System.nanoTime()
        Log.d("TodoPerf", "WidgetHarnessTest:beforeClick")
        completeButton.click()

        val gone = device.wait(Until.gone(By.textContains(taskTitle)), 20_000)
        val elapsedMs = (System.nanoTime() - clickAt) / 1_000_000
        Log.d("TodoPerf", "WidgetHarnessTest:afterRowGone elapsedMs=$elapsedMs")
        assertTrue("Expected the row for '$taskTitle' to disappear after tapping its checkbox", gone)

        val app = context.applicationContext as TodoApp
        val archived = runBlocking {
            app.container.taskRepository.observeArchive().first { list -> list.any { it.title == taskTitle } }
        }
        assertTrue(
            "Expected the completed task to show up in the archive",
            archived.any { it.title == taskTitle }
        )
    }

    @Test
    fun tappingTodayShowsTomorrowAndItsTasks() {
        val app = context.applicationContext as TodoApp
        val tomorrowTitle = "Tomorrow $taskTitle"
        runBlocking {
            val tomorrow = LocalDate.now(app.container.clock).plusDays(1).toEpochDay()
            app.container.taskRepository.createTask(title = tomorrowTitle, dueDate = tomorrow)
        }

        assertTrue(device.wait(Until.hasObject(By.text(taskTitle)), 15_000))
        assertFalse(device.hasObject(By.text(tomorrowTitle)))
        device.findObject(By.text("Сьогодні")).click()

        assertTrue(device.wait(Until.hasObject(By.text("Завтра")), 15_000))
        assertTrue(device.wait(Until.hasObject(By.text(tomorrowTitle)), 15_000))
        assertFalse(device.hasObject(By.text(taskTitle)))
    }

    companion object {
        private const val HOST_ID = 999_202
    }
}
