package dev.maksym.todo.widget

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
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    @Before
    fun bindWidget() {
        grantAppWidgetBindForTest(context.packageName)
        val host = AppWidgetHost(context, HOST_ID)
        appWidgetId = host.allocateAppWidgetId()
        val provider = ComponentName(context, TodoWidgetReceiver::class.java)
        val bound = AppWidgetManager.getInstance(context).bindAppWidgetIdIfAllowed(appWidgetId, provider)
        check(bound) { "bindAppWidgetIdIfAllowed returned false even after grantAppWidgetBindForTest." }
    }

    @Test
    fun tappingAFilterOptionPersistsItAndFinishesTheActivity() {
        val intent = Intent(context, WidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
        val scenario = ActivityScenario.launch<WidgetConfigActivity>(intent)

        composeRule.onNodeWithText("Пріоритетні на тиждень").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000) {
            scenario.state.isAtLeast(androidx.lifecycle.Lifecycle.State.DESTROYED)
        }

        val glanceId = GlanceAppWidgetManager(context).getGlanceIdBy(appWidgetId)
        val prefs = runBlocking { getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId) }
        assertEquals(TaskFilter.WEEK_PRIORITY.ordinal, prefs[FILTER_PREF_KEY])
    }

    companion object {
        private const val HOST_ID = 999_101
    }
}
