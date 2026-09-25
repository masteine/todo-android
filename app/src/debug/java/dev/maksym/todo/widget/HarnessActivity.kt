package dev.maksym.todo.widget

import android.app.Activity
import android.os.Bundle
import android.widget.FrameLayout

/** Test-only host for AppWidgetHostView, declared in src/androidTest/AndroidManifest.xml only. */
class HarnessActivity : Activity() {

    lateinit var container: FrameLayout
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        container = FrameLayout(this)
        setContentView(container)
    }
}
