package dev.maksym.todo.widget

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.maksym.todo.domain.TaskFilter
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WidgetConfigActivityTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val host = AppWidgetHost(context, HOST_ID)
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    @Before
    fun bindWidget() {
        grantAppWidgetBindForTest(context.packageName)
        appWidgetId = host.allocateAppWidgetId()
        val provider = ComponentName(context, TodoWidgetReceiver::class.java)
        val bound = AppWidgetManager.getInstance(context).bindAppWidgetIdIfAllowed(appWidgetId, provider)
        check(bound) { "bindAppWidgetIdIfAllowed returned false even after grantAppWidgetBindForTest." }
    }

    @After
    fun unbindWidget() {
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) host.deleteAppWidgetId(appWidgetId)
    }

    private fun launchConfiguration(): ActivityScenario<WidgetConfigActivity> {
        val intent = Intent(context, WidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        return ActivityScenario.launchActivityForResult(intent)
    }

    @Test
    fun tappingAFilterOptionPersistsItAndReturnsTheWidgetIdToTheLauncher() {
        launchConfiguration().use { scenario ->
            composeRule.onNodeWithText("Пріоритетні на тиждень").performClick()
            val result = scenario.result
            assertEquals(Activity.RESULT_OK, result.resultCode)
            assertEquals(appWidgetId, result.resultData?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1))
        }

        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
        val prefs = runBlocking { getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) }
        assertEquals(TaskFilter.WEEK_PRIORITY.ordinal, prefs[FILTER_PREF_KEY])
    }

    @Test
    fun leavingWithoutASelectionReturnsCancellationWithTheWidgetId() {
        launchConfiguration().use { scenario ->
            scenario.onActivity { it.finish() }
            val result = scenario.result
            assertEquals(Activity.RESULT_CANCELED, result.resultCode)
            assertEquals(appWidgetId, result.resultData?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1))
        }
    }

    companion object {
        private const val HOST_ID = 999_101
    }
}
